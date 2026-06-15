package com.hamanpaul.healthintegrator.sync

import java.time.LocalDate

interface LastSyncStore {
    suspend fun lastSyncedDate(): LocalDate?
    suspend fun setLastSyncedDate(date: LocalDate)
}
