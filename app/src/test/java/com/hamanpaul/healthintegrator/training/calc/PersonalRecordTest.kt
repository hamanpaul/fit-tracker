package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test

class PersonalRecordTest {
    @Test fun max_weight_and_max_est_1rm() {
        val sets = listOf(
            WorkoutSet("squat", 1, 100.0, 5),  // 1RM≈116.7
            WorkoutSet("squat", 2, 120.0, 1),  // 1RM=120, maxWeight=120
            WorkoutSet("squat", 3, 110.0, 3),  // 1RM=121
        )
        val pr = personalRecordFromSets(sets)
        assertEquals(120.0, pr.maxWeightKg, 0.0)
        assertEquals(110.0 * (1 + 3.0 / 30), pr.maxOneRmKg, 1e-9)
    }

    @Test fun empty_is_zero() {
        val pr = personalRecordFromSets(emptyList())
        assertEquals(0.0, pr.maxWeightKg, 0.0)
        assertEquals(0.0, pr.maxOneRmKg, 0.0)
    }
}
