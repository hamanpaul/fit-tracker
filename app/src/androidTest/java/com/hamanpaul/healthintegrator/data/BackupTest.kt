package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hamanpaul.healthintegrator.data.TrainingMutationResult.Applied
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import com.hamanpaul.healthintegrator.settings.SavedSettings
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val source = open()
    private val target = open()
    private val settings = SavedSettings("LB", 81.5, 7.25, listOf("公園"))

    private fun open() = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private fun AppDatabase.repo() = TrainingRepository(exerciseDao(), workoutDao())

    @After fun close() { source.close(); target.close() }

    /** 建立 [count] 次訓練，每次一個動作兩組；第一次未完課。 */
    private fun AppDatabase.fill(count: Int, day: Int) = repo().run {
        repeat(count) { i ->
            val id = createWorkout(1_000L + i, "2026-12-%02d".format(day + i), "腿日 🏋️ \"$i\"", "GREEN")
            val action = (addAction(id, "Barbell_Squat") as Applied).value
            addSetToAction(id, action, WorkoutSet("Barbell_Squat", 0, WeightUnit.LB.toKg(100.0 + i), 5, 90, Fatigue.HARD, 2_000L + i))
            addSetToAction(id, action, WorkoutSet("Barbell_Squat", 0, 60.0, 3, completedAt = 3_000L + i))
            if (i > 0) finishWorkout(id, 4_000L + i, "備註")
        }
    }

    @Test fun restore_replaces_everything_and_keeps_rows_identical() {
        source.fill(3, day = 1)
        source.workoutDao().insertSet(WorkoutSetEntity(0, 1, "舊資料", 1, 20.0, 8, null, null, 9_000)) // 沒有所屬動作卡的舊資料也要留著
        target.fill(2, day = 20)
        val repo = target.repo()
        assertEquals(2, repo.workoutsByDate().size) // 先讓快取有舊內容
        repo.actionsForWorkout(1); repo.exerciseHistory("Barbell_Squat", WeightUnit.KG)

        val backup = source.repo().backup(settings)
        assertEquals(Triple(3, 3, 7), Triple(backup.workouts.size, backup.actions.size, backup.sets.size))
        assertTrue(repo.restore(backup) {} is Applied)

        assertEquals(backup, target.repo().backup(settings))
        assertEquals((1..3).map { LocalDate.of(2026, 12, it) }.toSet(), repo.workoutsByDate().keys)
        assertEquals(source.repo().actionsForWorkout(1), repo.actionsForWorkout(1))
        assertEquals(
            source.repo().exerciseHistory("Barbell_Squat", WeightUnit.KG), repo.exerciseHistory("Barbell_Squat", WeightUnit.KG),
        )
        assertEquals("匯入後新增的訓練不得沿用既有 id", 4L, repo.createWorkout(1, "2026-12-30", "新"))
    }

    @Test fun failed_restore_keeps_existing_records() {
        source.fill(3, day = 1)
        target.fill(2, day = 20)
        val before = target.repo().backup(settings)
        val good = source.repo().backup(settings)
        val broken = mapOf(
            "重複的訓練" to good.copy(workouts = good.workouts + good.workouts.first()),
            "找不到所屬訓練的動作" to good.copy(workouts = good.workouts.drop(1)),
            "找不到所屬動作的組數" to good.copy(actions = good.actions.drop(1)),
        )
        broken.forEach { (reason, backup) ->
            assertTrue(reason, target.repo().restore(backup) {} is TrainingMutationResult.Failed)
            assertEquals(reason, before, target.repo().backup(settings))
        }
        assertTrue(target.repo().restore(good) { error("設定寫入失敗") } is TrainingMutationResult.Failed)
        assertEquals("設定寫入失敗", before, target.repo().backup(settings))
    }

    @Test fun settings_round_trip_keeps_unset_values_and_library_version() = runBlocking {
        val prefs = TrainingPrefs(context)
        val original = prefs.saved()
        val version = prefs.exerciseLibraryVersion()
        try {
            prefs.restore(settings)
            assertEquals(settings, prefs.saved())
            prefs.restore(SavedSettings(met = 6.0))
            assertEquals(SavedSettings(met = 6.0), prefs.saved())
            assertEquals(WeightUnit.KG, prefs.weightUnit())
            assertEquals(version, prefs.exerciseLibraryVersion())
        } finally {
            prefs.restore(original)
        }
    }
}
