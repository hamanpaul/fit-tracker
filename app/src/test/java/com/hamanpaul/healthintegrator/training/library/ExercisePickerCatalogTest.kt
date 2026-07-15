package com.hamanpaul.healthintegrator.training.library

import com.hamanpaul.healthintegrator.training.data.ExerciseJson
import com.hamanpaul.healthintegrator.training.model.Exercise
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExercisePickerCatalogTest {
    private fun exercise(
        id: String,
        equipment: String?,
        family: String = "胸",
        nameZh: String = id,
    ) = Exercise(
        id = id,
        name = id,
        nameZh = nameZh,
        family = family,
        category = "strength",
        primaryMuscles = emptyList(),
        secondaryMuscles = emptyList(),
        equipment = equipment,
        mechanic = null,
        level = null,
        force = null,
        instructions = emptyList(),
    )

    @Test
    fun exact_section_order_recent_limit_and_first_match_dedupe() {
        val exercises = listOf(
            exercise("r1", "barbell"), exercise("r2", "dumbbell"),
            exercise("r3", "cable"), exercise("r4", "machine"),
            exercise("r5", "body only"), exercise("r6", "barbell", nameZh = "丙"),
            exercise("s1", "dumbbell"), exercise("s2", "machine"),
            exercise("barbell-z", "barbell", nameZh = "乙"),
            exercise("barbell-a", "barbell", nameZh = "甲"),
            exercise("dumbbell", "dumbbell"), exercise("cable", "cable"),
            exercise("machine", "machine"), exercise("body", "body only"),
            exercise("kettlebell", "kettlebells"), exercise("none", null),
            exercise("other-family", "barbell", family = "背"),
        )

        val sections = ExercisePickerCatalog.sectionsForFamily(
            family = "胸",
            exercises = exercises,
            recentExerciseIds = listOf("other-family", "r1", "r1", "r2", "r3", "r4", "r5", "r6"),
            suggestedExerciseIds = listOf("r1", "s1", "s2", "s1"),
        )

        assertEquals(
            listOf(
                ExerciseSectionKind.RECENT,
                ExerciseSectionKind.SUGGESTED,
                ExerciseSectionKind.BARBELL,
                ExerciseSectionKind.DUMBBELL,
                ExerciseSectionKind.CABLE,
                ExerciseSectionKind.MACHINE,
                ExerciseSectionKind.BODY_ONLY,
                ExerciseSectionKind.OTHER,
            ),
            sections.map { it.kind },
        )
        assertEquals(listOf("r1", "r2", "r3", "r4", "r5"), sections[0].exercises.map { it.id })
        assertEquals(listOf("s1", "s2"), sections[1].exercises.map { it.id })
        assertEquals(listOf("r6", "barbell-z", "barbell-a"), sections[2].exercises.map { it.id })

        val outputIds = sections.flatMap { it.exercises }.map { it.id }
        val expectedIds = exercises.filter { it.family == "胸" }.map { it.id }
        assertEquals(expectedIds.toSet(), outputIds.toSet())
        assertEquals(outputIds.size, outputIds.distinct().size)
        assertFalse("其他 family 不得混入", "other-family" in outputIds)
        assertEquals(listOf("kettlebell", "none"), sections.last().exercises.map { it.id })
    }

    @Test
    fun bundled_873_exercises_are_reachable_once_across_seven_families() {
        val exercises = ExerciseJson.parse(File("src/main/assets/exercises.json").readText())
        val output = FamilyClassifier.ALL.flatMap { family ->
            ExercisePickerCatalog.sectionsForFamily(
                family = family,
                exercises = exercises,
                recentExerciseIds = emptyList(),
                suggestedExerciseIds = SuggestedExercises.BY_FAMILY.getValue(family),
            ).flatMap { it.exercises }
        }

        assertEquals(873, exercises.size)
        assertEquals(exercises.map { it.id }.toSet(), output.map { it.id }.toSet())
        assertEquals(873, output.map { it.id }.distinct().size)
        assertTrue(output.any { it.equipment == null })
    }
}
