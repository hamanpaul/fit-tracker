package com.hamanpaul.healthintegrator.bodycomp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DropPayloadTest {
    @Test fun serializes_required_fields_and_omits_nulls() {
        val p = DropPayload(
            recordUid = "bodycomp-2026-06-14",
            capturedAt = "2026-06-14T21:30:05+08:00",
            localDate = "2026-06-14",
            weightKg = 72.5,
            bodyFatPercent = 18.2,
        )
        val s = BodyCompJson.encode(p)
        assertTrue(s.contains("\"schema\":\"health-bodycomp/v1\""))
        assertTrue(s.contains("\"record_uid\":\"bodycomp-2026-06-14\""))
        assertTrue(s.contains("\"captured_at\":\"2026-06-14T21:30:05+08:00\""))
        assertTrue(s.contains("\"weight_kg\":72.5"))
        assertTrue(s.contains("\"body_fat_percent\":18.2"))
        assertFalse(s.contains("lean_mass_kg")) // null 省略
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejects_when_both_weight_and_fat_missing() {
        DropPayload(
            recordUid = "bodycomp-2026-06-14",
            capturedAt = "2026-06-14T21:30:05+08:00",
            localDate = "2026-06-14",
        )
    }
}
