package com.hamanpaul.healthintegrator.training.export

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GarminSetDto(
    @SerialName("exercise_id") val exerciseId: String,
    @SerialName("set_index") val setIndex: Int,
    @SerialName("weight_kg") val weightKg: Double,
    val reps: Int,
)

@Serializable
data class GarminStrengthPayload(
    val schema: String = "garmin-strength/v1",
    @SerialName("record_uid") val recordUid: String,
    @SerialName("started_at") val startedAt: Long,
    @SerialName("finished_at") val finishedAt: Long?,
    val sets: List<GarminSetDto>,
)

object GarminStrengthJson {
    private val json = Json { encodeDefaults = true; explicitNulls = false }
    fun encode(p: GarminStrengthPayload): String = json.encodeToString(GarminStrengthPayload.serializer(), p)
    fun bytes(p: GarminStrengthPayload): ByteArray = encode(p).toByteArray(Charsets.UTF_8)
}
