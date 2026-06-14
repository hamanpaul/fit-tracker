package com.hamanpaul.healthintegrator.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import kotlinx.coroutines.flow.first

private val Context.trainingPrefs by preferencesDataStore(name = "training_prefs")

/** 重訓設定:顯示單位(預設 KG)、自動倒數(預設關閉)、預設休息秒數。 */
class TrainingPrefs(private val context: Context) {
    private val kUnit = stringPreferencesKey("weight_unit")
    private val kAuto = booleanPreferencesKey("auto_rest_countdown")
    private val kDefaultRest = intPreferencesKey("default_rest_seconds")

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
}
