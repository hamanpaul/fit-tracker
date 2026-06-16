package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test

class SetSummaryTest {
    private fun set(w: Double, reps: Int, rest: Int?) =
        WorkoutSet(exerciseId = "x", setIndex = 1, weightKg = w, reps = reps, restSeconds = rest)

    @Test fun single_values_no_range_kg() {
        val sets = List(4) { set(30.0, 15, 120) }
        assertEquals("4 sets/ 30 kg/ 15 reps/r 120 sec", SetSummary.line(sets, WeightUnit.KG))
    }
    @Test fun ranges_when_values_differ() {
        val sets = listOf(set(60.0, 8, 120), set(80.0, 10, 180), set(100.0, 15, 300))
        assertEquals("3 sets/ 60 ~ 100 kg/ 8 ~ 15 reps/r 120 ~ 300 sec", SetSummary.line(sets, WeightUnit.KG))
    }
    @Test fun rest_segment_omitted_when_all_null() {
        val sets = listOf(set(50.0, 10, null), set(50.0, 10, null))
        assertEquals("2 sets/ 50 kg/ 10 reps", SetSummary.line(sets, WeightUnit.KG))
    }
    @Test fun empty_is_zero_sets() {
        assertEquals("0 sets", SetSummary.line(emptyList(), WeightUnit.KG))
    }
}
