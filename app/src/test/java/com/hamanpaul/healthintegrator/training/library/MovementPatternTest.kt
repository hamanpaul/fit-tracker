package com.hamanpaul.healthintegrator.training.library

import com.hamanpaul.healthintegrator.training.model.Exercise
import org.junit.Assert.assertEquals
import org.junit.Test

class MovementPatternTest {
    private fun ex(force: String?, primary: List<String>) = Exercise(
        id = "x", name = "x", nameZh = "x", family = "腿", category = null,
        primaryMuscles = primary, secondaryMuscles = emptyList(), equipment = null,
        mechanic = null, level = null, force = force, instructions = emptyList(),
    )
    @Test fun force_drives_push_pull() {
        assertEquals(MovementPattern.PUSH, MovementPattern.classify(ex("push", listOf("chest"))))
        assertEquals(MovementPattern.PULL, MovementPattern.classify(ex("pull", listOf("lats"))))
    }
    @Test fun legs_and_core_by_muscle_when_no_force() {
        assertEquals(MovementPattern.LOWER_LIMB, MovementPattern.classify(ex(null, listOf("quadriceps"))))
        assertEquals(MovementPattern.CORE, MovementPattern.classify(ex(null, listOf("abdominals"))))
        assertEquals(MovementPattern.OTHER, MovementPattern.classify(ex(null, listOf("shoulders"))))
    }
}
