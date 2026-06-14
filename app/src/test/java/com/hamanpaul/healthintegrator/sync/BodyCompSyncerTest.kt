package com.hamanpaul.healthintegrator.sync

import com.hamanpaul.healthintegrator.bodycomp.BodyCompReading
import com.hamanpaul.healthintegrator.bodycomp.DropPayload
import com.hamanpaul.healthintegrator.health.BodyCompReader
import com.hamanpaul.healthintegrator.smb.DropWriter
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private class FakeReader(val reading: BodyCompReading?) : BodyCompReader {
    override suspend fun latest(): BodyCompReading? = reading
}
private class FakeWriter(var written: DropPayload? = null, val fail: Boolean = false) : DropWriter {
    override suspend fun write(payload: DropPayload) {
        if (fail) throw RuntimeException("smb down")
        written = payload
    }
}
private class MutStore(var d: LocalDate? = null) : LastSyncStore {
    override suspend fun lastSyncedDate() = d
    override suspend fun setLastSyncedDate(date: LocalDate) { d = date }
}

class BodyCompSyncerTest {
    private val tpe = ZoneId.of("Asia/Taipei")
    private val clock = Clock.fixed(Instant.parse("2026-06-14T13:30:05Z"), tpe)
    private fun reading() = BodyCompReading(
        capturedAt = Instant.parse("2026-06-14T13:30:05Z"), zone = tpe,
        weightKg = 72.5, bodyFatPercent = 18.2, leanMassKg = null, sourceApp = "小米運動",
    )

    @Test fun happy_path_writes_and_marks() = runTest {
        val writer = FakeWriter(); val store = MutStore()
        val syncer = BodyCompSyncer(FakeReader(reading()), writer, SyncGuard(store), clock, tpe)
        val r = syncer.sync(force = false)
        assertTrue(r is SyncResult.Synced)
        assertEquals("bodycomp-2026-06-14", writer.written!!.recordUid)
        assertEquals(LocalDate.of(2026, 6, 14), store.d)
    }

    @Test fun skips_when_already_synced_today() = runTest {
        val writer = FakeWriter(); val store = MutStore(d = LocalDate.of(2026, 6, 14))
        val syncer = BodyCompSyncer(FakeReader(reading()), writer, SyncGuard(store), clock, tpe)
        assertTrue(syncer.sync(force = false) is SyncResult.Skipped)
        assertNull(writer.written)
    }

    @Test fun no_reading_returns_noreading() = runTest {
        val writer = FakeWriter(); val store = MutStore()
        val syncer = BodyCompSyncer(FakeReader(null), writer, SyncGuard(store), clock, tpe)
        assertTrue(syncer.sync(force = false) is SyncResult.NoReading)
        assertNull(store.d)
    }

    @Test fun writer_failure_does_not_mark() = runTest {
        val writer = FakeWriter(fail = true); val store = MutStore()
        val syncer = BodyCompSyncer(FakeReader(reading()), writer, SyncGuard(store), clock, tpe)
        var threw = false
        try { syncer.sync(force = false) } catch (e: Exception) { threw = true }
        assertTrue(threw)
        assertNull(store.d)
    }
}
