package com.hamanpaul.healthintegrator.bodycomp

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class DropPayload(
    val schema: String = "health-bodycomp/v1",
    @SerialName("record_uid") val recordUid: String,
    @SerialName("captured_at") val capturedAt: String,
    @SerialName("local_date") val localDate: String,
    val source: String = "health-connect",
    @SerialName("source_app") val sourceApp: String? = null,
    @SerialName("weight_kg") val weightKg: Double? = null,
    @SerialName("body_fat_percent") val bodyFatPercent: Double? = null,
    @SerialName("lean_mass_kg") val leanMassKg: Double? = null,
    val bmi: Double? = null,
) {
    init {
        require(weightKg != null || bodyFatPercent != null) {
            "payload must have at least one of weight_kg / body_fat_percent"
        }
    }
}

object BodyCompJson {
    private val json = Json { encodeDefaults = true; explicitNulls = false }
    fun encode(p: DropPayload): String = json.encodeToString(DropPayload.serializer(), p)
    fun bytes(p: DropPayload): ByteArray = encode(p).toByteArray(Charsets.UTF_8)
}
