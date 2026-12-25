package com.hamanpaul.healthintegrator.data.db

import androidx.room.*
import com.hamanpaul.healthintegrator.data.Backup
import com.hamanpaul.healthintegrator.data.TrainingMutationResult
import com.hamanpaul.healthintegrator.data.TrainingMutationResult.Applied
import com.hamanpaul.healthintegrator.data.TrainingMutationResult.FinishedWorkout
import com.hamanpaul.healthintegrator.data.TrainingMutationResult.NotFound
import com.hamanpaul.healthintegrator.data.WorkoutMetadataUpdate
import com.hamanpaul.healthintegrator.settings.SavedSettings

@Dao
interface ExerciseDao {
    @Insert fun insertAll(items: List<ExerciseEntity>)

    /** 動作庫升版 re-seed 用；exercises 未被任何 FK 參照，REPLACE 安全。 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAll(items: List<ExerciseEntity>)

    @Query("SELECT COUNT(*) FROM exercises")
    fun count(): Int

    @Query("SELECT * FROM exercises WHERE name LIKE '%' || :q || '%' ORDER BY name LIMIT 200")
    fun search(q: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE nameZh LIKE '%' || TRIM(:q) || '%' OR name LIKE '%' || TRIM(:q) || '%' ORDER BY nameZh LIMIT 200")
    fun searchZh(q: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE family = :family ORDER BY nameZh")
    fun byFamily(family: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE primaryMuscles LIKE '%' || :muscle || '%' ORDER BY name")
    fun byMuscle(muscle: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id IN (:ids)")
    fun byIds(ids: List<String>): List<ExerciseEntity>

    /** 全部動作；UI 用不到的長文字欄位（次要肌群、說明）回空清單，不搬進記憶體。 */
    @Query(
        "SELECT id, name, nameZh, family, category, primaryMuscles, '[]' AS secondaryMuscles, equipment, " +
            "mechanic, level, force, '[]' AS instructions FROM exercises ORDER BY nameZh",
    )
    fun all(): List<ExerciseEntity>
}

@Dao
interface WorkoutDao {
    @Insert fun insertWorkout(w: WorkoutEntity): Long
    @Insert fun insertWorkoutExercise(we: WorkoutExerciseEntity): Long
    @Insert fun insertSet(s: WorkoutSetEntity): Long

    @Query("SELECT * FROM workout_sets WHERE workoutId = :id ORDER BY setIndex")
    fun setsFor(id: Long): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_sets WHERE exerciseId = :exId ORDER BY completedAt")
    fun historyFor(exId: String): List<WorkoutSetEntity>

    /** 已完課的組數，新到舊；每個動作只取距其最後一組 25 小時內（含 DST 日）的列，足以算出最近一天的摘要。 */
    @Query(
        "SELECT ws.* FROM workout_sets ws INNER JOIN workouts w ON w.id = ws.workoutId INNER JOIN " +
            "(SELECT s.exerciseId AS exId, MAX(s.completedAt) AS lastAt FROM workout_sets s INNER JOIN workouts f " +
            "ON f.id = s.workoutId WHERE f.finishedAt IS NOT NULL GROUP BY s.exerciseId) l ON l.exId = ws.exerciseId " +
            "WHERE w.finishedAt IS NOT NULL AND ws.completedAt > l.lastAt - 90000000 ORDER BY ws.completedAt DESC",
    )
    fun setsFromFinishedWorkouts(): List<WorkoutSetEntity>

    /** 其他 workout 中這個動作的最後一組（最多一列）。 */
    @Query("SELECT * FROM workout_sets WHERE exerciseId = :exId AND workoutId != :excludeWorkoutId ORDER BY completedAt DESC, setIndex DESC LIMIT 1")
    fun historyForExcludingWorkout(exId: String, excludeWorkoutId: Long): List<WorkoutSetEntity>

    @Query("SELECT * FROM workouts ORDER BY startedAt DESC")
    fun allWorkouts(): List<WorkoutEntity>

    @Query("SELECT * FROM workouts WHERE id = :id")
    fun workoutById(id: Long): WorkoutEntity?

    @Query("SELECT * FROM workout_exercises WHERE workoutId = :id ORDER BY actionIndex, id")
    fun exercisesForWorkout(id: Long): List<WorkoutExerciseEntity>

