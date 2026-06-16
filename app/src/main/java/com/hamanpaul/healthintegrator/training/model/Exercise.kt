package com.hamanpaul.healthintegrator.training.model

data class Exercise(
    val id: String,
    val name: String,
    val nameZh: String,
    val family: String,
    val category: String?,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: String?,
    val mechanic: String?,
    val level: String?,
    val force: String?,
    val instructions: List<String>,
)
