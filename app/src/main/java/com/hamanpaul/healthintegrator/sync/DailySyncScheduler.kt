package com.hamanpaul.healthintegrator.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class DailySyncScheduler(private val context: Context) {

    fun scheduleNext() {
        val delay = SyncSchedule.nextRunDelayMillis(ZonedDateTime.now())
        val req = OneTimeWorkRequestBuilder<BodyCompSyncWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
            .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(DAILY, ExistingWorkPolicy.REPLACE, req)
    }

    fun syncNow() {
        val req = OneTimeWorkRequestBuilder<BodyCompSyncWorker>()
            .setInputData(Data.Builder().putBoolean(BodyCompSyncWorker.KEY_FORCE, true).build())
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
            .build()
        WorkManager.getInstance(context).enqueue(req)
    }

    companion object {
        const val DAILY = "daily-bodycomp-sync"
    }
}
