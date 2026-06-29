package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CreateWorkoutFieldsTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TrainingRepository
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    }

    @After fun close() = db.close()

    @Test fun createWorkout_fields_survive_to_domain() {
        repo.createWorkout(startedAt = 1000, scheduledDate = "2026-06-13", subject = "腿日", colorLabel = "GREEN")
        val w = repo.recentWorkouts().single()
        assertEquals("2026-06-13", w.scheduledDate)
        assertEquals("腿日", w.subject)
        assertEquals("GREEN", w.colorLabel)
    }
}
