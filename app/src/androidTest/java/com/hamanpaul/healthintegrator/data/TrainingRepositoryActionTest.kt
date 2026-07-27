package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingRepositoryActionTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TrainingRepository
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    }

    @After fun close() = db.close()

    @Test fun create_add_action_and_sets() {
        val wid = repo.createWorkout(startedAt = 1000, scheduledDate = "2026-06-13", subject = "腿日")
        val a1 = repo.addAction(wid, "squat").requireApplied()
        val a2 = repo.addAction(wid, "lunge").requireApplied()
        repo.addSetToAction(wid, a1, WorkoutSet("squat", 1, 60.0, 8, restSeconds = 90, completedAt = 1100)).requireApplied()
        repo.addSetToAction(wid, a1, WorkoutSet("squat", 0, 65.0, 6, restSeconds = 90, completedAt = 1200)).requireApplied()
        val actions = repo.actionsForWorkout(wid)
        assertEquals(2, actions.size)
        assertEquals("squat", actions[0].exerciseId)
        assertEquals(1, actions[0].actionIndex)
        assertEquals(2, actions[0].sets.size)
        assertEquals(2, actions[0].sets[1].setIndex) // setIndex computed fresh per action
        assertEquals(0, actions[1].sets.size)
    }

    @Test fun reorder_actions_updates_sortOrder() {
        val wid = repo.createWorkout(startedAt = 1000, scheduledDate = "2026-06-13", subject = "腿日")
        val a1 = repo.addAction(wid, "squat").requireApplied()
        val a2 = repo.addAction(wid, "lunge").requireApplied()
        val a3 = repo.addAction(wid, "deadlift").requireApplied()

        val initialActions = repo.actionsForWorkout(wid)
        assertEquals(listOf(a1, a2, a3), initialActions.map { it.id })

        repo.reorderActions(wid, listOf(a3, a1, a2)).requireApplied()

        val reorderedActions = repo.actionsForWorkout(wid)
        assertEquals(listOf(a3, a1, a2), reorderedActions.map { it.id })
        assertEquals(0, reorderedActions[0].actionIndex)
        assertEquals(1, reorderedActions[1].actionIndex)
        assertEquals(2, reorderedActions[2].actionIndex)
    }
}
