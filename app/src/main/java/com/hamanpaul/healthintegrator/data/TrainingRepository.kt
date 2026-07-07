package com.hamanpaul.healthintegrator.data

import com.hamanpaul.healthintegrator.data.db.ActionWithSets
import com.hamanpaul.healthintegrator.data.db.ExerciseDao
import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutDao
import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import com.hamanpaul.healthintegrator.training.calc.NewSetDefaults
import com.hamanpaul.healthintegrator.training.model.WorkoutExercise
import com.hamanpaul.healthintegrator.training.calc.PersonalRecord
import com.hamanpaul.healthintegrator.training.calc.SetDraft
import com.hamanpaul.healthintegrator.training.calc.Tonnage
import com.hamanpaul.healthintegrator.training.calc.personalRecordFromSets
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.Workout
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** DAO ↔ domain 轉接 + calc 聚合（純轉接，無新邏輯）。 */
class TrainingRepository(
    private val exerciseDao: ExerciseDao,
    private val workoutDao: WorkoutDao,
) {
    fun searchExercises(query: String): List<Exercise> =
        exerciseDao.searchZh(query).map { it.toDomain() }

    fun exercisesByFamily(family: String): List<Exercise> =
        exerciseDao.byFamily(family).map { it.toDomain() }

    fun exercisesByIds(ids: List<String>): List<Exercise> =
        exerciseDao.byIds(ids).map { it.toDomain() }

    fun exercisesByMuscle(muscle: String): List<Exercise> =
        exerciseDao.byMuscle(muscle).map { it.toDomain() }

    fun allExercises(): List<Exercise> = exerciseDao.all().map { it.toDomain() }

    fun addSet(workoutId: Long, set: WorkoutSet): Long =
        workoutDao.insertSet(
            WorkoutSetEntity(
                workoutId = workoutId, exerciseId = set.exerciseId, setIndex = set.setIndex,
                weightKg = set.weightKg, reps = set.reps, restSeconds = set.restSeconds,
                fatigue = set.fatigue?.name, completedAt = set.completedAt,
            ),
        )

    fun finishWorkout(workoutId: Long, startedAt: Long, finishedAt: Long, note: String? = null) {
        val existing = workoutDao.workoutById(workoutId)
        if (existing != null) {
            workoutDao.updateWorkout(existing.copy(finishedAt = finishedAt, note = note ?: existing.note))
        } else {
            workoutDao.updateWorkout(
                WorkoutEntity(id = workoutId, startedAt = startedAt, finishedAt = finishedAt, note = note),
            )
        }
    }

    fun setsFor(workoutId: Long): List<WorkoutSet> = workoutDao.setsFor(workoutId).map { it.toDomain() }

    fun sessionTonnage(workoutId: Long): Double = Tonnage.session(setsFor(workoutId))

    fun exerciseHistory(exerciseId: String): List<WorkoutSet> =
        workoutDao.historyFor(exerciseId).map { it.toDomain() }

    fun exercisePr(exerciseId: String): PersonalRecord =
        personalRecordFromSets(exerciseHistory(exerciseId))

    /** 已完課 workout 的全部 sets（picker「歷史」維度），completedAt 新到舊。 */
    fun finishedSets(): List<WorkoutSet> = workoutDao.setsFromFinishedWorkouts().map { it.toDomain() }

    /** 最近 workouts 的 (startedAt, tonnage)，新到舊（供趨勢顯示）。 */
    fun recentSessionTonnages(): List<Pair<Long, Double>> =
        workoutDao.allWorkouts().map { it.startedAt to sessionTonnage(it.id) }

    fun recentWorkouts(): List<Workout> = workoutDao.allWorkouts().map { it.toWorkoutDomain() }

    fun workoutById(id: Long): Workout? = workoutDao.workoutById(id)?.toWorkoutDomain()

    fun createWorkout(startedAt: Long, scheduledDate: String, subject: String?, colorLabel: String? = null): Long =
        workoutDao.insertWorkout(
            WorkoutEntity(
                startedAt = startedAt, finishedAt = null, note = null, name = subject,
                subject = subject, colorLabel = colorLabel, scheduledDate = scheduledDate,
            ),
        )

    fun addAction(workoutId: Long, exerciseId: String): Long =
        workoutDao.insertActionNext(workoutId, exerciseId)

    fun addSetToAction(workoutExerciseId: Long, workoutId: Long, exerciseId: String, set: WorkoutSet): Long =
        workoutDao.insertSetNext(
            WorkoutSetEntity(
                workoutId = workoutId, exerciseId = exerciseId, setIndex = 0,
                weightKg = set.weightKg, reps = set.reps, restSeconds = set.restSeconds,
                fatigue = set.fatigue?.name, completedAt = set.completedAt,
                workoutExerciseId = workoutExerciseId,
            ),
        )

    fun updateSet(setId: Long, reps: Int, weightKg: Double, restSeconds: Int?, fatigue: Fatigue?) =
        workoutDao.updateSetValues(setId, reps, weightKg, restSeconds, fatigue?.name)

    fun actionsForWorkout(workoutId: Long): List<WorkoutExercise> =
        workoutDao.actionsWithSets(workoutId).map {
            WorkoutExercise(
                id = it.action.id, workoutId = it.action.workoutId,
                exerciseId = it.action.exerciseId, actionIndex = it.action.actionIndex,
                sets = it.sets.sortedBy { s -> s.setIndex }.map { s -> s.toDomain() },
            )
        }

    /** 空卡首組的 carry fallback：本卡 sets → 同 workout 其他同動作卡 sets → 跨 workout 歷史 → 固定預設。 */
    suspend fun draftForNextSet(actionId: Long, workoutId: Long, exerciseId: String): SetDraft =
        withContext(Dispatchers.IO) {
            val actions = actionsForWorkout(workoutId)
            val existing = actions.firstOrNull { it.id == actionId }?.sets ?: emptyList()
            val fallback = if (existing.isNotEmpty()) {
                emptyList()
            } else {
                actions
                    .filter { it.id != actionId && it.exerciseId == exerciseId }
                    .flatMap { it.sets }
                    .ifEmpty { workoutDao.historyForExcludingWorkout(exerciseId, workoutId).map { it.toDomain() } }
            }
            NewSetDefaults.forNextSet(existing, fallback)
        }
}

private fun ExerciseEntity.toDomain() = Exercise(
    id = id, name = name, nameZh = nameZh, family = family, category = category,
    primaryMuscles = primaryMuscles, secondaryMuscles = secondaryMuscles,
    equipment = equipment, mechanic = mechanic, level = level, force = force, instructions = instructions,
)

private fun WorkoutSetEntity.toDomain() = WorkoutSet(
    id = id, exerciseId = exerciseId, setIndex = setIndex, weightKg = weightKg, reps = reps,
    restSeconds = restSeconds,
    fatigue = fatigue?.let { runCatching { Fatigue.valueOf(it) }.getOrNull() },
    completedAt = completedAt,
)

private fun WorkoutEntity.toWorkoutDomain() = Workout(
    id = id, name = name, startedAt = startedAt, finishedAt = finishedAt, note = note,
    subject = subject, colorLabel = colorLabel, scheduledDate = scheduledDate,
)
