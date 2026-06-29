package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test

class NewSetDefaultsTest {
    @Test fun first_set_uses_fixed_defaults() {
        val d = NewSetDefaults.forNextSet(emptyList())
        assertEquals(10, d.reps)
        assertEquals(0.0, d.weightKg, 0.0)
        assertEquals(30, d.restSeconds)
        assertEquals(Fatigue.WARM_UP, d.fatigue)
    }

    @Test fun later_set_carries_previous() {
        val prev = listOf(
            WorkoutSet("squat", 1, 60.0, 8, restSeconds = 90, fatigue = Fatigue.MODERATE),
            WorkoutSet("squat", 2, 65.0, 6, restSeconds = 120, fatigue = Fatigue.VERY_HARD),
        )
        val d = NewSetDefaults.forNextSet(prev)
        assertEquals(6, d.reps)
        assertEquals(65.0, d.weightKg, 0.0)
        assertEquals(120, d.restSeconds)
        assertEquals(Fatigue.VERY_HARD, d.fatigue)
    }
}
