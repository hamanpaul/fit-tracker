package com.hamanpaul.healthintegrator.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.session.Locations
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private val Context.trainingPrefs by preferencesDataStore(name = "training_prefs")

/** 重訓設定：顯示單位（預設 KG）、體重/MET、地點清單。 */
class TrainingPrefs(private val context: Context) {
    private val kUnit = stringPreferencesKey("weight_unit")
    private val kBodyweight = doublePreferencesKey("bodyweight_kg")
    private val kMet = doublePreferencesKey("met")
    private val kLocations = stringPreferencesKey("locations")
    private val kLibraryVersion = intPreferencesKey("exercise_library_version")
    private val locJson = Json
    private val locSer = ListSerializer(String.serializer())

    suspend fun weightUnit(): WeightUnit =
        context.trainingPrefs.data.first()[kUnit]
            ?.let { runCatching { WeightUnit.valueOf(it) }.getOrNull() } ?: WeightUnit.KG

    suspend fun setWeightUnit(u: WeightUnit) {
        context.trainingPrefs.edit { it[kUnit] = u.name }
    }

    /** 體重(kg)。未設定回 0.0（手填為主；日後可由 Health Connect 撈）。 */
    suspend fun bodyweightKg(): Double = context.trainingPrefs.data.first()[kBodyweight] ?: 0.0
    suspend fun setBodyweightKg(v: Double) { context.trainingPrefs.edit { it[kBodyweight] = v } }

    /** MET 值（算 KCAL 用），預設 5.0。 */
    suspend fun met(): Double = context.trainingPrefs.data.first()[kMet] ?: 5.0
    suspend fun setMet(v: Double) { context.trainingPrefs.edit { it[kMet] = v } }

    /** 地點清單，未設定回 Locations.DEFAULTS。 */
    suspend fun locations(): List<String> =
        context.trainingPrefs.data.first()[kLocations]
            ?.let { runCatching { locJson.decodeFromString(locSer, it) }.getOrNull() }
            ?: Locations.DEFAULTS

    suspend fun setLocations(list: List<String>) {
        context.trainingPrefs.edit { it[kLocations] = locJson.encodeToString(locSer, list) }
    }

    private val kOnlineImages = booleanPreferencesKey("online_full_images")

    /** 線上載入高解析示範圖（GitHub free-exercise-db）。預設關閉：不預設對第三方連線。 */
    suspend fun onlineFullImages(): Boolean = context.trainingPrefs.data.first()[kOnlineImages] ?: false
    suspend fun setOnlineFullImages(v: Boolean) { context.trainingPrefs.edit { it[kOnlineImages] = v } }

    /** 重設使用者可調整的訓練設定，但保留動作庫版本，避免非預期 re-seed。 */
    suspend fun resetUserPreferences() {
        context.trainingPrefs.edit {
            it.remove(kUnit)
            it.remove(kBodyweight)
            it.remove(kMet)
            it.remove(kLocations)
            it.remove(kOnlineImages)
        }
    }

    /** 已 seed 進 Room 的動作庫版本；未設定回 0（首次安裝或升級自無此機制的舊版）。 */
    suspend fun exerciseLibraryVersion(): Int =
        context.trainingPrefs.data.first()[kLibraryVersion] ?: 0

    suspend fun setExerciseLibraryVersion(v: Int) {
        context.trainingPrefs.edit { it[kLibraryVersion] = v }
    }
}
