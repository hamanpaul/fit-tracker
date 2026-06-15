package com.hamanpaul.healthintegrator.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 在加速模擬器上跑,驗證 WorkManager 排程層(C2 修正 + scheduler plumbing)。
 * C1(失敗不重排)的核心「失敗不標記已同步」已由 JVM BodyCompSyncerTest 覆蓋;
 * 真實 Health Connect 讀取(需 consent 授權 + 真實裝置資料)留 device manual e2e。
 * 用 work 2.9 的 Flow 查詢(.first()),避免 Guava ListenableFuture 的 classpath 問題。
 */
@RunWith(AndroidJUnit4::class)
class SyncWorkerInstrumentedTest {
    private lateinit var context: Context

    companion object {
        private var inited = false
    }

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (!inited) {
            WorkManagerTestInitHelper.initializeTestWorkManager(
                context,
                Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
            )
            inited = true
        }
    }

    @Test
    fun scheduleNext_enqueues_unique_daily_work() = runBlocking {
        DailySyncScheduler(context).scheduleNext()
        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(DailySyncScheduler.DAILY).first()
        assertEquals(1, infos.size)
        assertEquals(WorkInfo.State.ENQUEUED, infos[0].state)
    }

    @Test
    fun syncNow_enqueues_forced_work() = runBlocking {
        DailySyncScheduler(context).syncNow()
        val all = WorkManager.getInstance(context)
            .getWorkInfosByTagFlow(BodyCompSyncWorker::class.java.name).first()
        assertTrue("syncNow 應 enqueue 一個 work", all.isNotEmpty())
    }

    @Test
    fun worker_with_no_settings_succeeds_and_reschedules_C2() = runBlocking {
        // 沒存 SMB 設定 → SettingsStore.load()==null → no-op success + 排下一個 DAILY(C2 修正)。
        val worker = TestListenableWorkerBuilder<BodyCompSyncWorker>(context)
            .setInputData(workDataOf(BodyCompSyncWorker.KEY_FORCE to false))
            .build()
        val result = worker.doWork()
        assertEquals(ListenableWorker.Result.success(), result)
        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(DailySyncScheduler.DAILY).first()
        assertTrue("C2:缺設定也要排下一個 DAILY(不可中斷每日鏈)", infos.isNotEmpty())
    }
}
