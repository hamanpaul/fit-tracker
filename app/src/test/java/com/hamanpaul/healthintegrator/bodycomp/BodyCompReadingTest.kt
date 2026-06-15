package com.hamanpaul.healthintegrator.bodycomp

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class BodyCompReadingTest {
    private val tpe = ZoneId.of("Asia/Taipei")

    @Test fun maps_to_payload_with_offset_and_local_date() {
        val reading = BodyCompReading(
            capturedAt = Instant.parse("2026-06-14T13:30:05Z"),
            zone = tpe,
            weightKg = 72.5,
            bodyFatPercent = 18.2,
            leanMassKg = 58.1,
            sourceApp = "小米運動",
        )
        val p = reading.toDropPayload()
        assertEquals("2026-06-14", p.localDate)
        assertEquals("bodycomp-2026-06-14", p.recordUid)
        assertEquals("2026-06-14T21:30:05+08:00", p.capturedAt)
        assertEquals(72.5, p.weightKg!!, 0.0)
        assertEquals(18.2, p.bodyFatPercent!!, 0.0)
        assertEquals(58.1, p.leanMassKg!!, 0.0)
        assertEquals("小米運動", p.sourceApp)
    }
}
