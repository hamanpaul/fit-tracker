package com.hamanpaul.healthintegrator.data

sealed interface TrainingMutationResult<out T> {
    data class Applied<T>(val value: T) : TrainingMutationResult<T>
    data object NotFound : TrainingMutationResult<Nothing>
    data object FinishedWorkout : TrainingMutationResult<Nothing>
    data class Failed(val cause: Throwable) : TrainingMutationResult<Nothing>
}

data class WorkoutMetadataUpdate(
    val subject: String,
    val colorLabel: String,
    val scheduledDate: String,
)
