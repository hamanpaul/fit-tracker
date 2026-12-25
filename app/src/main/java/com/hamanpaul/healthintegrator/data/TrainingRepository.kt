package com.hamanpaul.healthintegrator.data

import android.content.Context
import com.hamanpaul.healthintegrator.data.db.ExerciseDao
import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutDao
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import com.hamanpaul.healthintegrator.settings.SavedSettings
import com.hamanpaul.healthintegrator.training.calc.NewSetDefaults
import com.hamanpaul.healthintegrator.training.calc.SetDraft
import com.hamanpaul.healthintegrator.training.calendar.CalendarMapping
import com.hamanpaul.healthintegrator.training.calendar.CalendarMonth
import com.hamanpaul.healthintegrator.training.calendar.CalendarWorkout
import com.hamanpaul.healthintegrator.training.data.ExerciseJson
import com.hamanpaul.healthintegrator.training.history.DayHistory
import com.hamanpaul.healthintegrator.training.history.ExerciseHistoryAgg
import com.hamanpaul.healthintegrator.training.history.ExerciseUsageAgg
import com.hamanpaul.healthintegrator.training.history.UsedExercise
import com.hamanpaul.healthintegrator.training.model.*
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface TrainingMutationResult<out T> {
    data class Applied<T>(val value: T) : TrainingMutationResult<T>
    data object NotFound : TrainingMutationResult<Nothing>
    data object FinishedWorkout : TrainingMutationResult<Nothing>
    data class Failed(val cause: Throwable) : TrainingMutationResult<Nothing>
}

data class WorkoutMetadataUpdate(val subject: String, val colorLabel: String, val scheduledDate: String)

/** 把 assets/exercises.json 寫進動作表。訓練紀錄以 exerciseId 字串參照，re-seed 不影響既有紀錄。 */
class ExerciseSeeder(private val context: Context, private val dao: ExerciseDao) {
    fun seedIfEmpty() {
        if (dao.count() == 0) dao.insertAll(loadEntities())
    }

    fun upsertAll() = dao.upsertAll(loadEntities())

    private fun loadEntities(): List<ExerciseEntity> =
        ExerciseJson.parse(context.assets.open("exercises.json").bufferedReader().use { it.readText() })
}

/** 記住最近一次查詢結果。讀取與 clear 互斥，因此寫入後呼叫 clear 就不會再回舊值。 */
private class Memo<K : Any, V : Any>(private val keep: (V) -> Boolean = { true }, private val load: (K) -> V) {
    private var entry: Pair<K, V>? = null

    @Synchronized fun get(key: K): V =
        entry?.takeIf { it.first == key }?.second ?: load(key).also { if (keep(it)) entry = key to it }

    @Synchronized fun clear() { entry = null }
}

private class Catalog(val exercises: List<Exercise>) {
    val byId = exercises.associateBy { it.id }

    // 全部名稱接成一個字串，一次掃描就能搜完；starts[i] 是第 i 個動作的起點。
    private val names = exercises.map { "${it.nameZh}\u0000${it.name}\u0000".lowercase() }
    private val text = names.joinToString("")
    private val starts = names.runningFold(0) { at, name -> at + name.length }.toIntArray()

    fun search(query: String): List<Exercise> = buildList {
        var at = text.indexOf(query)
        while (at in 0 until text.length && size < 200) {
            val index = starts.binarySearch(at).let { if (it < 0) -it - 2 else it }
            add(exercises[index])
            at = text.indexOf(query, starts[index + 1])
        }
    }
}

