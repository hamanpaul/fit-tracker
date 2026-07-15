package com.hamanpaul.healthintegrator.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.hamanpaul.healthintegrator.settings.SettingsStore
import com.hamanpaul.healthintegrator.settings.SmbSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/**
 * 在加速模擬器上跑，驗證 WorkManager 排程與 reset 後本機 quiescence。
 * C1(失敗不重排)的核心「失敗不標記已同步」已由 JVM BodyCompSyncerTest 覆蓋;
 * 真實 Health Connect 讀取(需 consent 授權 + 真實裝置資料)留 device manual e2e。
 * 用 work 2.9 的 Flow 查詢(.first()),避免 Guava ListenableFuture 的 classpath 問題。
 */
@RunWith(AndroidJUnit4::class)
class SyncWorkerInstrumentedTest {
    private lateinit var context: Context

    companion object {
        private var inited = false
        private const val NON_SMB_TAG = "non-smb-probe"
    }

    @Before
    fun setup() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        if (!inited) {
            WorkManagerTestInitHelper.initializeTestWorkManager(
                context,
                Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
            )
            inited = true
        }
        SettingsStore(context).clear()
        DailySyncScheduler(context).cancelAll()
    }

    @After
    fun tearDown() = runBlocking {
        SettingsStore(context).clear()
        DailySyncScheduler(context).cancelAll()
    }

    @Test
    fun scheduleNext_enqueues_unique_daily_work() = runBlocking {
        DailySyncScheduler(context).scheduleNext()
        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(DailySyncScheduler.DAILY).first()
        val enqueued = infos.filter { it.state == WorkInfo.State.ENQUEUED }
        assertEquals(1, enqueued.size)
        assertTrue(enqueued.single().tags.contains(DailySyncScheduler.SMB_SYNC_TAG))
    }

    @Test
    fun syncNow_enqueues_forced_work() = runBlocking {
        DailySyncScheduler(context).syncNow()
        val all = WorkManager.getInstance(context)
            .getWorkInfosByTagFlow(DailySyncScheduler.SMB_SYNC_TAG).first()
        assertTrue("syncNow 應 enqueue 一個 tagged work", all.any { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun cancelAll_cancels_daily_and_forced_but_preserves_unrelated_work() = runBlocking {
        val manager = WorkManager.getInstance(context)
        DailySyncScheduler(context).scheduleNext()
        DailySyncScheduler(context).syncNow()
        val unrelated = OneTimeWorkRequestBuilder<NonSmbProbeWorker>()
            .setInitialDelay(1, TimeUnit.DAYS)
            .addTag(NON_SMB_TAG)
            .build()
        manager.enqueue(unrelated)

        DailySyncScheduler(context).cancelAll()

        val smbWorks = manager.getWorkInfosByTagFlow(DailySyncScheduler.SMB_SYNC_TAG).first()
        assertTrue(smbWorks.isNotEmpty())
        assertTrue(smbWorks.any { it.state == WorkInfo.State.CANCELLED })
        assertFalse(smbWorks.any { it.state == WorkInfo.State.ENQUEUED })
        val unrelatedWorks = manager.getWorkInfosByTagFlow(NON_SMB_TAG).first()
        assertTrue(unrelatedWorks.any { it.id == unrelated.id && it.state == WorkInfo.State.ENQUEUED })
        manager.cancelWorkById(unrelated.id).await()
        Unit
    }

    @Test
    fun worker_with_no_settings_succeeds_without_rearming_daily() = runBlocking {
        val worker = TestListenableWorkerBuilder<BodyCompSyncWorker>(context)
            .setInputData(workDataOf(BodyCompSyncWorker.KEY_FORCE to false))
            .build()
        val result = worker.doWork()
        assertEquals(ListenableWorker.Result.success(), result)
        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(DailySyncScheduler.DAILY).first()
        assertFalse("缺設定時不得建立下一個 DAILY", infos.any { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun successful_sync_rechecks_settings_and_reset_race_does_not_rearm() = runBlocking {
        var current: SmbSettings? = testSettings()
        var syncCalls = 0
        var scheduled = 0

        val ran = runConfiguredSmbSync(
            force = false,
            loadSettings = { current },
            sync = {
                syncCalls += 1
                current = null
            },
            rearmIfConfigured = {
                if (current != null) scheduled += 1
            },
        )

        assertTrue(ran)
        assertEquals(1, syncCalls)
        assertEquals(0, scheduled)
    }

    @Test
    fun reset_after_second_load_wins_against_successor_enqueue() = runBlocking {
        val store = SettingsStore(context)
        val scheduler = DailySyncScheduler(context)
        store.save(testSettings())
        val settingsChecked = CompletableDeferred<Unit>()
        val releaseRearm = CompletableDeferred<Unit>()

        val worker = async {
            runConfiguredSmbSync(
                force = false,
                loadSettings = { store.load() },
                sync = {},
                rearmIfConfigured = {
                    scheduler.scheduleNextIf {
                        val configured = store.load() != null
                        settingsChecked.complete(Unit)
                        releaseRearm.await()
                        configured
                    }
                },
            )
        }
        settingsChecked.await()
        store.clear()
        val resetCancellation = async { scheduler.cancelAll() }
        releaseRearm.complete(Unit)
        assertTrue(worker.await())
        resetCancellation.await()

        val daily = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(DailySyncScheduler.DAILY).first()
        assertFalse(daily.any { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun successful_non_force_sync_rearms_once_when_settings_remain() = runBlocking {
        val settings = testSettings()
        var syncCalls = 0
        var scheduled = 0

        val ran = runConfiguredSmbSync(
            force = false,
            loadSettings = { settings },
            sync = { syncCalls += 1 },
            rearmIfConfigured = { scheduled += 1 },
        )

        assertTrue(ran)
        assertEquals(1, syncCalls)
        assertEquals(1, scheduled)
    }

    @Test
    fun forced_sync_never_rearms() = runBlocking {
        val settings = testSettings()
        var scheduled = 0

        val ran = runConfiguredSmbSync(
            force = true,
            loadSettings = { settings },
            sync = {},
            rearmIfConfigured = { scheduled += 1 },
        )

        assertTrue(ran)
        assertEquals(0, scheduled)
    }

    private fun testSettings() = SmbSettings(
        host = "192.0.2.10",
        share = "test-share",
        dropDir = "test/drop",
        user = "test-user",
        password = "test-password",
    )

}

class NonSmbProbeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = Result.success()
}
