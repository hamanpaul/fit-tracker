package com.hamanpaul.healthintegrator.data

import com.hamanpaul.healthintegrator.data.db.ActionWithSets
import com.hamanpaul.healthintegrator.data.db.ExerciseDao
import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutDao
import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingRepositoryTest {

    private class FakeWorkoutDao : WorkoutDao {
        val workouts = mutableMapOf<Long, WorkoutEntity>()
        val actions = mutableMapOf<Long, WorkoutExerciseEntity>()
        val sets = mutableMapOf<Long, WorkoutSetEntity>()
        private var nextWorkoutId = 1L
        private var nextActionId = 1L
        private var nextSetId = 1L

        override fun insertWorkout(w: WorkoutEntity): Long {
            val id = nextWorkoutId++
            val entity = w.copy(id = id)
            workouts[id] = entity
            return id
        }

        override fun insertSet(s: WorkoutSetEntity): Long {
            val id = nextSetId++
            val entity = s.copy(id = id)
            sets[id] = entity
            return id
        }

        override fun setsFor(id: Long): List<WorkoutSetEntity> {
            return sets.values.filter { it.workoutId == id }.sortedBy { it.setIndex }
        }

        override fun historyFor(exId: String): List<WorkoutSetEntity> {
            return sets.values.filter { it.exerciseId == exId }.sortedBy { it.completedAt }
        }

        override fun setsFromFinishedWorkouts(): List<WorkoutSetEntity> {
            val finishedIds = workouts.values.filter { it.finishedAt != null }.map { it.id }.toSet()
            return sets.values.filter { it.workoutId in finishedIds }.sortedByDescending { it.completedAt }
        }

        override fun historyForExcludingWorkout(exId: String, excludeWorkoutId: Long): List<WorkoutSetEntity> {
            return sets.values.filter { it.exerciseId == exId && it.workoutId != excludeWorkoutId }.sortedBy { it.completedAt }
        }

        override fun allWorkouts(): List<WorkoutEntity> {
            return workouts.values.sortedByDescending { it.startedAt }
        }

        override fun workoutById(id: Long): WorkoutEntity? = workouts[id]

        override fun allActions(): List<WorkoutExerciseEntity> = actions.values.toList()
        override fun allSets(): List<WorkoutSetEntity> = sets.values.toList()
        override fun deleteAllWorkouts() { workouts.clear(); actions.clear(); sets.clear() }
        override fun insertWorkouts(rows: List<WorkoutEntity>) = rows.forEach { workouts[it.id] = it }
        override fun insertActions(rows: List<WorkoutExerciseEntity>) = rows.forEach { actions[it.id] = it }
        override fun insertSets(rows: List<WorkoutSetEntity>) = rows.forEach { sets[it.id] = it }

        override fun insertWorkoutExercise(we: WorkoutExerciseEntity): Long {
            val id = nextActionId++
            val entity = we.copy(id = id)
            actions[id] = entity
            return id
        }

        override fun exercisesForWorkout(id: Long): List<WorkoutExerciseEntity> {
            return actions.values.filter { it.workoutId == id }.sortedWith(compareBy({ it.actionIndex }, { it.id }))
        }

        override fun setsForWorkoutExercise(weId: Long): List<WorkoutSetEntity> {
            return sets.values.filter { it.workoutExerciseId == weId }.sortedWith(compareBy({ it.setIndex }, { it.id }))
        }

        override fun updateSetValuesRow(
            setId: Long,
            reps: Int,
            weightKg: Double,
            restSeconds: Int?,
            fatigue: String?
        ): Int {
            val s = sets[setId] ?: return 0
            sets[setId] = s.copy(reps = reps, weightKg = weightKg, restSeconds = restSeconds, fatigue = fatigue)
            return 1
        }

        override fun nextActionIndex(workoutId: Long): Int {
            val max = actions.values.filter { it.workoutId == workoutId }.maxOfOrNull { it.actionIndex } ?: 0
            return max + 1
        }

        override fun nextSetIndex(weId: Long): Int {
            val max = sets.values.filter { it.workoutExerciseId == weId }.maxOfOrNull { it.setIndex } ?: 0
            return max + 1
        }

        override fun actionsWithSets(id: Long): List<ActionWithSets> {
            return exercisesForWorkout(id).map { action ->
                ActionWithSets(
                    action = action,
                    sets = setsForWorkoutExercise(action.id)
                )
            }
        }

        override fun actionOwnedBy(workoutId: Long, actionId: Long): WorkoutExerciseEntity? {
            val action = actions[actionId] ?: return null
            return if (action.workoutId == workoutId) action else null
        }

        override fun setById(setId: Long): WorkoutSetEntity? = sets[setId]

        override fun setOwnedBy(workoutId: Long, actionId: Long, setId: Long): WorkoutSetEntity? {
            val set = sets[setId] ?: return null
            return if (set.workoutId == workoutId && set.workoutExerciseId == actionId) set else null
        }

        override fun updateWorkoutMetadataRow(
            workoutId: Long,
            subject: String,
            colorLabel: String,
            scheduledDate: String
        ): Int {
            val w = workouts[workoutId] ?: return 0
            workouts[workoutId] = w.copy(name = subject, subject = subject, colorLabel = colorLabel, scheduledDate = scheduledDate)
            return 1
        }

        override fun finishWorkoutRow(workoutId: Long, finishedAt: Long, note: String?): Int {
            val w = workouts[workoutId] ?: return 0
            workouts[workoutId] = w.copy(finishedAt = finishedAt, note = note ?: w.note)
            return 1
        }

        override fun deleteWorkoutRow(workoutId: Long): Int {
            return if (workouts.remove(workoutId) != null) 1 else 0
        }

        override fun deleteActionRow(workoutId: Long, actionId: Long): Int {
            val action = actions[actionId] ?: return 0
            if (action.workoutId != workoutId) return 0
            actions.remove(actionId)
            return 1
        }

        override fun deleteSetRow(workoutId: Long, actionId: Long, setId: Long): Int {
            val set = sets[setId] ?: return 0
            if (set.workoutId != workoutId || set.workoutExerciseId != actionId) return 0
            sets.remove(setId)
            return 1
        }

        override fun updateActionIndexRow(actionId: Long, actionIndex: Int): Int {
            val action = actions[actionId] ?: return 0
            actions[actionId] = action.copy(actionIndex = actionIndex)
            return 1
        }

        override fun updateSetIndexRow(setId: Long, setIndex: Int): Int {
            val set = sets[setId] ?: return 0
            sets[setId] = set.copy(setIndex = setIndex)
            return 1
        }
    }

    private class FakeExerciseDao : ExerciseDao {
        val exercises = mutableMapOf<String, ExerciseEntity>()
        override fun insertAll(items: List<ExerciseEntity>) { items.forEach { exercises[it.id] = it } }
        override fun upsertAll(items: List<ExerciseEntity>) { items.forEach { exercises[it.id] = it } }
        override fun count(): Int = exercises.size
        override fun search(q: String): List<ExerciseEntity> = exercises.values.filter { it.name.contains(q) }
        override fun searchZh(q: String): List<ExerciseEntity> = exercises.values.filter { it.nameZh.contains(q) }
        override fun byFamily(family: String): List<ExerciseEntity> = exercises.values.filter { it.family == family }
        override fun byMuscle(muscle: String): List<ExerciseEntity> = exercises.values.filter { it.primaryMuscles.contains(muscle) }
        override fun byIds(ids: List<String>): List<ExerciseEntity> = exercises.values.filter { it.id in ids }
        override fun all(): List<ExerciseEntity> = exercises.values.toList()
    }

    private fun <T> TrainingMutationResult<T>.requireApplied(): T =
        when (this) {
            is TrainingMutationResult.Applied -> value
            else -> error("Expected Applied result but was $this")
        }

    @Test
    fun reorderActions_updates_actionIndex_order() {
        val workoutDao = FakeWorkoutDao()
        val exerciseDao = FakeExerciseDao()
        val repo = TrainingRepository(exerciseDao, workoutDao)

        val workoutId = repo.createWorkout(startedAt = 1000L, scheduledDate = "2026-07-27", subject = "Leg Day")
        val action1Id = repo.addAction(workoutId, "squat").requireApplied()
        val action2Id = repo.addAction(workoutId, "bench_press").requireApplied()
        val action3Id = repo.addAction(workoutId, "deadlift").requireApplied()

        val actionsBefore = repo.actionsForWorkout(workoutId)
        assertEquals(listOf(action1Id, action2Id, action3Id), actionsBefore.map { it.id })

        // Reorder to [deadlift, squat, bench_press] -> [action3Id, action1Id, action2Id]
        val newOrder = listOf(action3Id, action1Id, action2Id)
        val result = repo.reorderActions(workoutId, newOrder)

        assertTrue(result is TrainingMutationResult.Applied)

        val actionsAfter = repo.actionsForWorkout(workoutId)
        assertEquals(listOf(action3Id, action1Id, action2Id), actionsAfter.map { it.id })
        assertEquals(0, actionsAfter[0].actionIndex)
        assertEquals(1, actionsAfter[1].actionIndex)
        assertEquals(2, actionsAfter[2].actionIndex)
    }
}
