package com.hamanpaul.healthintegrator.data

import com.hamanpaul.healthintegrator.data.db.ExerciseDao
import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutDao
import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import com.hamanpaul.healthintegrator.training.calc.PersonalRecord
import com.hamanpaul.healthintegrator.training.calc.Tonnage
import com.hamanpaul.healthintegrator.training.calc.personalRecordFromSets
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WorkoutSet

/** DAO ↔ domain 轉接 + calc 聚合（純轉接，無新邏輯）。 */
class TrainingRepository(
    private val exerciseDao: ExerciseDao,
    private val workoutDao: WorkoutDao,
) {
    fun searchExercises(query: String): List<Exercise> =
        exerciseDao.search(query).map { it.toDomain() }

    fun exercisesByMuscle(muscle: String): List<Exercise> =
        exerciseDao.byMuscle(muscle).map { it.toDomain() }

    fun startWorkout(startedAt: Long): Long =
        workoutDao.insertWorkout(WorkoutEntity(startedAt = startedAt, finishedAt = null, note = null))

    fun addSet(workoutId: Long, set: WorkoutSet): Long =
        workoutDao.insertSet(
            WorkoutSetEntity(
                workoutId = workoutId, exerciseId = set.exerciseId, setIndex = set.setIndex,
                weightKg = set.weightKg, reps = set.reps, restSeconds = set.restSeconds,
                completedAt = set.completedAt,
            ),
        )

    fun finishWorkout(workoutId: Long, startedAt: Long, finishedAt: Long, note: String? = null) =
        workoutDao.updateWorkout(WorkoutEntity(workoutId, startedAt, finishedAt, note))

    fun setsFor(workoutId: Long): List<WorkoutSet> = workoutDao.setsFor(workoutId).map { it.toDomain() }

    fun sessionTonnage(workoutId: Long): Double = Tonnage.session(setsFor(workoutId))

    fun exerciseHistory(exerciseId: String): List<WorkoutSet> =
        workoutDao.historyFor(exerciseId).map { it.toDomain() }

    fun exercisePr(exerciseId: String): PersonalRecord =
        personalRecordFromSets(exerciseHistory(exerciseId))

    /** 最近 workouts 的 (startedAt, tonnage)，新到舊（供趨勢顯示）。 */
    fun recentSessionTonnages(): List<Pair<Long, Double>> =
        workoutDao.allWorkouts().map { it.startedAt to sessionTonnage(it.id) }
}

private fun ExerciseEntity.toDomain() = Exercise(
    id, name, category, primaryMuscles, secondaryMuscles, equipment, mechanic, level, force, instructions,
)

private fun WorkoutSetEntity.toDomain() = WorkoutSet(
    exerciseId = exerciseId, setIndex = setIndex, weightKg = weightKg, reps = reps,
    restSeconds = restSeconds, completedAt = completedAt,
)
