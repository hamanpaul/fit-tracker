package com.hamanpaul.healthintegrator.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface WorkoutDao {
    @Insert fun insertWorkout(w: WorkoutEntity): Long
    @Update fun updateWorkout(w: WorkoutEntity)
    @Insert fun insertSet(s: WorkoutSetEntity): Long

    @Query("SELECT * FROM workout_sets WHERE workoutId = :id ORDER BY setIndex")
    fun setsFor(id: Long): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_sets WHERE exerciseId = :exId ORDER BY completedAt")
    fun historyFor(exId: String): List<WorkoutSetEntity>

    @Query("SELECT * FROM workouts ORDER BY startedAt DESC")
    fun allWorkouts(): List<WorkoutEntity>

    @Query("SELECT * FROM workouts WHERE id = :id")
    fun workoutById(id: Long): WorkoutEntity?

    @Insert fun insertWorkoutExercise(we: WorkoutExerciseEntity): Long

    @Query("SELECT * FROM workout_exercises WHERE workoutId = :id ORDER BY actionIndex")
    fun exercisesForWorkout(id: Long): List<WorkoutExerciseEntity>

    @Query("SELECT * FROM workout_sets WHERE workoutExerciseId = :weId ORDER BY setIndex")
    fun setsForWorkoutExercise(weId: Long): List<WorkoutSetEntity>

    @Query("UPDATE workout_sets SET reps = :reps, weightKg = :weightKg, restSeconds = :restSeconds, fatigue = :fatigue WHERE id = :setId")
    fun updateSetValues(setId: Long, reps: Int, weightKg: Double, restSeconds: Int?, fatigue: String?)
}
