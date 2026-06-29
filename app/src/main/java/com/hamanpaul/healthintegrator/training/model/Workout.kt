package com.hamanpaul.healthintegrator.training.model

data class Workout(
    val id: Long = 0L,
    val name: String? = null,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val note: String? = null,
    val sets: List<WorkoutSet> = emptyList(),
    val subject: String? = null,
    val colorLabel: String? = null,
    val scheduledDate: String? = null,
)
