package com.hamanpaul.healthintegrator.training.calendar

import java.time.LocalDate
import java.time.YearMonth

/** Sunday-first month grid; null cells = padding outside the month. */
object CalendarMonth {
    fun weeks(month: YearMonth): List<List<LocalDate?>> {
        val leadPad = month.atDay(1).dayOfWeek.value % 7 // MON=1..SUN=7 -> SUN=0..SAT=6
        val cells = ArrayList<LocalDate?>()
        repeat(leadPad) { cells.add(null) }
        for (d in 1..month.lengthOfMonth()) cells.add(month.atDay(d))
        while (cells.size % 7 != 0) cells.add(null)
        return cells.chunked(7)
    }

    fun entriesByDate(workouts: List<CalendarWorkout>): Map<LocalDate, List<CalendarWorkout>> =
        workouts.groupBy { it.date }
}
