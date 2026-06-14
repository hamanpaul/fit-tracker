package com.hamanpaul.healthintegrator.sync

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.time.LocalDate

private val Context.syncStore by preferencesDataStore(name = "sync_state")

class DataStoreLastSyncStore(private val context: Context) : LastSyncStore {
    private val key = stringPreferencesKey("last_synced_local_date")
    override suspend fun lastSyncedDate(): LocalDate? =
        context.syncStore.data.first()[key]?.let(LocalDate::parse)
    override suspend fun setLastSyncedDate(date: LocalDate) {
        context.syncStore.edit { it[key] = date.toString() }
    }
}
