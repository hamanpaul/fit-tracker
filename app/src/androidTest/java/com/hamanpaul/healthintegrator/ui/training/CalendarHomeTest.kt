package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.hamanpaul.healthintegrator.training.calendar.CalendarWorkout
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalendarHomeTest {
    @get:Rule val compose = createComposeRule()

    private var moved: Pair<Long, LocalDate>? = null

    private fun setCalendar() = compose.setContent {
        val day = LocalDate.of(2026, 6, 17)
        MaterialTheme {
            CalendarHome(
                entries = mapOf(day to listOf(CalendarWorkout(7, day, "腿日", WorkoutColor.GREEN))),
                month = YearMonth.of(2026, 6),
                onMonth = {},
                onDay = {},
                onMoveWorkout = { id, date -> moved = id to date },
            )
        }
    }

    /** 長按標籤後拖動 [columns] 欄、[rows] 列。 */
    private fun drag(columns: Int, rows: Int) {
        val from = compose.onNodeWithText("17").getBoundsInRoot()
        val cell = compose.onNodeWithText("25").getBoundsInRoot()
            .let { Offset((it.left - from.left).value, (it.top - from.top).value) }
        val label = compose.onNodeWithText("腿日")
        label.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_000)
        repeat(10) {
            label.performTouchInput { moveBy(Offset(cell.x * columns * density / 10, cell.y * rows * density / 10)) }
        }
        label.performTouchInput { up() }
        compose.waitForIdle()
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
