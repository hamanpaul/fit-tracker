package com.hamanpaul.healthintegrator.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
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

    /** 已完課（finishedAt 非 null）workout 的全部 sets，completedAt 新到舊——picker「歷史」維度資料源；單一 SQL 無 N+1。 */
    @Query("SELECT ws.* FROM workout_sets ws INNER JOIN workouts w ON w.id = ws.workoutId WHERE w.finishedAt IS NOT NULL ORDER BY ws.completedAt DESC")
    fun setsFromFinishedWorkouts(): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_sets WHERE exerciseId = :exId AND workoutId != :excludeWorkoutId ORDER BY completedAt")
    fun historyForExcludingWorkout(exId: String, excludeWorkoutId: Long): List<WorkoutSetEntity>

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

    @Query("SELECT COALESCE(MAX(actionIndex), 0) + 1 FROM workout_exercises WHERE workoutId = :workoutId")
    fun nextActionIndex(workoutId: Long): Int

    @Transaction
    fun insertActionNext(workoutId: Long, exerciseId: String): Long =
        insertWorkoutExercise(
            WorkoutExerciseEntity(workoutId = workoutId, exerciseId = exerciseId, actionIndex = nextActionIndex(workoutId)),
        )

    @Query("SELECT COALESCE(MAX(setIndex), 0) + 1 FROM workout_sets WHERE workoutExerciseId = :weId")
    fun nextSetIndex(weId: Long): Int

    @Transaction
    fun insertSetNext(s: WorkoutSetEntity): Long =
        insertSet(s.copy(setIndex = nextSetIndex(s.workoutExerciseId!!)))

    @Transaction
    @Query("SELECT * FROM workout_exercises WHERE workoutId = :id ORDER BY actionIndex")
    fun actionsWithSets(id: Long): List<ActionWithSets>
}
