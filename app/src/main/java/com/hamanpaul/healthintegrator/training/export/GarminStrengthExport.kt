package com.hamanpaul.healthintegrator.training.export

import com.hamanpaul.healthintegrator.training.model.WorkoutSet

object GarminStrengthExport {
    fun build(workoutId: Long, startedAt: Long, finishedAt: Long?, sets: List<WorkoutSet>): GarminStrengthPayload =
        GarminStrengthPayload(
            recordUid = "workout-$workoutId-$startedAt",
            startedAt = startedAt,
            finishedAt = finishedAt,
            sets = sets.map { GarminSetDto(it.exerciseId, it.setIndex, it.weightKg, it.reps) },
        )
}
