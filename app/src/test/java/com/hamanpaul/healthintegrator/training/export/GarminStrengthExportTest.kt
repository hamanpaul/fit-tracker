package com.hamanpaul.healthintegrator.training.export

import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test

class GarminStrengthExportTest {
    @Test fun maps_workout_to_payload_with_stable_uid() {
        val sets = listOf(
            WorkoutSet("Barbell_Squat", 1, 100.0, 5, restSeconds = 90, completedAt = 1750000100000),
            WorkoutSet("Barbell_Squat", 2, 100.0, 5, restSeconds = 90, completedAt = 1750000300000),
        )
        val p = GarminStrengthExport.build(
            workoutId = 7, startedAt = 1750000000000, finishedAt = 1750003600000, sets = sets,
        )
        assertEquals("workout-7-1750000000000", p.recordUid)
        assertEquals(2, p.sets.size)
        assertEquals("Barbell_Squat", p.sets[0].exerciseId)
        assertEquals(100.0, p.sets[0].weightKg, 0.0)
        assertEquals(2, p.sets[1].setIndex)
    }
}
