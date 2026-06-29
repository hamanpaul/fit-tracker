package com.hamanpaul.healthintegrator.training.library

import com.hamanpaul.healthintegrator.training.model.Exercise

enum class MovementPattern(val label: String) {
    PUSH("推"), PULL("拉"), LOWER_LIMB("下肢"), CORE("核心"), OTHER("其他");

    companion object {
        val ALL = listOf(PUSH, PULL, LOWER_LIMB, CORE, OTHER)
        private val LEGS = setOf("quadriceps", "hamstrings", "glutes", "calves", "adductors", "abductors")

        fun classify(exercise: Exercise): MovementPattern {
            when (exercise.force?.lowercase()) {
                "pull" -> return PULL
                "push" -> return PUSH
            }
            val m = exercise.primaryMuscles.map { it.lowercase() }.toSet()
            return when {
                m.any { it in LEGS } -> LOWER_LIMB
                "abdominals" in m -> CORE
                else -> OTHER
            }
        }
    }
}
