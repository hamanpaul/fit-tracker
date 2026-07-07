package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutDaoFinishedSetsTest {
    private lateinit var db: AppDatabase
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    @Test fun returns_only_sets_from_finished_workouts_newest_first() {
        val dao = db.workoutDao()
        val finished = dao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = 2000, note = null))
        val ongoing = dao.insertWorkout(WorkoutEntity(startedAt = 3000, finishedAt = null, note = null))
        dao.insertSet(WorkoutSetEntity(workoutId = finished, exerciseId = "squat", setIndex = 1, weightKg = 60.0, reps = 8, restSeconds = 90, completedAt = 1100))
        dao.insertSet(WorkoutSetEntity(workoutId = finished, exerciseId = "bench", setIndex = 1, weightKg = 40.0, reps = 10, restSeconds = 60, completedAt = 1500))
        dao.insertSet(WorkoutSetEntity(workoutId = ongoing, exerciseId = "deadlift", setIndex = 1, weightKg = 100.0, reps = 5, restSeconds = 120, completedAt = 3100))
        val out = dao.setsFromFinishedWorkouts()
        assertEquals(listOf("bench", "squat"), out.map { it.exerciseId })
    }

    @Test fun empty_when_no_finished_workouts() {
        val dao = db.workoutDao()
        val ongoing = dao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = null, note = null))
        dao.insertSet(WorkoutSetEntity(workoutId = ongoing, exerciseId = "squat", setIndex = 1, weightKg = 60.0, reps = 8, restSeconds = 90, completedAt = 1100))
        assertEquals(0, dao.setsFromFinishedWorkouts().size)
    }
}
