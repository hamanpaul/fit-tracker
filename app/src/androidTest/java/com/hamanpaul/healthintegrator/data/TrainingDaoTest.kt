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

    @Test fun seed_has_zh_and_family_for_all() {
        ExerciseSeeder(ctx, db.exerciseDao()).seedIfEmpty()
        assertEquals(873, db.exerciseDao().count())
        val leg = db.exerciseDao().byFamily("腿")
        assertTrue("腿系應有動作", leg.isNotEmpty())
        assertTrue("腿系動作應有中文名", leg.all { it.nameZh.isNotBlank() })
    }

    @Test fun search_zh_and_english_ignores_surrounding_whitespace() {
        ExerciseSeeder(ctx, db.exerciseDao()).seedIfEmpty()
        val dao = db.exerciseDao()

        assertTrue(dao.searchZh(" 深蹲 ").any { it.id == "Barbell_Squat" })
        assertTrue(dao.searchZh(" Bench Press ").any { it.id == "Barbell_Bench_Press_-_Medium_Grip" })
    }

    @Test fun set_round_trip_keeps_fatigue_and_name() {
        val wDao = db.workoutDao()
        val wid = wDao.insertWorkout(WorkoutEntity(name = "稻妻-腿-2026-06-16", startedAt = 1000, finishedAt = null, note = null))
        wDao.insertSet(WorkoutSetEntity(workoutId = wid, exerciseId = "Barbell_Squat", setIndex = 1,
            weightKg = 100.0, reps = 5, restSeconds = 120, fatigue = "SPENT", completedAt = 1100))
        assertEquals("SPENT", wDao.setsFor(wid).single().fatigue)
        assertEquals("稻妻-腿-2026-06-16", wDao.workoutById(wid)!!.name)
    }
}
