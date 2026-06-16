package com.hamanpaul.healthintegrator.data

import android.content.Context
import com.hamanpaul.healthintegrator.data.db.ExerciseDao
import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.training.data.ExerciseJson

class ExerciseSeeder(private val context: Context, private val dao: ExerciseDao) {
    /** 若動作表為空，讀 assets/exercises.json seed 一次。 */
    fun seedIfEmpty() {
        if (dao.count() > 0) return
        val text = context.assets.open("exercises.json").bufferedReader().use { it.readText() }
        val entities = ExerciseJson.parse(text).map {
            ExerciseEntity(
                id = it.id, name = it.name, nameZh = it.nameZh, family = it.family,
                category = it.category,
                primaryMuscles = it.primaryMuscles, secondaryMuscles = it.secondaryMuscles,
                equipment = it.equipment, mechanic = it.mechanic, level = it.level,
                force = it.force, instructions = it.instructions,
            )
        }
        dao.insertAll(entities)
    }
}
