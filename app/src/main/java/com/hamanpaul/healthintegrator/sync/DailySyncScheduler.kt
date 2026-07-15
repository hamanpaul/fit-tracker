package com.hamanpaul.healthintegrator.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class DailySyncScheduler(private val context: Context) {

    fun scheduleNext() {
        val delay = SyncSchedule.nextRunDelayMillis(ZonedDateTime.now())
        val req = OneTimeWorkRequestBuilder<BodyCompSyncWorker>()
            .addTag(SMB_SYNC_TAG)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
            .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(DAILY, ExistingWorkPolicy.REPLACE, req)
    }

    /** 與 reset 共用 mutex，確保最後一次設定檢查和 enqueue 不會跨過 cancellation snapshot。 */
    internal suspend fun scheduleNextIf(isConfigured: suspend () -> Boolean): Boolean =
        resetMutex.withLock {
            if (!isConfigured()) return@withLock false
            scheduleNext()
            true
        }

    fun syncNow() {
        val req = OneTimeWorkRequestBuilder<BodyCompSyncWorker>()
            .addTag(SMB_SYNC_TAG)
            .setInputData(Data.Builder().putBoolean(BodyCompSyncWorker.KEY_FORCE, true).build())
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
            .build()
        WorkManager.getInstance(context).enqueue(req)
    }

    /** 讓 reset 等到 daily 與 forced SMB work 都進入 cancellation 終態。 */
    suspend fun cancelAll(): Unit = resetMutex.withLock {
        val manager = WorkManager.getInstance(context)
        val daily = manager.cancelUniqueWork(DAILY)
        val tagged = manager.cancelAllWorkByTag(SMB_SYNC_TAG)
        daily.await()
        tagged.await()
        Unit
    }

    companion object {
        const val DAILY = "daily-bodycomp-sync"
        const val SMB_SYNC_TAG = "smb-sync"
        private val resetMutex = Mutex()
    }
}
