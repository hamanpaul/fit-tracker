package com.hamanpaul.healthintegrator.data

import com.hamanpaul.healthintegrator.data.db.ExerciseDao
import com.hamanpaul.healthintegrator.data.db.WorkoutDao
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import com.hamanpaul.healthintegrator.training.calc.NewSetDefaults
import com.hamanpaul.healthintegrator.training.calc.SetDraft
import com.hamanpaul.healthintegrator.training.calendar.CalendarMapping
import com.hamanpaul.healthintegrator.training.calendar.CalendarMonth
import com.hamanpaul.healthintegrator.training.calendar.CalendarWorkout
import com.hamanpaul.healthintegrator.training.history.ExerciseUsageAgg
import com.hamanpaul.healthintegrator.training.history.UsedExercise
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.Workout
import com.hamanpaul.healthintegrator.training.model.WorkoutExercise
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

sealed interface TrainingMutationResult<out T> {
    data class Applied<T>(val value: T) : TrainingMutationResult<T>
    data object NotFound : TrainingMutationResult<Nothing>
    data object FinishedWorkout : TrainingMutationResult<Nothing>
    data class Failed(val cause: Throwable) : TrainingMutationResult<Nothing>
}

data class WorkoutMetadataUpdate(val subject: String, val colorLabel: String, val scheduledDate: String)

/** 記住最近一次查詢結果。讀取與 clear 互斥，因此寫入後呼叫 clear 就不會再回舊值。 */
private class Memo<K : Any, V : Any>(private val keep: (V) -> Boolean = { true }, private val load: (K) -> V) {
    private var entry: Pair<K, V>? = null

    @Synchronized fun get(key: K): V =
        entry?.takeIf { it.first == key }?.second ?: load(key).also { if (keep(it)) entry = key to it }

    @Synchronized fun clear() { entry = null }
}

private class Catalog(val exercises: List<Exercise>) {
    val byId = exercises.associateBy { it.id }
    private val searchKeys by lazy { exercises.map { "${it.nameZh}\u0000${it.name}".lowercase() } }

    fun search(query: String): List<Exercise> =
        exercises.asSequence().filterIndexed { i, _ -> query in searchKeys[i] }.take(200).toList()
}

/** DAO ↔ domain 轉接。動作庫、月曆與「歷史」清單讀多寫少，留在記憶體，寫入時清除。 */
class TrainingRepository(private val exerciseDao: ExerciseDao, private val workoutDao: WorkoutDao) {
    // 空表代表 seed 還沒完成，不記住。
    private val catalog = Memo<Unit, Catalog>(keep = { it.exercises.isNotEmpty() }) {
        Catalog(exerciseDao.all())
    }
    private val calendar = Memo<ZoneId, Map<LocalDate, List<CalendarWorkout>>> { zone ->
        CalendarMonth.entriesByDate(CalendarMapping.toCalendarWorkouts(recentWorkouts(), zone))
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

    fun exerciseHistory(exerciseId: String): List<WorkoutSet> =
        workoutDao.historyFor(exerciseId).map { it.toDomain() }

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

    fun actionsForWorkout(workoutId: Long): List<WorkoutExercise> =
        workoutDao.actionsWithSets(workoutId).map { (action, sets) ->
            val ordered = sets.sortedBy { it.setIndex }.map { it.toDomain() }
            WorkoutExercise(action.id, action.workoutId, action.exerciseId, action.actionIndex, ordered)
        }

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
    }
}

private fun WorkoutSetEntity.toDomain() = WorkoutSet(
    exerciseId, setIndex, weightKg, reps, restSeconds,
    fatigue?.let { name -> Fatigue.entries.firstOrNull { it.name == name } }, completedAt, id,
)
