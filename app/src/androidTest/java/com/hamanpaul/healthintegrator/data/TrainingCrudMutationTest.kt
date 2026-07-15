package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutDao
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.CancellationException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.reflect.Proxy

@RunWith(AndroidJUnit4::class)
class TrainingCrudMutationTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TrainingRepository
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    }

    @After
    fun close() = db.close()

    @Test
    fun metadata_update_synchronizes_name_and_subject_and_preserves_everything_else() {
        val workoutId = db.workoutDao().insertWorkout(
            WorkoutEntity(
                name = "舊 Detail 名稱",
                subject = "舊 Calendar 名稱",
                startedAt = 1_000,
                finishedAt = null,
                note = "保留備註",
                colorLabel = "RED",
                scheduledDate = "2026-07-14",
            ),
        )
        val actionId = repo.addAction(workoutId, "squat").applied()
        repo.addSetToAction(workoutId, actionId, set("caller-wrong", completedAt = 1_100)).applied()
        val childrenBefore = childSnapshot(workoutId)

        assertApplied(
            repo.updateWorkoutMetadata(
                workoutId,
                WorkoutMetadataUpdate("新名稱", "BLUE", "2026-07-15"),
            ),
        )
        var stored = db.workoutDao().workoutById(workoutId)!!
        assertEquals("新名稱", stored.name)
        assertEquals("新名稱", stored.subject)
        assertEquals("BLUE", stored.colorLabel)
        assertEquals("2026-07-15", stored.scheduledDate)
        assertEquals(1_000, stored.startedAt)
        assertNull(stored.finishedAt)
        assertEquals("保留備註", stored.note)
        assertEquals(childrenBefore, childSnapshot(workoutId))

        assertApplied(repo.finishWorkout(workoutId, finishedAt = 2_000))
        assertApplied(
            repo.updateWorkoutMetadata(
                workoutId,
                WorkoutMetadataUpdate("完課後改名", "GREEN", "2026-07-16"),
            ),
        )
        stored = db.workoutDao().workoutById(workoutId)!!
        assertEquals("完課後改名", stored.name)
        assertEquals("完課後改名", stored.subject)
        assertEquals(2_000L, stored.finishedAt)
        assertEquals("保留備註", stored.note)
        assertEquals(childrenBefore, childSnapshot(workoutId))
    }

    @Test
    fun workout_delete_cascades_only_target_hierarchy() {
        val target = createWorkout("target")
        val targetAction = repo.addAction(target, "squat").applied()
        repo.addSetToAction(target, targetAction, set("squat", completedAt = 10)).applied()
        val unrelated = createWorkout("unrelated")
        val unrelatedAction = repo.addAction(unrelated, "squat").applied()
        repo.addSetToAction(unrelated, unrelatedAction, set("squat", completedAt = 20)).applied()
        val unrelatedBefore = hierarchySnapshot(unrelated)

        assertApplied(repo.deleteWorkout(target))

        assertNull(db.workoutDao().workoutById(target))
        assertTrue(db.workoutDao().exercisesForWorkout(target).isEmpty())
        assertTrue(db.workoutDao().setsForWorkoutExercise(targetAction).isEmpty())
        assertEquals(unrelatedBefore, hierarchySnapshot(unrelated))
    }

    @Test
    fun action_delete_cascades_sets_and_compacts_only_target_workout() {
        val target = createWorkout("target")
        val a1 = addActionWithSet(target, "squat", 10)
        val a2 = addActionWithSet(target, "squat", 20)
        val a3 = addActionWithSet(target, "squat", 30)
        val unrelated = createWorkout("unrelated")
        addActionWithSet(unrelated, "bench", 40)
        val unrelatedBefore = hierarchySnapshot(unrelated)

        assertApplied(repo.deleteAction(target, a2))

        val remaining = db.workoutDao().exercisesForWorkout(target)
        assertEquals(listOf(a1, a3), remaining.map { it.id })
        assertEquals(listOf(1, 2), remaining.map { it.actionIndex })
        assertTrue(db.workoutDao().setsForWorkoutExercise(a2).isEmpty())
        assertEquals(unrelatedBefore, hierarchySnapshot(unrelated))

        repo.addAction(target, "squat").applied()
        assertEquals(listOf(1, 2, 3), db.workoutDao().exercisesForWorkout(target).map { it.actionIndex })
    }

    @Test
    fun set_delete_compacts_only_owner_action() {
        val workoutId = createWorkout("target")
        val actionId = repo.addAction(workoutId, "squat").applied()
        val s1 = repo.addSetToAction(workoutId, actionId, set("squat", completedAt = 10)).applied()
        val s2 = repo.addSetToAction(workoutId, actionId, set("squat", completedAt = 20)).applied()
        val s3 = repo.addSetToAction(workoutId, actionId, set("squat", completedAt = 30)).applied()
        val otherAction = repo.addAction(workoutId, "bench").applied()
        repo.addSetToAction(workoutId, otherAction, set("bench", completedAt = 40)).applied()
        val otherBefore = db.workoutDao().setsForWorkoutExercise(otherAction)

        assertApplied(repo.deleteSet(workoutId, actionId, s2))

        val remaining = db.workoutDao().setsForWorkoutExercise(actionId)
        assertEquals(listOf(s1, s3), remaining.map { it.id })
        assertEquals(listOf(1, 2), remaining.map { it.setIndex })
        assertEquals(otherBefore, db.workoutDao().setsForWorkoutExercise(otherAction))

        repo.addSetToAction(workoutId, actionId, set("squat", completedAt = 50)).applied()
        assertEquals(
            listOf(1, 2, 3),
            db.workoutDao().setsForWorkoutExercise(actionId).map { it.setIndex },
        )
    }

    @Test
    fun owner_explicit_delete_does_not_touch_legacy_set_without_action_owner() {
        val workoutId = createWorkout("target")
        val actionId = repo.addAction(workoutId, "squat").applied()
        repo.addSetToAction(workoutId, actionId, set("squat", completedAt = 10)).applied()
        val orphanId = db.workoutDao().insertSet(
            WorkoutSetEntity(
                workoutId = workoutId,
                exerciseId = "squat",
                setIndex = 99,
                weightKg = 99.0,
                reps = 99,
                restSeconds = 99,
                completedAt = 99,
                workoutExerciseId = null,
            ),
        )
        val ownedBefore = db.workoutDao().setsForWorkoutExercise(actionId)

        assertEquals(
            TrainingMutationResult.NotFound,
            repo.deleteSet(workoutId, actionId, orphanId),
        )

        assertEquals(ownedBefore, db.workoutDao().setsForWorkoutExercise(actionId))
        assertEquals(orphanId, db.workoutDao().setsFor(workoutId).single { it.id == orphanId }.id)
    }

    @Test
    fun ownership_mismatch_is_not_found_and_never_compacts() {
        val w1 = createWorkout("w1")
        val a1 = repo.addAction(w1, "squat").applied()
        val s1 = repo.addSetToAction(w1, a1, set("squat", completedAt = 10)).applied()
        val w2 = createWorkout("w2")
        val a2 = repo.addAction(w2, "squat").applied()
        val s2 = repo.addSetToAction(w2, a2, set("squat", completedAt = 20)).applied()
        val before1 = hierarchySnapshot(w1)
        val before2 = hierarchySnapshot(w2)

        assertEquals(TrainingMutationResult.NotFound, repo.deleteAction(w1, a2))
        assertEquals(TrainingMutationResult.NotFound, repo.deleteSet(w1, a1, s2))
        assertEquals(TrainingMutationResult.NotFound, repo.deleteSet(w2, a2, s1))

        assertEquals(before1, hierarchySnapshot(w1))
        assertEquals(before2, hierarchySnapshot(w2))
    }

    @Test
    fun add_set_rejects_cross_workout_and_derives_ids_from_verified_action() {
        val w1 = createWorkout("w1")
        val a1 = repo.addAction(w1, "squat").applied()
        val w2 = createWorkout("w2")
        addActionWithSet(w2, "bench", 20)
        val before1 = hierarchySnapshot(w1)
        val before2 = hierarchySnapshot(w2)

        assertEquals(
            TrainingMutationResult.NotFound,
            repo.addSetToAction(w2, a1, set("malformed-exercise", completedAt = 30)),
        )
        assertEquals(before1, hierarchySnapshot(w1))
        assertEquals(before2, hierarchySnapshot(w2))

        val setId = repo.addSetToAction(
            w1,
            a1,
            set("malformed-exercise", completedAt = 40),
        ).applied()
        val stored = db.workoutDao().setsForWorkoutExercise(a1).single()
        assertEquals(setId, stored.id)
        assertEquals(w1, stored.workoutId)
        assertEquals("squat", stored.exerciseId)
        assertEquals(a1, stored.workoutExerciseId)
        assertEquals(before2, hierarchySnapshot(w2))
    }

    @Suppress("DEPRECATION")
    @Test
    fun finished_workout_rejects_every_child_mutation_and_legacy_adapter() {
        val workoutId = createWorkout("target")
        val actionId = repo.addAction(workoutId, "squat").applied()
        val setId = repo.addSetToAction(workoutId, actionId, set("squat", completedAt = 10)).applied()
        assertApplied(repo.finishWorkout(workoutId, finishedAt = 100))
        val before = hierarchySnapshot(workoutId)

        val guardedResults = listOf(
            repo.addAction(workoutId, "bench"),
            repo.addSetToAction(workoutId, actionId, set("squat", completedAt = 20)),
            repo.updateSet(workoutId, actionId, setId, 5, 50.0, 60, Fatigue.HARD),
            repo.deleteSet(workoutId, actionId, setId),
            repo.deleteAction(workoutId, actionId),
            repo.finishWorkout(workoutId, finishedAt = 200),
            repo.addSetToAction(actionId, workoutId, "caller-value", set("caller-value", completedAt = 30)),
            repo.updateSet(setId, 5, 50.0, 60, Fatigue.HARD),
            repo.finishWorkout(workoutId, startedAt = 1, finishedAt = 200),
        )
        guardedResults.forEach { assertEquals(TrainingMutationResult.FinishedWorkout, it) }
        assertEquals(before, hierarchySnapshot(workoutId))
    }

    @Suppress("DEPRECATION")
    @Test
    fun compatibility_adapters_keep_current_ui_functional_and_guarded() {
        val workoutId = createWorkout("target")
        val actionId = repo.addAction(workoutId, "squat").applied()

        val setId = repo.addSetToAction(
            actionId,
            workoutId,
            "malformed-caller-exercise",
            set("also-malformed", completedAt = 10),
        ).applied()
        assertApplied(repo.updateSet(setId, 5, 50.0, 60, Fatigue.HARD))
        assertApplied(repo.finishWorkout(workoutId, startedAt = -999, finishedAt = 100))

        val stored = db.workoutDao().setsForWorkoutExercise(actionId).single()
        assertEquals("squat", stored.exerciseId)
        assertEquals(5, stored.reps)
        assertEquals(50.0, stored.weightKg, 0.0)
        assertEquals(60, stored.restSeconds)
        assertEquals("HARD", stored.fatigue)
        assertEquals(1_000L, db.workoutDao().workoutById(workoutId)!!.startedAt)
        assertEquals(100L, db.workoutDao().workoutById(workoutId)!!.finishedAt)
    }

    @Test
    fun missing_targets_return_not_found_without_writes() {
        val existing = createWorkout("existing")
        val before = hierarchySnapshot(existing)

        assertEquals(
            TrainingMutationResult.NotFound,
            repo.updateWorkoutMetadata(999, WorkoutMetadataUpdate("missing", "RED", "2026-07-15")),
        )
        assertEquals(TrainingMutationResult.NotFound, repo.deleteWorkout(999))
        assertEquals(TrainingMutationResult.NotFound, repo.addAction(999, "squat"))
        assertEquals(TrainingMutationResult.NotFound, repo.deleteAction(999, 999))
        assertEquals(TrainingMutationResult.NotFound, repo.deleteSet(999, 999, 999))
        assertEquals(TrainingMutationResult.NotFound, repo.finishWorkout(999, finishedAt = 100))
        assertEquals(before, hierarchySnapshot(existing))
    }

    @Test
    fun repository_maps_unexpected_dao_exception_to_failed() {
        val failure = IllegalStateException("synthetic persistence failure")
        val throwingDao = Proxy.newProxyInstance(
            WorkoutDao::class.java.classLoader,
            arrayOf(WorkoutDao::class.java),
        ) { _, method, _ ->
            if (method.name == "deleteWorkoutGuarded") throw failure
            error("Unexpected method ${method.name}")
        } as WorkoutDao
        val throwingRepo = TrainingRepository(db.exerciseDao(), throwingDao)

        val result = throwingRepo.deleteWorkout(123)

        assertTrue(result is TrainingMutationResult.Failed)
        assertEquals(failure, (result as TrainingMutationResult.Failed).cause)
    }

    @Test(expected = CancellationException::class)
    fun repository_propagates_cancellation_exception() {
        val cancellation = CancellationException("synthetic cancellation")
        val throwingDao = Proxy.newProxyInstance(
            WorkoutDao::class.java.classLoader,
            arrayOf(WorkoutDao::class.java),
        ) { _, method, _ ->
            if (method.name == "deleteWorkoutGuarded") throw cancellation
            error("Unexpected method ${method.name}")
        } as WorkoutDao
        val throwingRepo = TrainingRepository(db.exerciseDao(), throwingDao)

        throwingRepo.deleteWorkout(123)
    }

    private fun createWorkout(subject: String): Long =
        repo.createWorkout(1_000, "2026-07-15", subject, "RED")

    private fun addActionWithSet(workoutId: Long, exerciseId: String, completedAt: Long): Long {
        val actionId = repo.addAction(workoutId, exerciseId).applied()
        repo.addSetToAction(workoutId, actionId, set(exerciseId, completedAt)).applied()
        return actionId
    }

    private fun set(exerciseId: String, completedAt: Long) = WorkoutSet(
        exerciseId = exerciseId,
        setIndex = 0,
        weightKg = completedAt.toDouble(),
        reps = 10,
        restSeconds = 30,
        completedAt = completedAt,
    )

    private fun childSnapshot(workoutId: Long): Pair<List<WorkoutExerciseEntity>, List<WorkoutSetEntity>> {
        val actions = db.workoutDao().exercisesForWorkout(workoutId)
        return actions to actions.flatMap { db.workoutDao().setsForWorkoutExercise(it.id) }
    }

    private fun hierarchySnapshot(workoutId: Long): Triple<WorkoutEntity?, List<WorkoutExerciseEntity>, List<WorkoutSetEntity>> {
        val children = childSnapshot(workoutId)
        return Triple(db.workoutDao().workoutById(workoutId), children.first, children.second)
    }

    private fun <T> TrainingMutationResult<T>.applied(): T {
        assertTrue("Expected Applied but was $this", this is TrainingMutationResult.Applied)
        return (this as TrainingMutationResult.Applied<T>).value
    }

    private fun assertApplied(result: TrainingMutationResult<Unit>) {
        assertEquals(TrainingMutationResult.Applied(Unit), result)
    }
}

internal fun <T> TrainingMutationResult<T>.requireApplied(): T =
    (this as? TrainingMutationResult.Applied<T>)?.value
        ?: error("Expected Applied but was $this")
