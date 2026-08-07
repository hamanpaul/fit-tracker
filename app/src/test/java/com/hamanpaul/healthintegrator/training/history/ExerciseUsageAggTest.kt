package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ExerciseUsageAggTest {
    private val jul1 = LocalDate.of(2026, 7, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private val jul2 = LocalDate.of(2026, 7, 2).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun set(ex: String, w: Double, reps: Int, at: Long, setIndex: Int = 1) =
        WorkoutSet(ex, setIndex, w, reps, restSeconds = 90, completedAt = at)

    @Test fun empty_in_empty_out() {
        assertEquals(
            emptyList<UsedExercise>(),
            ExerciseUsageAgg.recentFirst(emptyList(), WeightUnit.KG, ZoneOffset.UTC),
        )
    }

    @Test fun most_recently_used_exercise_first() {
        val sets = listOf(set("squat", 60.0, 8, jul1), set("bench", 40.0, 10, jul2))
        val out = ExerciseUsageAgg.recentFirst(sets, WeightUnit.KG, ZoneOffset.UTC)
        assertEquals(listOf("bench", "squat"), out.map { it.exerciseId })
        assertEquals(LocalDate.of(2026, 7, 2), out[0].lastUsedDate)
        assertEquals(LocalDate.of(2026, 7, 1), out[1].lastUsedDate)
    }

    @Test fun summary_covers_only_the_last_day() {
        val sets = listOf(
            set("squat", 60.0, 8, jul1),
            set("squat", 60.0, 8, jul1 + 1000),
            set("squat", 100.0, 5, jul2),
        )
        val out = ExerciseUsageAgg.recentFirst(sets, WeightUnit.KG, ZoneOffset.UTC)
        assertEquals(1, out.size)
        assertEquals(LocalDate.of(2026, 7, 2), out[0].lastUsedDate)
        assertEquals("1 sets/ 100 kg/ 5 reps/r 90 sec", out[0].lastSummary)
    }

    @Test fun equal_timestamp_tie_break_is_deterministic_by_exercise_id() {
        val sets = listOf(set("b-bench", 40.0, 10, jul1), set("a-squat", 60.0, 8, jul1))
        val out = ExerciseUsageAgg.recentFirst(sets, WeightUnit.KG, ZoneOffset.UTC)
        assertEquals(listOf("a-squat", "b-bench"), out.map { it.exerciseId })
    }

    @Test fun zone_shifts_day_boundary() {
        val at = LocalDate.of(2026, 7, 1).atStartOfDay(ZoneOffset.UTC).plusHours(23).toInstant().toEpochMilli()
        val one = listOf(set("squat", 60.0, 8, at))
        val outUtc = ExerciseUsageAgg.recentFirst(one, WeightUnit.KG, ZoneOffset.UTC)
        val outTpe = ExerciseUsageAgg.recentFirst(one, WeightUnit.KG, ZoneId.of("Asia/Taipei"))
        assertEquals(LocalDate.of(2026, 7, 1), outUtc[0].lastUsedDate)
        assertEquals(LocalDate.of(2026, 7, 2), outTpe[0].lastUsedDate)
    }

    @Test fun mergedCounts_sums_seed_and_local_adds_without_overwrite() {
        val local = mapOf("squat" to 2)
        val seed = mapOf("squat" to 1, "bench" to 1)
        val merged = ExerciseUsageAgg.mergedCounts(seed, local)
        assertEquals(3, merged["squat"])
        assertEquals(1, merged["bench"])
        assertEquals(null, merged["deadlift"])
    }

    @Test fun mergedCounts_empty_inputs() {
        assertEquals(emptyMap<String, Int>(), ExerciseUsageAgg.mergedCounts(emptyMap(), emptyMap()))
    }

    @Test fun lastSet_picks_latest_completedAt_and_setIndex() {
        val sets = listOf(
            set("squat", 120.0, 1, jul1, setIndex = 1),
            set("squat", 100.0, 8, jul2, setIndex = 1),
            set("squat", 80.0, 10, jul2, setIndex = 2),
        )
        val last = ExerciseUsageAgg.lastSet(sets)
        assertEquals(80.0, last?.weightKg ?: 0.0, 0.0)
        assertEquals(10, last?.reps)
        assertEquals(2, last?.setIndex)
    }

    @Test fun lastSet_empty_returns_null() {
        assertNull(ExerciseUsageAgg.lastSet(emptyList()))
    }
}
