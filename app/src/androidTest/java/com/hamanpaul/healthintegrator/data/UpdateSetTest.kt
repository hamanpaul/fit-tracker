package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.training.input.SetValueDraft
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WeightUnit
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
        val aid = repo.addAction(wid, "squat").requireApplied()
        val sid = repo.addSetToAction(wid, aid, WorkoutSet("squat", 1, 0.0, 10, restSeconds = 30, completedAt = 1)).requireApplied()
        repo.updateSet(wid, aid, sid, reps = 8, weightKg = 60.0, restSeconds = 90, fatigue = Fatigue.HARD).requireApplied()
        val s = repo.actionsForWorkout(wid).single().sets.single()
        assertEquals(8, s.reps); assertEquals(60.0, s.weightKg, 0.0); assertEquals(90, s.restSeconds); assertEquals(Fatigue.HARD, s.fatigue)
    }

    @Test fun direct_input_persists_lb_once_and_distinguishes_null_from_zero_rest() {
        val wid = repo.createWorkout(1000, "2026-07-15", "推")
        val aid = repo.addAction(wid, "bench").requireApplied()
        val sid = repo.addSetToAction(
            wid,
            aid,
            WorkoutSet("bench", 1, 0.0, 10, restSeconds = 30, completedAt = 1),
        ).requireApplied()

        val clearedRest = SetValueDraft("12", "100", "").confirmed(WeightUnit.LB)!!
        repo.updateSet(wid, aid, sid, clearedRest.reps, clearedRest.weightKg, clearedRest.restSeconds, Fatigue.MODERATE).requireApplied()
        var stored = repo.actionsForWorkout(wid).single().sets.single()
        assertEquals(12, stored.reps)
        assertEquals(45.359237, stored.weightKg, 0.000001)
        assertEquals(null, stored.restSeconds)

        val zeroRest = SetValueDraft("12", "100", "0").confirmed(WeightUnit.LB)!!
        repo.updateSet(wid, aid, sid, zeroRest.reps, zeroRest.weightKg, zeroRest.restSeconds, Fatigue.MODERATE).requireApplied()
        stored = repo.actionsForWorkout(wid).single().sets.single()
        assertEquals(0, stored.restSeconds)
    }
}
