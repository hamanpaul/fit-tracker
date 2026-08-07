package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ExerciseHistoryAggTest {
    private val d11 = LocalDate.of(2026, 6, 11).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private val d12 = LocalDate.of(2026, 6, 12).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun set(w: Double, reps: Int, at: Long, setIndex: Int = 1) =
        WorkoutSet("dl", setIndex, w, reps, restSeconds = 120, completedAt = at)

    @Test fun groups_by_date_newest_first() {
        val sets = listOf(set(60.0, 8, d11), set(60.0, 8, d11), set(100.0, 5, d12))
        val out = ExerciseHistoryAgg.byDate(sets, WeightUnit.KG, ZoneOffset.UTC)
        assertEquals(2, out.size)
        assertEquals(LocalDate.of(2026, 6, 12), out[0].date)
        assertEquals("1 sets/ 100 kg/ 5 reps/r 120 sec", out[0].summary)
        assertEquals(LocalDate.of(2026, 6, 11), out[1].date)
        assertEquals("2 sets/ 60 kg/ 8 reps/r 120 sec", out[1].summary)
    }

    @Test fun empty_in_empty_out() {
        assertEquals(emptyList<DayHistory>(), ExerciseHistoryAgg.byDate(emptyList(), WeightUnit.KG, ZoneOffset.UTC))
    }

    @Test fun lastSet_picks_latest_completedAt_and_setIndex_not_max_weight() {
        val sets = listOf(
            set(150.0, 1, d11, setIndex = 1), // max weight PR
            set(100.0, 8, d12, setIndex = 1),
            set(90.0, 12, d12, setIndex = 2), // last set by completedAt & setIndex
        )
        val last = ExerciseHistoryAgg.lastSet(sets)
        assertEquals(90.0, last?.weightKg ?: 0.0, 0.0)
        assertEquals(12, last?.reps)
        assertEquals(2, last?.setIndex)
    }

    @Test fun lastSet_returns_null_when_empty() {
        assertNull(ExerciseHistoryAgg.lastSet(emptyList()))
    }
}
