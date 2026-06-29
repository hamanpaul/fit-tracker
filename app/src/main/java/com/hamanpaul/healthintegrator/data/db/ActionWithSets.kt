package com.hamanpaul.healthintegrator.data.db

import androidx.room.Embedded
import androidx.room.Relation

data class ActionWithSets(
    @Embedded val action: WorkoutExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "workoutExerciseId")
    val sets: List<WorkoutSetEntity>,
)
