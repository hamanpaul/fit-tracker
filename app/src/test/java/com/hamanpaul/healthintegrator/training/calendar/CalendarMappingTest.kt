package com.hamanpaul.healthintegrator.training.calendar

import com.hamanpaul.healthintegrator.training.model.Workout
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CalendarMappingTest {
    private val utc = ZoneOffset.UTC

    @Test fun uses_scheduledDate_when_present() {
        val w = Workout(id = 1, startedAt = 0, scheduledDate = "2026-06-13", subject = "腿日", colorLabel = "GREEN")
        val cw = CalendarMapping.toCalendarWorkouts(listOf(w), utc).single()
        assertEquals(LocalDate.of(2026, 6, 13), cw.date)
        assertEquals("腿日", cw.subject)
        assertEquals(WorkoutColor.GREEN, cw.color)
    }

    @Test fun derives_date_from_startedAt_when_no_scheduledDate() {
        // 2026-06-15T00:00:00Z = 1781481600000 ms (plan had 1781568000000 which is 2026-06-16)
        val w = Workout(id = 2, startedAt = 1781481600000L, scheduledDate = null, subject = null, name = "胸")
        val cw = CalendarMapping.toCalendarWorkouts(listOf(w), utc).single()
        assertEquals(LocalDate.of(2026, 6, 15), cw.date)
        assertEquals("胸", cw.subject)              // falls back to name
        assertEquals(WorkoutColor.YELLOW, cw.color) // null colorLabel -> default
    }

    @Test fun unnamed_when_no_subject_or_name() {
        val w = Workout(id = 3, startedAt = 0, scheduledDate = "2026-06-01", subject = null, name = null)
        assertEquals("(未命名)", CalendarMapping.toCalendarWorkouts(listOf(w), utc).single().subject)
    }
}
