package com.hamanpaul.healthintegrator.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.hamanpaul.healthintegrator.data.TrainingMutationResult
import com.hamanpaul.healthintegrator.data.WorkoutMetadataUpdate

@Dao
interface WorkoutDao {
    @Insert fun insertWorkout(w: WorkoutEntity): Long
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

    @Query("SELECT * FROM workout_exercises WHERE workoutId = :id ORDER BY actionIndex, id")
    fun exercisesForWorkout(id: Long): List<WorkoutExerciseEntity>

    @Query("SELECT * FROM workout_sets WHERE workoutExerciseId = :weId ORDER BY setIndex, id")
    fun setsForWorkoutExercise(weId: Long): List<WorkoutSetEntity>

    @Query("UPDATE workout_sets SET reps = :reps, weightKg = :weightKg, restSeconds = :restSeconds, fatigue = :fatigue WHERE id = :setId")
    fun updateSetValuesRow(setId: Long, reps: Int, weightKg: Double, restSeconds: Int?, fatigue: String?): Int

    @Query("SELECT COALESCE(MAX(actionIndex), 0) + 1 FROM workout_exercises WHERE workoutId = :workoutId")
    fun nextActionIndex(workoutId: Long): Int

    @Query("SELECT COALESCE(MAX(setIndex), 0) + 1 FROM workout_sets WHERE workoutExerciseId = :weId")
    fun nextSetIndex(weId: Long): Int

    @Transaction
    @Query("SELECT * FROM workout_exercises WHERE workoutId = :id ORDER BY actionIndex, id")
    fun actionsWithSets(id: Long): List<ActionWithSets>

    @Query("SELECT * FROM workout_exercises WHERE id = :actionId AND workoutId = :workoutId LIMIT 1")
    fun actionOwnedBy(workoutId: Long, actionId: Long): WorkoutExerciseEntity?

    @Query("SELECT * FROM workout_sets WHERE id = :setId LIMIT 1")
    fun setById(setId: Long): WorkoutSetEntity?

    @Query("SELECT * FROM workout_sets WHERE id = :setId AND workoutId = :workoutId AND workoutExerciseId = :actionId LIMIT 1")
    fun setOwnedBy(workoutId: Long, actionId: Long, setId: Long): WorkoutSetEntity?

    @Query(
        "UPDATE workouts SET name = :subject, subject = :subject, colorLabel = :colorLabel, " +
            "scheduledDate = :scheduledDate WHERE id = :workoutId",
    )
    fun updateWorkoutMetadataRow(
        workoutId: Long,
        subject: String,
        colorLabel: String,
        scheduledDate: String,
    ): Int

    @Query("UPDATE workouts SET finishedAt = :finishedAt, note = COALESCE(:note, note) WHERE id = :workoutId")
    fun finishWorkoutRow(workoutId: Long, finishedAt: Long, note: String?): Int

    @Query("DELETE FROM workouts WHERE id = :workoutId")
    fun deleteWorkoutRow(workoutId: Long): Int

    @Query("DELETE FROM workout_exercises WHERE id = :actionId AND workoutId = :workoutId")
    fun deleteActionRow(workoutId: Long, actionId: Long): Int

    @Query("DELETE FROM workout_sets WHERE id = :setId AND workoutId = :workoutId AND workoutExerciseId = :actionId")
    fun deleteSetRow(workoutId: Long, actionId: Long, setId: Long): Int

    @Query("UPDATE workout_exercises SET actionIndex = :actionIndex WHERE id = :actionId")
    fun updateActionIndexRow(actionId: Long, actionIndex: Int): Int

    @Query("UPDATE workout_sets SET setIndex = :setIndex WHERE id = :setId")
    fun updateSetIndexRow(setId: Long, setIndex: Int): Int

    @Transaction
    fun updateWorkoutMetadataGuarded(
        workoutId: Long,
        update: WorkoutMetadataUpdate,
    ): TrainingMutationResult<Unit> {
        if (workoutById(workoutId) == null) return TrainingMutationResult.NotFound
        val updated = updateWorkoutMetadataRow(
            workoutId = workoutId,
            subject = update.subject,
            colorLabel = update.colorLabel,
            scheduledDate = update.scheduledDate,
        )
        return if (updated == 1) appliedUnit() else TrainingMutationResult.NotFound
    }

    @Transaction
    fun deleteWorkoutGuarded(workoutId: Long): TrainingMutationResult<Unit> =
        if (deleteWorkoutRow(workoutId) == 1) appliedUnit() else TrainingMutationResult.NotFound

    @Transaction
    fun finishWorkoutGuarded(
        workoutId: Long,
        finishedAt: Long,
        note: String?,
    ): TrainingMutationResult<Unit> {
        val workout = workoutById(workoutId) ?: return TrainingMutationResult.NotFound
        if (workout.finishedAt != null) return TrainingMutationResult.FinishedWorkout
        return if (finishWorkoutRow(workoutId, finishedAt, note) == 1) {
            appliedUnit()
        } else {
            TrainingMutationResult.NotFound
        }
    }

