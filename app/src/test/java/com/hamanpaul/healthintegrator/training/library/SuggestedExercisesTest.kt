package com.hamanpaul.healthintegrator.training.library

import com.hamanpaul.healthintegrator.training.data.ExerciseJson
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestedExercisesTest {
    @Test
    fun curated_m3_ids_exist_are_unique_and_match_declared_family() {
        val exercises = ExerciseJson.parse(File("src/main/assets/exercises.json").readText())
        val byId = exercises.associateBy { it.id }
        val curatedIds = SuggestedExercises.BY_FAMILY.values.flatten()

        assertEquals(FamilyClassifier.ALL.toSet(), SuggestedExercises.BY_FAMILY.keys)
        assertEquals(curatedIds.size, curatedIds.distinct().size)
        assertTrue("M3 §6 curated 清單不得為空", curatedIds.isNotEmpty())

        SuggestedExercises.BY_FAMILY.forEach { (family, ids) ->
            ids.forEach { id ->
                val exercise = requireNotNull(byId[id]) { "curated id 不存在：$id" }
                assertEquals("curated id family 錯誤：$id", family, exercise.family)
            }
        }
    }
}
