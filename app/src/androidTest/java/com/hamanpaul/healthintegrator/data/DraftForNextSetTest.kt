package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DraftForNextSetTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TrainingRepository
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    }

    @After fun close() = db.close()

    @Test fun second_empty_card_carries_from_sibling_card() = runBlocking {
        val wid = repo.createWorkout(startedAt = 1000, scheduledDate = "2026-07-07", subject = "腿日")
        val a1 = repo.addAction(wid, "squat").requireApplied()
        repo.addSetToAction(wid, a1, WorkoutSet("squat", 0, 2.0, 12, restSeconds = 30, fatigue = Fatigue.WARM_UP, completedAt = 1100)).requireApplied()
        repo.addSetToAction(wid, a1, WorkoutSet("squat", 0, 2.5, 10, restSeconds = 30, fatigue = Fatigue.MODERATE, completedAt = 1200)).requireApplied()
        repo.addSetToAction(wid, a1, WorkoutSet("squat", 0, 3.0, 8, restSeconds = 35, fatigue = Fatigue.HARD, completedAt = 1300)).requireApplied()
        val a2 = repo.addAction(wid, "squat").requireApplied()
        val d = repo.draftForNextSet(a2, wid, "squat")
        assertEquals(8, d.reps)
        assertEquals(3.0, d.weightKg, 0.0)
        assertEquals(35, d.restSeconds)
        assertEquals(Fatigue.HARD, d.fatigue)
    }

    @Test fun empty_card_falls_back_to_cross_workout_history() = runBlocking {
        val w1 = repo.createWorkout(startedAt = 1000, scheduledDate = "2026-07-01", subject = "腿日")
        val h1 = repo.addAction(w1, "squat").requireApplied()
        repo.addSetToAction(w1, h1, WorkoutSet("squat", 0, 5.0, 6, restSeconds = 90, fatigue = Fatigue.VERY_HARD, completedAt = 2000)).requireApplied()
        repo.finishWorkout(w1, finishedAt = 3000).requireApplied()
        val w2 = repo.createWorkout(startedAt = 5000, scheduledDate = "2026-07-07", subject = "腿日")
        val a = repo.addAction(w2, "squat").requireApplied()
        val d = repo.draftForNextSet(a, w2, "squat")
        assertEquals(6, d.reps)
        assertEquals(5.0, d.weightKg, 0.0)
        assertEquals(90, d.restSeconds)
        assertEquals(Fatigue.VERY_HARD, d.fatigue)
    }

    @Test fun brand_new_exercise_without_history_uses_fixed_defaults() = runBlocking {
        val wid = repo.createWorkout(startedAt = 1000, scheduledDate = "2026-07-07", subject = "推日")
        val a = repo.addAction(wid, "bench-press").requireApplied()
        val d = repo.draftForNextSet(a, wid, "bench-press")
        assertEquals(10, d.reps)
        assertEquals(0.0, d.weightKg, 0.0)
        assertEquals(30, d.restSeconds)
        assertEquals(Fatigue.WARM_UP, d.fatigue)
    }

    @Test fun history_fallback_excludes_current_workout_orphan_sets() = runBlocking {
        val wid = repo.createWorkout(startedAt = 1000, scheduledDate = "2026-07-07", subject = "腿日")
        // 當前 workout 內存在不掛 action 的 orphan set（raw insertSet 路徑）：
        // 跨 workout 歷史 tier 不得撿到它，空卡首組應回固定預設。
        db.workoutDao().insertSet(
            WorkoutSetEntity(
                workoutId = wid,
                exerciseId = "squat",
                setIndex = 0,
                weightKg = 99.0,
                reps = 99,
                restSeconds = 99,
                fatigue = "HARD",
                completedAt = 1100,
                workoutExerciseId = null,
            )
        )
        val a = repo.addAction(wid, "squat").requireApplied()
        val d = repo.draftForNextSet(a, wid, "squat")
        assertEquals(10, d.reps)
        assertEquals(0.0, d.weightKg, 0.0)
        assertEquals(30, d.restSeconds)
        assertEquals(Fatigue.WARM_UP, d.fatigue)
    }
}
