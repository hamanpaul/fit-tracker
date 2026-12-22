package com.hamanpaul.healthintegrator.data

import android.content.Context
import com.hamanpaul.healthintegrator.data.db.ExerciseDao
import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.training.data.ExerciseJson

/** 把 assets/exercises.json 寫進動作表。訓練紀錄以 exerciseId 字串參照，re-seed 不影響既有紀錄。 */
class ExerciseSeeder(private val context: Context, private val dao: ExerciseDao) {
    fun seedIfEmpty() {
        if (dao.count() == 0) dao.insertAll(loadEntities())
    }

    fun upsertAll() = dao.upsertAll(loadEntities())

    private fun loadEntities(): List<ExerciseEntity> =
        ExerciseJson.parse(context.assets.open("exercises.json").bufferedReader().use { it.readText() })
}
