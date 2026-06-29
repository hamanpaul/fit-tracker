package com.hamanpaul.healthintegrator.training.model

data class WorkoutSet(
    val exerciseId: String,
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val restSeconds: Int? = null,
    val fatigue: Fatigue? = null,
    val completedAt: Long = 0L,
    val id: Long = 0L,
)
