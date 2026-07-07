package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Library version 升版 re-seed（upsert）：舊 nameZh 被刷新、873 全量、既有訓練記錄不受影響。 */
@RunWith(AndroidJUnit4::class)
class ExerciseReseedTest {
    private lateinit var db: AppDatabase
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    @Test fun upsert_refreshes_stale_nameZh_and_reaches_full_count() {
        val dao = db.exerciseDao()
        dao.insertAll(listOf(ExerciseEntity(
            id = "Barbell_Squat", name = "Barbell Squat", nameZh = "舊譯名", family = "腿",
            category = "strength", primaryMuscles = listOf("quadriceps"),
            secondaryMuscles = emptyList(), equipment = "barbell", mechanic = null,
            level = null, force = null, instructions = emptyList(),
        )))
        ExerciseSeeder(ctx, dao).upsertAll()
        assertEquals(873, dao.count())
        assertEquals("槓鈴-深蹲", dao.byIds(listOf("Barbell_Squat")).single().nameZh)
    }

    @Test fun upsert_keeps_existing_workout_sets_and_is_idempotent() {
        val dao = db.exerciseDao()
        val wDao = db.workoutDao()
        val wid = wDao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = null, note = null))
        wDao.insertSet(WorkoutSetEntity(
            workoutId = wid, exerciseId = "Barbell_Squat", setIndex = 1,
            weightKg = 100.0, reps = 5, restSeconds = 90, completedAt = 1100,
        ))
        ExerciseSeeder(ctx, dao).upsertAll()
        ExerciseSeeder(ctx, dao).upsertAll() // 重複 upsert 冪等
        assertEquals(873, dao.count())
        val sets = wDao.setsFor(wid)
        assertEquals(1, sets.size)
        assertEquals("Barbell_Squat", sets[0].exerciseId)
        assertEquals(100.0, sets[0].weightKg, 0.0)
    }
}
