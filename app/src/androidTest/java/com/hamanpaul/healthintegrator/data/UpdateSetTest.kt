package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdateSetTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TrainingRepository
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    }
    @After fun close() = db.close()
    @Test fun update_set_changes_values() {
        val wid = repo.createWorkout(1000, "2026-06-13", "腿")
        val aid = repo.addAction(wid, "squat")
        val sid = repo.addSetToAction(aid, wid, "squat", WorkoutSet("squat", 1, 0.0, 10, restSeconds = 30, completedAt = 1))
        repo.updateSet(sid, reps = 8, weightKg = 60.0, restSeconds = 90, fatigue = Fatigue.HARD)
        val s = repo.actionsForWorkout(wid).single().sets.single()
        assertEquals(8, s.reps); assertEquals(60.0, s.weightKg, 0.0); assertEquals(90, s.restSeconds); assertEquals(Fatigue.HARD, s.fatigue)
    }
}
