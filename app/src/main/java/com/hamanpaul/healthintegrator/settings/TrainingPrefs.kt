package com.hamanpaul.healthintegrator.settings

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.preferencesDataStoreFile
import com.hamanpaul.healthintegrator.data.db.Converters
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.session.Locations
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

private val Context.trainingPrefs by preferencesDataStore(name = "training_prefs")

/** 改名前的版本會存 SMB 帳密與同步設定；功能已移除，升級後一併刪掉。 */
fun deleteRemovedFeatureSettings(context: Context) {
    context.deleteSharedPreferences("smb_secure")
    listOf("smb_settings", "sync_state").forEach { context.preferencesDataStoreFile(it).delete() }
}

/** 匯出檔中的設定；null 代表使用者沒改過，匯入後沿用預設值。 */
@Serializable
data class SavedSettings(
    val weightUnit: String? = null, val bodyweightKg: Double? = null, val met: Double? = null, val locations: List<String>? = null,
)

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

    suspend fun met(): Double = get(MET) ?: DEFAULT_MET
    suspend fun setMet(v: Double) = set(MET, v)

    suspend fun locations(): List<String> =
        get(LOCATIONS)?.let { runCatching { lists.toList(it) }.getOrNull() } ?: Locations.DEFAULTS
    suspend fun setLocations(list: List<String>) = set(LOCATIONS, lists.fromList(list))

    /** 已 seed 進 Room 的動作庫版本；未設定回 0。 */
    suspend fun exerciseLibraryVersion(): Int = get(LIBRARY_VERSION) ?: 0
    suspend fun setExerciseLibraryVersion(v: Int) = set(LIBRARY_VERSION, v)

    suspend fun saved() = SavedSettings(
        get(UNIT), get(BODYWEIGHT)?.takeIf(Double::isFinite), get(MET)?.takeIf(Double::isFinite), get(LOCATIONS)
            ?.let { runCatching { lists.toList(it) }.getOrNull() },
    )

    /** 以 [saved] 取代使用者設定，一次寫完；動作庫版本不變。 */
    suspend fun restore(saved: SavedSettings) {
        store.edit { prefs ->
            fun <T> put(key: Preferences.Key<T>, value: T?) { if (value == null) prefs.remove(key) else prefs[key] = value }
            put(UNIT, saved.weightUnit)
            put(BODYWEIGHT, saved.bodyweightKg)
            put(MET, saved.met)
            put(LOCATIONS, saved.locations?.let(lists::fromList))
        }
    }

    /** 重設使用者設定，但保留動作庫版本，避免非預期 re-seed。 */
    suspend fun resetUserPreferences() {
        restore(SavedSettings())
    }

    companion object {
        const val DEFAULT_MET = 5.0
        private val UNIT = stringPreferencesKey("weight_unit")
        private val BODYWEIGHT = doublePreferencesKey("bodyweight_kg")
        private val MET = doublePreferencesKey("met")
        private val LOCATIONS = stringPreferencesKey("locations")
        private val LIBRARY_VERSION = intPreferencesKey("exercise_library_version")
    }
}
