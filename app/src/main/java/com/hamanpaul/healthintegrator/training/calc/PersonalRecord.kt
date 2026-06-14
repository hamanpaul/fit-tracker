package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WorkoutSet

data class PersonalRecord(val maxWeightKg: Double, val maxOneRmKg: Double)

fun personalRecordFromSets(sets: List<WorkoutSet>): PersonalRecord = PersonalRecord(
    maxWeightKg = sets.maxOfOrNull { it.weightKg } ?: 0.0,
    maxOneRmKg = sets.maxOfOrNull { OneRepMax.epley(it.weightKg, it.reps) } ?: 0.0,
)
