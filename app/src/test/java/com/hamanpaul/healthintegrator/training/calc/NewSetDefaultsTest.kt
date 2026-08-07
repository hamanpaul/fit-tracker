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

    @Test fun empty_card_carries_from_fallback_latest_completedAt() {
        val fallback = listOf(
            WorkoutSet("squat", 1, 2.5, 12, restSeconds = 60, fatigue = Fatigue.EASY, completedAt = 1100),
            WorkoutSet("squat", 2, 3.0, 8, restSeconds = 35, fatigue = Fatigue.HARD, completedAt = 1300),
        )
        val d = NewSetDefaults.forNextSet(emptyList(), fallback)
        assertEquals(8, d.reps)
        assertEquals(3.0, d.weightKg, 0.0)
        assertEquals(35, d.restSeconds)
        assertEquals(Fatigue.HARD, d.fatigue)
    }

    @Test fun empty_card_and_empty_fallback_uses_fixed_defaults() {
        val d = NewSetDefaults.forNextSet(emptyList(), emptyList())
        assertEquals(10, d.reps)
        assertEquals(0.0, d.weightKg, 0.0)
        assertEquals(30, d.restSeconds)
        assertEquals(Fatigue.WARM_UP, d.fatigue)
    }

    @Test fun non_empty_card_ignores_fallback() {
        val card = listOf(
            WorkoutSet("squat", 1, 60.0, 5, restSeconds = 120, fatigue = Fatigue.VERY_HARD, completedAt = 900),
        )
        val fallback = listOf(
            WorkoutSet("squat", 3, 3.0, 8, restSeconds = 35, fatigue = Fatigue.HARD, completedAt = 9999),
        )
        val d = NewSetDefaults.forNextSet(card, fallback)
        assertEquals(5, d.reps)
        assertEquals(60.0, d.weightKg, 0.0)
        assertEquals(120, d.restSeconds)
        assertEquals(Fatigue.VERY_HARD, d.fatigue)
    }

    @Test fun fallback_tie_on_completedAt_breaks_by_setIndex() {
        val fallback = listOf(
            WorkoutSet("squat", 2, 3.0, 8, restSeconds = 35, fatigue = Fatigue.HARD, completedAt = 1000),
            WorkoutSet("squat", 1, 2.0, 10, restSeconds = 30, fatigue = Fatigue.EASY, completedAt = 1000),
        )
        val d = NewSetDefaults.forNextSet(emptyList(), fallback)
        assertEquals(8, d.reps)
        assertEquals(3.0, d.weightKg, 0.0)
    }

    @Test fun last_set_is_used_instead_of_max_pr_weight() {
        // 歷史曾有 PR 120kg x 1 reps，但最後一組為 80kg x 10 reps（completedAt 較大）
        val fallback = listOf(
            WorkoutSet("squat", 1, 120.0, 1, restSeconds = 180, fatigue = Fatigue.MAXIMAL, completedAt = 1000),
            WorkoutSet("squat", 2, 80.0, 10, restSeconds = 90, fatigue = Fatigue.MODERATE, completedAt = 2000),
        )
        val d = NewSetDefaults.forNextSet(emptyList(), fallback)
        assertEquals(10, d.reps)
        assertEquals(80.0, d.weightKg, 0.0)
        assertEquals(90, d.restSeconds)
        assertEquals(Fatigue.MODERATE, d.fatigue)
    }
}
