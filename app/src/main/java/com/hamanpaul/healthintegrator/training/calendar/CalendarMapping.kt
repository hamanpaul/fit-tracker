package com.hamanpaul.healthintegrator.training.calendar

import com.hamanpaul.healthintegrator.training.model.Workout
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object CalendarMapping {
    fun toCalendarWorkouts(workouts: List<Workout>, zone: ZoneId): List<CalendarWorkout> =
        workouts.map { w ->
            val date = w.scheduledDate?.takeIf { it.isNotBlank() }
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: Instant.ofEpochMilli(w.startedAt).atZone(zone).toLocalDate()
            CalendarWorkout(
                id = w.id,
                date = date,
                subject = w.subject?.takeIf { it.isNotBlank() }
                    ?: w.name?.takeIf { it.isNotBlank() } ?: "(未命名)",
                color = WorkoutColor.fromKey(w.colorLabel),
            )
        }
}
