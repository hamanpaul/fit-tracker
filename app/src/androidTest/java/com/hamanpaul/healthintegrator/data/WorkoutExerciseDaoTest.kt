package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutExerciseDaoTest {
    private lateinit var db: AppDatabase
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    @Test fun action_and_sets_round_trip_ordered() {
        val dao = db.workoutDao()
        val wid = dao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = null, note = null, subject = "TEST", scheduledDate = "2026-06-13"))
        val a2 = dao.insertWorkoutExercise(WorkoutExerciseEntity(workoutId = wid, exerciseId = "squat", actionIndex = 2))
        val a1 = dao.insertWorkoutExercise(WorkoutExerciseEntity(workoutId = wid, exerciseId = "bench", actionIndex = 1))
        dao.insertSet(WorkoutSetEntity(workoutId = wid, exerciseId = "squat", setIndex = 1, weightKg = 60.0, reps = 8, restSeconds = 90, completedAt = 1100, workoutExerciseId = a2))
        val actions = dao.exercisesForWorkout(wid)
        assertEquals(2, actions.size)
        assertEquals(1, actions[0].actionIndex) // ordered by actionIndex
        assertEquals("bench", actions[0].exerciseId)
        assertEquals(1, dao.setsForWorkoutExercise(a2).size)
    }

    @Test fun deleting_workout_cascades_to_actions_and_sets() {
        val dao = db.workoutDao()
        val wid = dao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = null, note = null))
        val aId = dao.insertWorkoutExercise(WorkoutExerciseEntity(workoutId = wid, exerciseId = "squat", actionIndex = 1))
        dao.insertSet(WorkoutSetEntity(workoutId = wid, exerciseId = "squat", setIndex = 1, weightKg = 0.0, reps = 10, restSeconds = 30, completedAt = 1, workoutExerciseId = aId))
        // delete via raw: reuse existing cascade by deleting the workout row
        db.compileStatement("DELETE FROM workouts WHERE id = $wid").executeUpdateDelete()
        assertEquals(0, dao.exercisesForWorkout(wid).size)
        assertEquals(0, dao.setsForWorkoutExercise(aId).size)
    }
}
