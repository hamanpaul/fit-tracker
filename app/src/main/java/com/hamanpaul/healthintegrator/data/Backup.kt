package com.hamanpaul.healthintegrator.data

import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import com.hamanpaul.healthintegrator.settings.SavedSettings
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.InputStream
import java.io.OutputStream

/** 匯出檔的內容：全部訓練與設定。動作庫內建在 App 裡，不必匯出。欄位有不相容的更動時要提高 [FORMAT]。 */
@Serializable
data class Backup(
    val app: String,
    val format: Int,
    val settings: SavedSettings,
    val workouts: List<WorkoutEntity>,
    val actions: List<WorkoutExerciseEntity>,
    val sets: List<WorkoutSetEntity>,
) {
    /** 沒有重複的 id，而且每個動作與組數都找得到所屬的訓練與動作。 */
    private fun isConsistent(): Boolean {
        val workoutIds = workouts.mapTo(HashSet()) { it.id }
        val actionIds = actions.mapTo(HashSet()) { it.id }
        return workoutIds.size == workouts.size && actionIds.size == actions.size && sets.distinctBy { it.id }.size == sets.size &&
            actions.all { it.workoutId in workoutIds } &&
            sets.all { it.workoutId in workoutIds && (it.workoutExerciseId == null || it.workoutExerciseId in actionIds) }
    }

    @OptIn(ExperimentalSerializationApi::class)
    companion object {
        const val APP = "fit-tracker"
        const val FORMAT = 1
        private val json = Json { ignoreUnknownKeys = true }

        fun write(backup: Backup, out: OutputStream) = json.encodeToStream(serializer(), backup, out)

        /** 不是匯出檔、內容不完整或互相矛盾，或由更新的版本匯出時丟出例外。 */
        fun read(input: InputStream): Backup = json.decodeFromStream(serializer(), input).also {
            require(it.app == APP && it.format in 1..FORMAT) { "不支援的匯出檔：${it.app} ${it.format}" }
            require(it.isConsistent()) { "匯出檔內容互相矛盾" }
        }
    }
}