/** DAO ↔ domain 轉接。讀取結果留在記憶體，寫入時清除；新的寫入一律經過 mutation／workoutMutation。 */
class TrainingRepository(private val exerciseDao: ExerciseDao, private val workoutDao: WorkoutDao) {
    // 空表代表 seed 還沒完成，不記住。
    private val catalog = Memo<Unit, Catalog>(keep = { it.exercises.isNotEmpty() }) {
        Catalog(exerciseDao.all())
    }
    private val calendar = Memo<ZoneId, Map<LocalDate, List<CalendarWorkout>>> { zone ->
        CalendarMonth.entriesByDate(CalendarMapping.toCalendarWorkouts(recentWorkouts(), zone))
    }
    private val actions = Memo<Long, List<WorkoutExercise>> { workoutId ->
        workoutDao.actionsWithSets(workoutId).map { (action, sets) ->
            val ordered = sets.sortedBy { it.setIndex }.map { it.toDomain() }
            WorkoutExercise(action.id, action.workoutId, action.exerciseId, action.actionIndex, ordered)
        }
    }
    private val history = Memo<Triple<String, WeightUnit, ZoneId>, List<DayHistory>> { (exerciseId, unit, zone) ->
        ExerciseHistoryAgg.byDate(workoutDao.historyFor(exerciseId).map { it.toDomain() }, unit, zone)
    }
    private val usage = Memo<Pair<WeightUnit, ZoneId>, List<UsedExercise>> { (unit, zone) ->
        ExerciseUsageAgg.recentFirst(workoutDao.setsFromFinishedWorkouts().map { it.toDomain() }, unit, zone)
    }

    /** 動作庫 re-seed 後呼叫。 */
    fun onLibraryChanged() = catalog.clear()

    fun allExercises(): List<Exercise> = catalog.get(Unit).exercises

    fun searchExercises(query: String): List<Exercise> = catalog.get(Unit).search(query.trim().lowercase())

    fun exercisesById(): Map<String, Exercise> = catalog.get(Unit).byId

    /** 做過的動作（只算已完課），最近使用的在前。 */
    fun usedExercises(unit: WeightUnit): List<Pair<UsedExercise, Exercise>> =
        usage.get(unit to ZoneId.systemDefault())
            .mapNotNull { used -> exercisesById()[used.exerciseId]?.let { used to it } }

    fun exerciseHistory(exerciseId: String, unit: WeightUnit): List<DayHistory> =
        history.get(Triple(exerciseId, unit, ZoneId.systemDefault()))

    fun recentWorkouts(): List<Workout> = workoutDao.allWorkouts()

    fun workoutsByDate(): Map<LocalDate, List<CalendarWorkout>> = calendar.get(ZoneId.systemDefault())

    fun workoutById(id: Long): Workout? = workoutDao.workoutById(id)

    fun createWorkout(startedAt: Long, scheduledDate: String, subject: String?, colorLabel: String? = null): Long =
        workoutDao.insertWorkout(Workout(0, startedAt, null, null, subject, subject, colorLabel, scheduledDate))
            .also { workoutsChanged() }

    fun updateWorkoutMetadata(workoutId: Long, update: WorkoutMetadataUpdate) =
        workoutMutation { workoutDao.updateWorkoutMetadataGuarded(workoutId, update) }

    fun deleteWorkout(workoutId: Long) = workoutMutation { workoutDao.deleteWorkoutGuarded(workoutId) }

    fun finishWorkout(workoutId: Long, finishedAt: Long, note: String? = null) =
        workoutMutation { workoutDao.finishWorkoutGuarded(workoutId, finishedAt, note) }

    @Deprecated("Use finishWorkout(workoutId, finishedAt, note)")
    @Suppress("UNUSED_PARAMETER")
    fun finishWorkout(workoutId: Long, startedAt: Long, finishedAt: Long, note: String? = null) =
        finishWorkout(workoutId, finishedAt, note)

    fun actionsForWorkout(workoutId: Long): List<WorkoutExercise> = actions.get(workoutId)

    fun addAction(workoutId: Long, exerciseId: String) =
        mutation { workoutDao.insertActionGuarded(workoutId, exerciseId) }

    fun reorderActions(workoutId: Long, orderedActionIds: List<Long>) =
        mutation { workoutDao.reorderActionsGuarded(workoutId, orderedActionIds) }

    fun deleteAction(workoutId: Long, actionId: Long) =
        mutation { workoutDao.deleteActionGuarded(workoutId, actionId) }

