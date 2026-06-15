package com.hamanpaul.healthintegrator.training.export

import org.junit.Assert.assertTrue
import org.junit.Test

class GarminStrengthPayloadTest {
    @Test fun serializes_v1_with_sets() {
        val p = GarminStrengthPayload(
            recordUid = "workout-7-1750000000000",
            startedAt = 1750000000000,
            finishedAt = 1750003600000,
            sets = listOf(GarminSetDto("Barbell_Squat", 1, 100.0, 5)),
        )
        val s = GarminStrengthJson.encode(p)
        assertTrue(s.contains("\"schema\":\"garmin-strength/v1\""))
        assertTrue(s.contains("\"record_uid\":\"workout-7-1750000000000\""))
        assertTrue(s.contains("\"exercise_id\":\"Barbell_Squat\""))
        assertTrue(s.contains("\"weight_kg\":100.0"))
        assertTrue(s.contains("\"reps\":5"))
    }
}
