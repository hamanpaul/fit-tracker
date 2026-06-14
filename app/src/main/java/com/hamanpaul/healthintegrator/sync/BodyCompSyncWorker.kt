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
        val settings = SettingsStore(applicationContext).load()
            ?: return Result.failure() // 未設定 SMB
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
        return try {
            syncer.sync(force)
            Result.success()
        } catch (e: Exception) {
            Result.retry() // 連不上 → 連線恢復/backoff 後重試（當天補送）
        } finally {
            if (!force) DailySyncScheduler(applicationContext).scheduleNext()
        }
    }

    companion object {
        const val KEY_FORCE = "force"
    }
}
