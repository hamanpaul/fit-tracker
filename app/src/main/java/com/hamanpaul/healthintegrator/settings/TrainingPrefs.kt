package com.hamanpaul.healthintegrator.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.session.Locations
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private val Context.trainingPrefs by preferencesDataStore(name = "training_prefs")

/** 重訓設定:顯示單位(預設 KG)、自動倒數(預設關閉)、預設休息秒數。 */
class TrainingPrefs(private val context: Context) {
    private val kUnit = stringPreferencesKey("weight_unit")
    private val kAuto = booleanPreferencesKey("auto_rest_countdown")
    private val kDefaultRest = intPreferencesKey("default_rest_seconds")
    private val kBodyweight = doublePreferencesKey("bodyweight_kg")
    private val kMet = doublePreferencesKey("met")
    private val kLocations = stringPreferencesKey("locations")
    private val locJson = Json
    private val locSer = ListSerializer(String.serializer())

    suspend fun weightUnit(): WeightUnit =
        context.trainingPrefs.data.first()[kUnit]
            ?.let { runCatching { WeightUnit.valueOf(it) }.getOrNull() } ?: WeightUnit.KG

    suspend fun setWeightUnit(u: WeightUnit) {
        context.trainingPrefs.edit { it[kUnit] = u.name }
    }

    /** 自動倒數預設關閉。 */
    suspend fun autoRestCountdownEnabled(): Boolean =
        context.trainingPrefs.data.first()[kAuto] ?: false

    suspend fun setAutoRestCountdown(enabled: Boolean) {
        context.trainingPrefs.edit { it[kAuto] = enabled }
    }

    suspend fun defaultRestSeconds(): Int =
        context.trainingPrefs.data.first()[kDefaultRest] ?: 90

    suspend fun setDefaultRestSeconds(seconds: Int) {
        context.trainingPrefs.edit { it[kDefaultRest] = seconds }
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
}
