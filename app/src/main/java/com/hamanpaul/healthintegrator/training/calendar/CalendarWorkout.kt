package com.hamanpaul.healthintegrator.training.calendar

import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import java.time.LocalDate

data class CalendarWorkout(
    val id: Long,
    val date: LocalDate,
    val subject: String,
    val color: WorkoutColor,
)
