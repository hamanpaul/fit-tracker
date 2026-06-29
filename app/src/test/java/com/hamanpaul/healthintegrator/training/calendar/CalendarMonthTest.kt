package com.hamanpaul.healthintegrator.training.calendar

import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalendarMonthTest {
    @Test fun june_2026_is_sunday_first_padded_5_weeks() {
        // June 1 2026 is a Monday (verified against MoHot calendar).
        val w = CalendarMonth.weeks(YearMonth.of(2026, 6))
        assertEquals(5, w.size)
        assertNull(w[0][0])                                    // Sunday slot before Jun 1 is padding
        assertEquals(LocalDate.of(2026, 6, 1), w[0][1])        // Monday = Jun 1
        assertEquals(LocalDate.of(2026, 6, 6), w[0][6])        // Saturday = Jun 6
        assertEquals(LocalDate.of(2026, 6, 28), w[4][0])       // last week Sunday = Jun 28
        assertEquals(LocalDate.of(2026, 6, 30), w[4][2])       // Jun 30 = Tuesday
        assertNull(w[4][3])                                    // trailing padding
        assertEquals(7, w[0].size)
    }

    @Test fun entries_group_by_date() {
        val a = CalendarWorkout(1, LocalDate.of(2026, 6, 13), "腿", WorkoutColor.YELLOW)
        val b = CalendarWorkout(2, LocalDate.of(2026, 6, 13), "胸", WorkoutColor.GREEN)
        val c = CalendarWorkout(3, LocalDate.of(2026, 6, 14), "背", WorkoutColor.RED)
        val m = CalendarMonth.entriesByDate(listOf(a, b, c))
        assertEquals(2, m[LocalDate.of(2026, 6, 13)]!!.size)
        assertEquals(1, m[LocalDate.of(2026, 6, 14)]!!.size)
    }
}
