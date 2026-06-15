package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WorkoutSet

object Tonnage {
    fun session(sets: List<WorkoutSet>): Double = sets.sumOf { it.weightKg * it.reps }
}
