package com.hamanpaul.healthintegrator.training.data

import com.hamanpaul.healthintegrator.training.library.FamilyClassifier
import com.hamanpaul.healthintegrator.training.model.Exercise
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
private data class ExerciseDto(
    val id: String,
    val name: String,
    val nameZh: String? = null,
    val category: String? = null,
    val primaryMuscles: List<String> = emptyList(),
    val secondaryMuscles: List<String> = emptyList(),
    val equipment: String? = null,
    val mechanic: String? = null,
    val level: String? = null,
    val force: String? = null,
    val instructions: List<String> = emptyList(),
)

object ExerciseJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<Exercise> =
        json.decodeFromString(ListSerializer(ExerciseDto.serializer()), text)
            .map {
                Exercise(
                    id = it.id,
                    name = it.name,
                    nameZh = it.nameZh?.takeIf { z -> z.isNotBlank() } ?: it.name,
                    family = FamilyClassifier.classify(it.primaryMuscles),
                    category = it.category,
                    primaryMuscles = it.primaryMuscles,
                    secondaryMuscles = it.secondaryMuscles,
                    equipment = it.equipment,
                    mechanic = it.mechanic,
                    level = it.level,
                    force = it.force,
                    instructions = it.instructions,
                )
            }
}
