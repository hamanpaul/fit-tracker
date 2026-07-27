package com.hamanpaul.healthintegrator.training.model

import com.hamanpaul.healthintegrator.ui.training.components.WorkoutColorUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class WorkoutColorTest {

    @Test
    fun workoutColor_hasAtLeastEightColors() {
        assertTrue(
            "WorkoutColor entries count should be at least 8, but was ${WorkoutColor.entries.size}",
            WorkoutColor.entries.size >= 8
        )
    }

    @Test
    fun workoutColor_fromKey_returnsCorrectEnum() {
        for (color in WorkoutColor.entries) {
            assertEquals(color, WorkoutColor.fromKey(color.key))
        }
        assertEquals(WorkoutColor.DEFAULT, WorkoutColor.fromKey("INVALID_KEY"))
        assertEquals(WorkoutColor.DEFAULT, WorkoutColor.fromKey(null))
    }

    @Test
    fun workoutColorUi_allColorsAreMappedAndUnique() {
        val mappedColors = WorkoutColor.entries.map { WorkoutColorUi.color(it) }
        val uniqueColors = mappedColors.toSet()
        assertEquals(
            "Each WorkoutColor should map to a unique Compose Color",
            WorkoutColor.entries.size,
            uniqueColors.size
        )
    }

    @Test
    fun workoutColorUi_colorsHaveHighContrastAndDistinctness() {
        val colors = WorkoutColor.entries.map { it to WorkoutColorUi.color(it) }
        // Verify distinctness: check pairwise color distance in RGB space
        for (i in colors.indices) {
            for (j in i + 1 until colors.indices.endInclusive + 1) {
                val (colorA, uiColorA) = colors[i]
                val (colorB, uiColorB) = colors[j]
                
                val rDiff = uiColorA.red - uiColorB.red
                val gDiff = uiColorA.green - uiColorB.green
                val bDiff = uiColorA.blue - uiColorB.blue
                val distance = sqrt(rDiff * rDiff + gDiff * gDiff + bDiff * bDiff)

                assertTrue(
                    "Colors ${colorA.name} and ${colorB.name} are too similar (distance: $distance)",
                    distance >= 0.15
                )
            }
        }
    }
}
