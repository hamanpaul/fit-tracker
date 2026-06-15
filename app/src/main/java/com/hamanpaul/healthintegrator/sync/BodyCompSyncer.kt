package com.hamanpaul.healthintegrator.sync

import com.hamanpaul.healthintegrator.health.BodyCompReader
import com.hamanpaul.healthintegrator.smb.DropWriter
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

class BodyCompSyncer(
    private val reader: BodyCompReader,
    private val writer: DropWriter,
    private val guard: SyncGuard,
    private val clock: Clock,
    private val zone: ZoneId,
) {
    /** @throws Exception 寫入失敗時往上拋，讓 Worker 觸發重試（不標記已同步）。 */
    suspend fun sync(force: Boolean): SyncResult {
        val today = LocalDate.now(clock.withZone(zone))
        if (!guard.shouldSync(today, force)) return SyncResult.Skipped
        val reading = reader.latest() ?: return SyncResult.NoReading
        val payload = reading.toDropPayload()
        writer.write(payload)
        guard.markSynced(today)
        return SyncResult.Synced(payload)
    }
}