    @Transaction
    fun insertActionGuarded(
        workoutId: Long,
        exerciseId: String,
    ): TrainingMutationResult<Long> {
        val workout = workoutById(workoutId) ?: return TrainingMutationResult.NotFound
        if (workout.finishedAt != null) return TrainingMutationResult.FinishedWorkout
        val actionId = insertWorkoutExercise(
            WorkoutExerciseEntity(
                workoutId = workoutId,
                exerciseId = exerciseId,
                actionIndex = nextActionIndex(workoutId),
            ),
        )
        return TrainingMutationResult.Applied(actionId)
    }

    @Transaction
    fun insertSetGuarded(
        workoutId: Long,
        actionId: Long,
        set: WorkoutSetEntity,
    ): TrainingMutationResult<Long> {
        val workout = workoutById(workoutId) ?: return TrainingMutationResult.NotFound
        if (workout.finishedAt != null) return TrainingMutationResult.FinishedWorkout
        val action = actionOwnedBy(workoutId, actionId) ?: return TrainingMutationResult.NotFound
        val setId = insertSet(
            set.copy(
                id = 0,
                workoutId = action.workoutId,
                exerciseId = action.exerciseId,
                setIndex = nextSetIndex(action.id),
                workoutExerciseId = action.id,
            ),
        )
        return TrainingMutationResult.Applied(setId)
    }

    @Transaction
    fun updateSetGuarded(
        workoutId: Long,
        actionId: Long,
        setId: Long,
        reps: Int,
        weightKg: Double,
        restSeconds: Int?,
        fatigue: String?,
    ): TrainingMutationResult<Unit> {
        val workout = workoutById(workoutId) ?: return TrainingMutationResult.NotFound
        if (workout.finishedAt != null) return TrainingMutationResult.FinishedWorkout
        if (actionOwnedBy(workoutId, actionId) == null) return TrainingMutationResult.NotFound
        if (setOwnedBy(workoutId, actionId, setId) == null) return TrainingMutationResult.NotFound
        return if (updateSetValuesRow(setId, reps, weightKg, restSeconds, fatigue) == 1) {
            appliedUnit()
        } else {
            TrainingMutationResult.NotFound
        }
    }

    @Transaction
    fun updateSetGuardedById(
        setId: Long,
        reps: Int,
        weightKg: Double,
        restSeconds: Int?,
        fatigue: String?,
    ): TrainingMutationResult<Unit> {
        val set = setById(setId) ?: return TrainingMutationResult.NotFound
        val actionId = set.workoutExerciseId ?: return TrainingMutationResult.NotFound
        return updateSetGuarded(
            workoutId = set.workoutId,
            actionId = actionId,
            setId = setId,
            reps = reps,
            weightKg = weightKg,
            restSeconds = restSeconds,
            fatigue = fatigue,
        )
    }

    @Transaction
    fun deleteActionGuarded(
        workoutId: Long,
        actionId: Long,
    ): TrainingMutationResult<Unit> {
        val workout = workoutById(workoutId) ?: return TrainingMutationResult.NotFound
        if (workout.finishedAt != null) return TrainingMutationResult.FinishedWorkout
        if (actionOwnedBy(workoutId, actionId) == null) return TrainingMutationResult.NotFound
        if (deleteActionRow(workoutId, actionId) != 1) return TrainingMutationResult.NotFound
        exercisesForWorkout(workoutId).forEachIndexed { index, action ->
            updateActionIndexRow(action.id, index + 1)
        }
        return appliedUnit()
    }

    @Transaction
    fun deleteSetGuarded(
        workoutId: Long,
        actionId: Long,
        setId: Long,
    ): TrainingMutationResult<Unit> {
        val workout = workoutById(workoutId) ?: return TrainingMutationResult.NotFound
        if (workout.finishedAt != null) return TrainingMutationResult.FinishedWorkout
        if (actionOwnedBy(workoutId, actionId) == null) return TrainingMutationResult.NotFound
        if (setOwnedBy(workoutId, actionId, setId) == null) return TrainingMutationResult.NotFound
        if (deleteSetRow(workoutId, actionId, setId) != 1) return TrainingMutationResult.NotFound
        setsForWorkoutExercise(actionId).forEachIndexed { index, set ->
            updateSetIndexRow(set.id, index + 1)
        }
        return appliedUnit()
    }

    @Transaction
    fun reorderActionsGuarded(
        workoutId: Long,
        orderedActionIds: List<Long>,
    ): TrainingMutationResult<Unit> {
        val workout = workoutById(workoutId) ?: return TrainingMutationResult.NotFound
        if (workout.finishedAt != null) return TrainingMutationResult.FinishedWorkout
        orderedActionIds.forEachIndexed { index, actionId ->
            if (actionOwnedBy(workoutId, actionId) == null) return TrainingMutationResult.NotFound
            updateActionIndexRow(actionId, index)
        }
        return appliedUnit()
    }

    fun reorderActions(
        workoutId: Long,
        orderedActionIds: List<Long>,
    ): TrainingMutationResult<Unit> = reorderActionsGuarded(workoutId, orderedActionIds)

    private fun appliedUnit(): TrainingMutationResult<Unit> =
        TrainingMutationResult.Applied(Unit)
}
