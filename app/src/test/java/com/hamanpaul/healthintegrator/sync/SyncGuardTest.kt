package com.hamanpaul.healthintegrator.sync

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

private class FakeLastSyncStore(var date: LocalDate? = null) : LastSyncStore {
    override suspend fun lastSyncedDate(): LocalDate? = date
    override suspend fun setLastSyncedDate(d: LocalDate) { date = d }
}

class SyncGuardTest {
    private val today = LocalDate.of(2026, 6, 14)

    @Test fun syncs_when_not_synced_today() = runTest {
        val g = SyncGuard(FakeLastSyncStore(date = null))
        assertTrue(g.shouldSync(today, force = false))
    }

    @Test fun skips_when_already_synced_today() = runTest {
        val g = SyncGuard(FakeLastSyncStore(date = today))
        assertFalse(g.shouldSync(today, force = false))
    }

    @Test fun force_overrides_guard() = runTest {
        val g = SyncGuard(FakeLastSyncStore(date = today))
        assertTrue(g.shouldSync(today, force = true))
    }

    @Test fun mark_persists_date() = runTest {
        val store = FakeLastSyncStore()
        SyncGuard(store).markSynced(today)
        assertTrue(store.date == today)
    }
}
