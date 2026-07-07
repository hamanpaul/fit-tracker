package com.hamanpaul.healthintegrator.data

import android.content.Context
import com.hamanpaul.healthintegrator.data.db.ExerciseDao
import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.training.data.ExerciseJson

class ExerciseSeeder(private val context: Context, private val dao: ExerciseDao) {
    /** 若動作表為空，讀 assets/exercises.json seed 一次。 */
    fun seedIfEmpty() {
        if (dao.count() > 0) return
        dao.insertAll(loadEntities())
    }

    /** 全量 upsert（INSERT OR REPLACE）：library version 升版時刷新既有裝置的 nameZh 等欄位。
     *  workout_sets 以 exerciseId 字串參照、無 FK 指向 exercises，upsert 不影響既有訓練記錄。 */
    fun upsertAll() {
        dao.upsertAll(loadEntities())
    }

    private fun loadEntities(): List<ExerciseEntity> {
        val text = context.assets.open("exercises.json").bufferedReader().use { it.readText() }
        return ExerciseJson.parse(text).map {
            ExerciseEntity(
                id = it.id, name = it.name, nameZh = it.nameZh, family = it.family,
                category = it.category,
                primaryMuscles = it.primaryMuscles, secondaryMuscles = it.secondaryMuscles,
                equipment = it.equipment, mechanic = it.mechanic, level = it.level,
                force = it.force, instructions = it.instructions,
            )
        }
    }
}
