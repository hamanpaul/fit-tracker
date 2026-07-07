package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.model.WorkoutExercise
import org.junit.Assert.assertEquals
import org.junit.Test

class ActionCountsByExerciseTest {
    private fun action(id: Long, ex: String) =
        WorkoutExercise(id = id, workoutId = 1L, exerciseId = ex, actionIndex = id.toInt())

    @Test fun empty_in_empty_out() {
        assertEquals(emptyMap<String, Int>(), ExerciseUsageAgg.actionCountsByExercise(emptyList()))
    }

    @Test fun counts_duplicate_action_cards_per_exercise() {
        val actions = listOf(action(1, "squat"), action(2, "squat"), action(3, "bench"))
        assertEquals(
            mapOf("squat" to 2, "bench" to 1),
            ExerciseUsageAgg.actionCountsByExercise(actions),
        )
    }
}
