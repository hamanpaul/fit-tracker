package com.hamanpaul.healthintegrator.sync

import java.time.LocalDate

class SyncGuard(private val store: LastSyncStore) {
    suspend fun shouldSync(today: LocalDate, force: Boolean): Boolean =
        force || store.lastSyncedDate() != today

    suspend fun markSynced(date: LocalDate) = store.setLastSyncedDate(date)
}
