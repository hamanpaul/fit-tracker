package com.hamanpaul.healthintegrator.sync

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hamanpaul.healthintegrator.health.HealthConnectBodyCompReader
import com.hamanpaul.healthintegrator.settings.SettingsStore
import com.hamanpaul.healthintegrator.settings.SmbSettings
import com.hamanpaul.healthintegrator.smb.SmbDropWriter
import kotlinx.coroutines.CancellationException
import java.time.Clock
import java.time.ZoneId

class BodyCompSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val force = inputData.getBoolean(KEY_FORCE, false)
        return try {
            val store = SettingsStore(applicationContext)
            runConfiguredSmbSync(
                force = force,
                loadSettings = { store.load() },
                sync = { settings ->
                    val zone = ZoneId.systemDefault()
                    val syncer = BodyCompSyncer(
                        reader = HealthConnectBodyCompReader(
                            HealthConnectClient.getOrCreate(applicationContext), zone,
                        ),
                        writer = SmbDropWriter(settings),
                        guard = SyncGuard(DataStoreLastSyncStore(applicationContext)),
                        clock = Clock.system(zone),
                        zone = zone,
                    )
                    syncer.sync(force)
                },
                rearmIfConfigured = {
                    DailySyncScheduler(applicationContext).scheduleNextIf { store.load() != null }
                },
            )
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 寫入/連線失敗：不標記已同步，且不在此重排——以 REPLACE 重排會取消這次 retry（C1）。
            // 交給 CONNECTED constraint + backoff 重試，達成「連不上時當天稍後補送」（Requirement 4）。
            Result.retry()
        }
    }

    companion object {
        const val KEY_FORCE = "force"
    }
}

/**
 * 將「initial load → sync → second load → re-arm」保持在同一可測流程。
 * initial settings 不存在時不初始化 Health Connect；reset 在 sync 期間完成時不建立 successor。
 */
internal suspend fun runConfiguredSmbSync(
    force: Boolean,
    loadSettings: suspend () -> SmbSettings?,
    sync: suspend (SmbSettings) -> Unit,
    rearmIfConfigured: suspend () -> Unit,
): Boolean {
    val settings = loadSettings() ?: return false
    sync(settings)
    if (!force) rearmIfConfigured()
    return true
}