    @Transaction
    @Query("SELECT * FROM workout_exercises WHERE workoutId = :id ORDER BY actionIndex, id")
    fun actionsWithSets(id: Long): List<ActionWithSets>

    @Query("SELECT * FROM workout_sets WHERE workoutExerciseId = :weId ORDER BY setIndex, id")
    fun setsForWorkoutExercise(weId: Long): List<WorkoutSetEntity>

    @Query("SELECT COALESCE(MAX(actionIndex), 0) + 1 FROM workout_exercises WHERE workoutId = :workoutId")
    fun nextActionIndex(workoutId: Long): Int

    @Query("SELECT COALESCE(MAX(setIndex), 0) + 1 FROM workout_sets WHERE workoutExerciseId = :weId")
    fun nextSetIndex(weId: Long): Int

    @Query("SELECT * FROM workout_exercises WHERE id = :actionId AND workoutId = :workoutId LIMIT 1")
    fun actionOwnedBy(workoutId: Long, actionId: Long): WorkoutExerciseEntity?

    @Query("SELECT * FROM workout_sets WHERE id = :setId LIMIT 1")
    fun setById(setId: Long): WorkoutSetEntity?

    @Query("SELECT * FROM workout_sets WHERE id = :setId AND workoutId = :workoutId AND workoutExerciseId = :actionId LIMIT 1")
    fun setOwnedBy(workoutId: Long, actionId: Long, setId: Long): WorkoutSetEntity?

    @Query("UPDATE workouts SET name = :subject, subject = :subject, colorLabel = :colorLabel, scheduledDate = :scheduledDate WHERE id = :workoutId")
    fun updateWorkoutMetadataRow(workoutId: Long, subject: String, colorLabel: String, scheduledDate: String): Int

    @Query("UPDATE workouts SET finishedAt = :finishedAt, note = COALESCE(:note, note) WHERE id = :workoutId")
    fun finishWorkoutRow(workoutId: Long, finishedAt: Long, note: String?): Int

    @Query("UPDATE workout_sets SET reps = :reps, weightKg = :weightKg, restSeconds = :restSeconds, fatigue = :fatigue WHERE id = :setId")
    fun updateSetValuesRow(setId: Long, reps: Int, weightKg: Double, restSeconds: Int?, fatigue: String?): Int

    @Query("UPDATE workout_exercises SET actionIndex = :actionIndex WHERE id = :actionId")
    fun updateActionIndexRow(actionId: Long, actionIndex: Int): Int

    @Query("UPDATE workout_sets SET setIndex = :setIndex WHERE id = :setId")
    fun updateSetIndexRow(setId: Long, setIndex: Int): Int

    @Query("DELETE FROM workouts WHERE id = :workoutId")
    fun deleteWorkoutRow(workoutId: Long): Int

    @Query("DELETE FROM workout_exercises WHERE id = :actionId AND workoutId = :workoutId")
    fun deleteActionRow(workoutId: Long, actionId: Long): Int

    @Query("DELETE FROM workout_sets WHERE id = :setId AND workoutId = :workoutId AND workoutExerciseId = :actionId")
    fun deleteSetRow(workoutId: Long, actionId: Long, setId: Long): Int

    @Query("SELECT * FROM workout_exercises ORDER BY id") fun allActions(): List<WorkoutExerciseEntity>
    @Query("SELECT * FROM workout_sets ORDER BY id") fun allSets(): List<WorkoutSetEntity>
    @Query("DELETE FROM workouts") fun deleteAllWorkouts()
    @Insert fun insertWorkouts(rows: List<WorkoutEntity>)
    @Insert fun insertActions(rows: List<WorkoutExerciseEntity>)
    @Insert fun insertSets(rows: List<WorkoutSetEntity>)

    @Transaction
    fun backup(settings: SavedSettings): Backup =
        Backup(Backup.APP, Backup.FORMAT, settings, allWorkouts(), allActions(), allSets())

    /** 以 [backup] 取代全部訓練，id 與順序原樣保留；任何一步失敗（含 [saveSettings]）都會還原成原本的紀錄；設定不在資料庫裡，由呼叫端還原。 */
    @Transaction
    fun restore(backup: Backup, saveSettings: () -> Unit) {
        deleteAllWorkouts()
        insertWorkouts(backup.workouts)
        insertActions(backup.actions)
        insertSets(backup.sets)
        saveSettings()
    }

