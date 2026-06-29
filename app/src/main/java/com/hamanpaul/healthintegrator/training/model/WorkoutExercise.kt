package com.hamanpaul.healthintegrator.training.model

data class WorkoutExercise(
    val id: Long = 0L,
    val workoutId: Long,
    val exerciseId: String,
    val actionIndex: Int,
    val sets: List<WorkoutSet> = emptyList(),
)
