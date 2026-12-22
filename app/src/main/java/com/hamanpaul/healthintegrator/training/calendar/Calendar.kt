package com.hamanpaul.healthintegrator.training.calendar

import com.hamanpaul.healthintegrator.training.model.Workout
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class CalendarWorkout(val id: Long, val date: LocalDate, val subject: String, val color: WorkoutColor)

/** 訓練日：scheduledDate 優先；舊資料沒有或格式錯誤時由 startedAt 推回。 */
fun Workout.localDate(zone: ZoneId): LocalDate =
    scheduledDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?: Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()

object CalendarMapping {
    fun toCalendarWorkouts(workouts: List<Workout>, zone: ZoneId): List<CalendarWorkout> = workouts.map { w ->
        CalendarWorkout(
            id = w.id,
            date = w.localDate(zone),
            subject = listOf(w.subject, w.name).firstOrNull { !it.isNullOrBlank() } ?: "(未命名)",
            color = WorkoutColor.fromKey(w.colorLabel),
        )
    }
}

/** Sunday-first month grid; null cells = padding outside the month. */
object CalendarMonth {
    fun weeks(month: YearMonth): List<List<LocalDate?>> {
        val leadPad = month.atDay(1).dayOfWeek.value % 7 // MON=1..SUN=7 -> SUN=0..SAT=6
        return List((leadPad + month.lengthOfMonth() + 6) / 7) { week ->
            List(7) { day ->
                (week * 7 + day - leadPad + 1).takeIf { it in 1..month.lengthOfMonth() }?.let(month::atDay)
            }
        }
    }

    fun entriesByDate(workouts: List<CalendarWorkout>): Map<LocalDate, List<CalendarWorkout>> =
        workouts.groupBy { it.date }
}
