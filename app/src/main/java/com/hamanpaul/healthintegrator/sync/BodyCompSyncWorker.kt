package com.hamanpaul.healthintegrator.sync

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hamanpaul.healthintegrator.health.HealthConnectBodyCompReader
import com.hamanpaul.healthintegrator.settings.SettingsStore
import com.hamanpaul.healthintegrator.smb.SmbDropWriter
import java.time.Clock
import java.time.ZoneId

class BodyCompSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val force = inputData.getBoolean(KEY_FORCE, false)
        return try {
            val settings = SettingsStore(applicationContext).load()
            if (settings != null) {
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
            }
            // settings 為 null → 今日無 SMB 目標，視為 no-op；仍排下一個 21:30，避免每日鏈中斷（C2）。
            if (!force) DailySyncScheduler(applicationContext).scheduleNext()
            Result.success()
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
