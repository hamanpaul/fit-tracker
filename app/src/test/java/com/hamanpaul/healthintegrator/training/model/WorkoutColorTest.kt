package com.hamanpaul.healthintegrator.training.model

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
        val mappedColors = WorkoutColor.entries.map { it.argb }
        val uniqueColors = mappedColors.toSet()
        assertEquals(
            "Each WorkoutColor should map to a unique color",
            WorkoutColor.entries.size,
            uniqueColors.size
        )
    }

    @Test
    fun workoutColorUi_colorsHaveHighContrastAndDistinctness() {
        val colors = WorkoutColor.entries.map { it to it.argb }
        // Verify distinctness: check pairwise color distance in RGB space
        for (i in colors.indices) {
            for (j in i + 1 until colors.indices.endInclusive + 1) {
                val (colorA, uiColorA) = colors[i]
                val (colorB, uiColorB) = colors[j]
                
                fun diff(shift: Int) = ((uiColorA shr shift and 0xFF) - (uiColorB shr shift and 0xFF)) / 255f
                val rDiff = diff(16)
                val gDiff = diff(8)
                val bDiff = diff(0)
                val distance = sqrt(rDiff * rDiff + gDiff * gDiff + bDiff * bDiff)

                assertTrue(
                    "Colors ${colorA.name} and ${colorB.name} are too similar (distance: $distance)",
                    distance >= 0.15
                )
            }
        }
    }
}
