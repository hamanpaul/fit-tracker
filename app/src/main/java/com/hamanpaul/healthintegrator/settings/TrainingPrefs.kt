package com.hamanpaul.healthintegrator.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hamanpaul.healthintegrator.data.db.Converters
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.session.Locations
import kotlinx.coroutines.flow.first

private val Context.trainingPrefs by preferencesDataStore(name = "training_prefs")

/** 重訓設定：顯示單位（預設 KG）、體重／MET（手填）、地點清單。 */
class TrainingPrefs(context: Context) {
    private val store = context.applicationContext.trainingPrefs
    private val lists = Converters()

    private suspend fun <T> get(key: Preferences.Key<T>): T? = store.data.first()[key]
    private suspend fun <T> set(key: Preferences.Key<T>, value: T) { store.edit { it[key] = value } }

    suspend fun weightUnit(): WeightUnit =
        get(UNIT).let { name -> WeightUnit.entries.firstOrNull { it.name == name } } ?: WeightUnit.KG
    suspend fun setWeightUnit(u: WeightUnit) = set(UNIT, u.name)

    /** 體重(kg)，未設定回 0.0。 */
    suspend fun bodyweightKg(): Double = get(BODYWEIGHT) ?: 0.0
    suspend fun setBodyweightKg(v: Double) = set(BODYWEIGHT, v)

    suspend fun met(): Double = get(MET) ?: 5.0
    suspend fun setMet(v: Double) = set(MET, v)

    suspend fun locations(): List<String> =
        get(LOCATIONS)?.let { runCatching { lists.toList(it) }.getOrNull() } ?: Locations.DEFAULTS
    suspend fun setLocations(list: List<String>) = set(LOCATIONS, lists.fromList(list))

    /** 已 seed 進 Room 的動作庫版本；未設定回 0。 */
    suspend fun exerciseLibraryVersion(): Int = get(LIBRARY_VERSION) ?: 0
    suspend fun setExerciseLibraryVersion(v: Int) = set(LIBRARY_VERSION, v)

    /** 重設使用者設定，但保留動作庫版本，避免非預期 re-seed。 */
    suspend fun resetUserPreferences() {
        store.edit { prefs -> listOf(UNIT, BODYWEIGHT, MET, LOCATIONS).forEach { prefs.remove(it) } }
    }

    private companion object {
        val UNIT = stringPreferencesKey("weight_unit")
        val BODYWEIGHT = doublePreferencesKey("bodyweight_kg")
        val MET = doublePreferencesKey("met")
        val LOCATIONS = stringPreferencesKey("locations")
        val LIBRARY_VERSION = intPreferencesKey("exercise_library_version")
    }
}