    fun addSetToAction(workoutId: Long, actionId: Long, set: WorkoutSet) = mutation {
        val row = set.run {
            WorkoutSetEntity(0, workoutId, exerciseId, 0, weightKg, reps, restSeconds, fatigue?.name, completedAt, actionId)
        }
        workoutDao.insertSetGuarded(workoutId, actionId, row)
    }

    @Deprecated("Use addSetToAction(workoutId, actionId, set)")
    @Suppress("UNUSED_PARAMETER")
    fun addSetToAction(actionId: Long, workoutId: Long, exerciseId: String, set: WorkoutSet) =
        addSetToAction(workoutId, actionId, set)

    fun updateSet(
        workoutId: Long, actionId: Long, setId: Long, reps: Int, weightKg: Double, restSeconds: Int?, fatigue: Fatigue?,
    ) = mutation {
        workoutDao.updateSetGuarded(workoutId, actionId, setId, reps, weightKg, restSeconds, fatigue?.name)
    }

    @Deprecated("Use updateSet(workoutId, actionId, setId, ...)")
    fun updateSet(setId: Long, reps: Int, weightKg: Double, restSeconds: Int?, fatigue: Fatigue?) =
        mutation { workoutDao.updateSetGuardedById(setId, reps, weightKg, restSeconds, fatigue?.name) }

    fun deleteSet(workoutId: Long, actionId: Long, setId: Long) =
        mutation { workoutDao.deleteSetGuarded(workoutId, actionId, setId) }

    /** 新組的預設值：本卡 → 同 workout 其他同動作卡 → 其他 workout 的最後一組 → 固定預設。 */
    suspend fun draftForNextSet(actionId: Long, workoutId: Long, exerciseId: String): SetDraft =
        withContext(Dispatchers.IO) {
            val actions = actionsForWorkout(workoutId)
            val own = actions.filter { it.id == actionId }.flatMap { it.sets }
            NewSetDefaults.forNextSet(
                own.ifEmpty { actions.filter { it.exerciseId == exerciseId }.flatMap { it.sets } }
                    .ifEmpty { workoutDao.historyForExcludingWorkout(exerciseId, workoutId).map { it.toDomain() } },
            )
        }

    /** 以 [draftForNextSet] 的預設值加一組。 */
    suspend fun addNextSet(workoutId: Long, actionId: Long, exerciseId: String): TrainingMutationResult<Long> = mutation {
        val set = draftForNextSet(actionId, workoutId, exerciseId).run {
            WorkoutSet(exerciseId, 0, weightKg, reps, restSeconds, fatigue, System.currentTimeMillis())
        }
        addSetToAction(workoutId, actionId, set)
    }

    fun backup(settings: SavedSettings): Backup = workoutDao.backup(settings)

    /** 以 [backup] 取代全部訓練；[saveSettings] 在交易提交前執行，它失敗時訓練也會還原。 */
    fun restore(backup: Backup, saveSettings: () -> Unit): TrainingMutationResult<Unit> =
        workoutMutation { TrainingMutationResult.Applied(workoutDao.restore(backup, saveSettings)) }

    /** 另一個 repository 取代了全部紀錄（匯入途中畫面重建）時呼叫。 */
    fun onRecordsReplaced() {
        actions.clear()
        history.clear()
        workoutsChanged()
    }

    private fun workoutsChanged() {
        calendar.clear()
        usage.clear()
    }

    private inline fun <T> workoutMutation(block: () -> TrainingMutationResult<T>): TrainingMutationResult<T> =
        mutation(block).also { workoutsChanged() }

    private inline fun <T> mutation(block: () -> TrainingMutationResult<T>): TrainingMutationResult<T> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        TrainingMutationResult.Failed(e)
    } finally {
        actions.clear()
        history.clear()
    }
}

private fun WorkoutSetEntity.toDomain() = WorkoutSet(
    exerciseId, setIndex, weightKg, reps, restSeconds,
    fatigue?.let { name -> Fatigue.entries.firstOrNull { it.name == name } }, completedAt, id,
)
