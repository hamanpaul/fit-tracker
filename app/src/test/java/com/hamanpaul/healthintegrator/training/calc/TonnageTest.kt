package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test

class TonnageTest {
    @Test fun sums_weight_times_reps() {
        val sets = listOf(
            WorkoutSet("squat", 1, 100.0, 5),
            WorkoutSet("squat", 2, 100.0, 5),
            WorkoutSet("bench", 1, 60.0, 8),
        )
        assertEquals(100.0 * 5 + 100.0 * 5 + 60.0 * 8, Tonnage.session(sets), 0.0)
    }

    @Test fun empty_is_zero() = assertEquals(0.0, Tonnage.session(emptyList()), 0.0)
}
