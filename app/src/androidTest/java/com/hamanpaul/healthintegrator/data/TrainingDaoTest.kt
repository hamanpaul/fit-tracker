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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingDaoTest {
    private lateinit var db: AppDatabase
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun close() {
        db.close()
    }

    @Test fun seed_from_asset_then_search() {
        ExerciseSeeder(ctx, db.exerciseDao()).seedIfEmpty()
        assertTrue("seed 應 >100 筆", db.exerciseDao().count() > 100)
        assertTrue("搜尋 Bench 應有結果", db.exerciseDao().search("Bench").isNotEmpty())
        // 再 seed 一次應為 no-op(已有資料)
        val before = db.exerciseDao().count()
        ExerciseSeeder(ctx, db.exerciseDao()).seedIfEmpty()
        assertEquals(before, db.exerciseDao().count())
    }

    @Test fun workout_sets_round_trip() {
        val wDao = db.workoutDao()
        val wid = wDao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = null, note = null))
        wDao.insertSet(
            WorkoutSetEntity(
                workoutId = wid, exerciseId = "Bench_Press", setIndex = 1,
                weightKg = 60.0, reps = 8, restSeconds = 90, completedAt = 1100,
            ),
        )
        val sets = wDao.setsFor(wid)
        assertEquals(1, sets.size)
        assertEquals(60.0, sets[0].weightKg, 0.0)
        assertEquals(90, sets[0].restSeconds)
    }
}
