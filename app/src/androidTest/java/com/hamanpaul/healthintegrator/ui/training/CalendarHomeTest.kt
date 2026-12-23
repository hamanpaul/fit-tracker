package com.hamanpaul.healthintegrator.ui.training

import com.hamanpaul.healthintegrator.training.calendar.CalendarWorkout
import com.hamanpaul.healthintegrator.training.model.WorkoutColor


import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalendarHomeTest {
    @get:Rule val compose = ViewRule()

    private var moved: Pair<Long, LocalDate>? = null

    private fun setCalendar() = compose.setContent {
        val day = LocalDate.of(2026, 6, 17)
        put(CalendarHome(context, 
            entries = mapOf(day to listOf(CalendarWorkout(7, day, "腿日", WorkoutColor.GREEN))),
            month = YearMonth.of(2026, 6),
            onMonth = {},
            onDay = {},
            onMoveWorkout = { id, date -> moved = id to date },
        ), MATCH, MATCH)
    }

    /** 長按標籤後拖動 [columns] 欄、[rows] 列。 */
    private fun drag(columns: Int, rows: Int) {
        fun at(text: String) = IntArray(2).also(compose.onNodeWithText(text).view::getLocationOnScreen)
        val from = at("17")
        val to = at("25")
        compose.dragByFinger(compose.onNodeWithText("腿日").view, (to[0] - from[0]) * columns, (to[1] - from[1]) * rows)
    }

    @Test fun drag_moves_workout_to_the_day_under_the_label() {
        setCalendar()
        compose.onNodeWithText("🔒 鎖定中").performClick()
        drag(columns = 1, rows = 0)
        assertEquals(7L to LocalDate.of(2026, 6, 18), moved)
        drag(columns = -1, rows = -1)
        assertEquals(7L to LocalDate.of(2026, 6, 9), moved)
    }

    @Test fun locked_calendar_ignores_drag() {
        setCalendar()
        drag(columns = 1, rows = 0)
        assertNull(moved)
    }
}
