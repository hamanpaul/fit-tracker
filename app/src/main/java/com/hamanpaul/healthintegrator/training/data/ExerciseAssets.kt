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

    /** nameZh 缺漏時退回英文名；family 由主要肌群推得。 */
    fun parse(text: String): List<Exercise> = json.decodeFromString(ListSerializer(ExerciseDto.serializer()), text).map {
        Exercise(
            it.id, it.name, it.nameZh?.ifBlank { null } ?: it.name, FamilyClassifier.classify(it.primaryMuscles),
            it.category, it.primaryMuscles, it.secondaryMuscles, it.equipment, it.mechanic, it.level, it.force,
            it.instructions,
        )
    }
}

/** 專案生成的 873 張離線動作圖示（256×256 WebP）；沒有任何網路來源。 */
object ExerciseImages {
    fun assetPath(id: String): String = "exercise_images/$id.webp"
    fun assetUri(id: String): String = "file:///android_asset/${assetPath(id)}"
}