    // 以下 *Guarded 在同一交易內檢查歸屬與完課狀態後才寫入。

    @Transaction
    fun updateWorkoutMetadataGuarded(workoutId: Long, update: WorkoutMetadataUpdate): TrainingMutationResult<Unit> =
        applied(updateWorkoutMetadataRow(workoutId, update.subject, update.colorLabel, update.scheduledDate))

    @Transaction
    fun deleteWorkoutGuarded(workoutId: Long): TrainingMutationResult<Unit> = applied(deleteWorkoutRow(workoutId))

    @Transaction
    fun finishWorkoutGuarded(workoutId: Long, finishedAt: Long, note: String?): TrainingMutationResult<Unit> =
        ifOpen(workoutId) { applied(finishWorkoutRow(workoutId, finishedAt, note)) }

    @Transaction
    fun insertActionGuarded(workoutId: Long, exerciseId: String): TrainingMutationResult<Long> = ifOpen(workoutId) {
        val index = nextActionIndex(workoutId)
        Applied(insertWorkoutExercise(WorkoutExerciseEntity(0, workoutId, exerciseId, index)))
    }

    /** workoutId、exerciseId、setIndex 一律以 action 的資料為準，不採信呼叫端。 */
    @Transaction
    fun insertSetGuarded(workoutId: Long, actionId: Long, set: WorkoutSetEntity): TrainingMutationResult<Long> =
        ifOpen(workoutId) {
            val action = actionOwnedBy(workoutId, actionId) ?: return@ifOpen NotFound
            val owned = set.copy(
                0, action.workoutId, action.exerciseId, nextSetIndex(action.id), workoutExerciseId = action.id,
            )
            Applied(insertSet(owned))
        }

    @Transaction
    fun updateSetGuarded(
        workoutId: Long, actionId: Long, setId: Long,
        reps: Int, weightKg: Double, restSeconds: Int?, fatigue: String?,
    ): TrainingMutationResult<Unit> = ifOpen(workoutId) {
        if (setOwnedBy(workoutId, actionId, setId) == null) NotFound
        else applied(updateSetValuesRow(setId, reps, weightKg, restSeconds, fatigue))
    }

    @Transaction
    fun updateSetGuardedById(
        setId: Long, reps: Int, weightKg: Double, restSeconds: Int?, fatigue: String?,
    ): TrainingMutationResult<Unit> {
        val set = setById(setId)
        val actionId = set?.workoutExerciseId ?: return NotFound
        return updateSetGuarded(set.workoutId, actionId, setId, reps, weightKg, restSeconds, fatigue)
    }

    @Transaction
    fun deleteActionGuarded(workoutId: Long, actionId: Long): TrainingMutationResult<Unit> = ifOpen(workoutId) {
        if (deleteActionRow(workoutId, actionId) != 1) return@ifOpen NotFound
        exercisesForWorkout(workoutId).forEachIndexed { i, a ->
            if (a.actionIndex != i + 1) updateActionIndexRow(a.id, i + 1)
        }
        Applied(Unit)
    }

    @Transaction
    fun deleteSetGuarded(workoutId: Long, actionId: Long, setId: Long): TrainingMutationResult<Unit> =
        ifOpen(workoutId) {
            if (deleteSetRow(workoutId, actionId, setId) != 1) return@ifOpen NotFound
            setsForWorkoutExercise(actionId).forEachIndexed { i, s ->
                if (s.setIndex != i + 1) updateSetIndexRow(s.id, i + 1)
            }
            Applied(Unit)
        }

    @Transaction
    fun reorderActionsGuarded(workoutId: Long, orderedActionIds: List<Long>): TrainingMutationResult<Unit> =
        ifOpen(workoutId) {
            if (orderedActionIds.any { actionOwnedBy(workoutId, it) == null }) return@ifOpen NotFound
            orderedActionIds.forEachIndexed { index, id -> updateActionIndexRow(id, index) }
            Applied(Unit)
        }
}

private fun applied(rows: Int): TrainingMutationResult<Unit> = if (rows == 1) Applied(Unit) else NotFound

private inline fun <T> WorkoutDao.ifOpen(id: Long, block: () -> TrainingMutationResult<T>): TrainingMutationResult<T> {
    val workout = workoutById(id) ?: return NotFound
    return if (workout.finishedAt != null) FinishedWorkout else block()
}
