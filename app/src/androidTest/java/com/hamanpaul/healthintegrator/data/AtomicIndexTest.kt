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
class AtomicIndexTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TrainingRepository
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    }
    @After fun close() = db.close()
    @Test fun action_and_set_indices_are_sequential_via_max_plus_one() {
        val wid = repo.createWorkout(1000, "2026-06-13", "腿")
        val a1 = repo.addAction(wid, "squat").requireApplied()
        val a2 = repo.addAction(wid, "squat").requireApplied()  // duplicate exercise
        val acts = repo.actionsForWorkout(wid)
        assertEquals(listOf(1, 2), acts.map { it.actionIndex })
        repo.addSetToAction(wid, a1, WorkoutSet("squat", 0, 0.0, 10, completedAt = 1)).requireApplied()
        repo.addSetToAction(wid, a1, WorkoutSet("squat", 0, 5.0, 8, completedAt = 2)).requireApplied()
        val sets = repo.actionsForWorkout(wid).first { it.id == a1 }.sets
        assertEquals(listOf(1, 2), sets.map { it.setIndex })
        assertEquals(0, repo.actionsForWorkout(wid).first { it.id == a2 }.sets.size)
    }
}
