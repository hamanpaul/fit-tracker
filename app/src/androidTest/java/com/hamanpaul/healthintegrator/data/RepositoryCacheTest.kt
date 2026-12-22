package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** 記憶體快取不得回舊資料：每次寫入後讀到的都要和資料庫一致。 */
@RunWith(AndroidJUnit4::class)
class RepositoryCacheTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TrainingRepository

    @Before fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    }

    @After fun close() = db.close()

    @Test fun calendar_follows_create_move_and_delete() {
        assertTrue(repo.workoutsByDate().isEmpty())
        val id = repo.createWorkout(1_000, "2026-12-22", "腿日", "GREEN")
        assertEquals(listOf(id), repo.workoutsByDate().getValue(LocalDate.of(2026, 12, 22)).map { it.id })

        repo.updateWorkoutMetadata(id, WorkoutMetadataUpdate("推日", "RED", "2026-12-15"))
        assertEquals(setOf(LocalDate.of(2026, 12, 15)), repo.workoutsByDate().keys)
        assertEquals("推日", repo.workoutsByDate().values.single().single().subject)

        repo.deleteWorkout(id)
        assertTrue(repo.workoutsByDate().isEmpty())
    }

    @Test fun used_exercises_follow_finish_unit_and_delete() {
        db.exerciseDao().insertAll(listOf(exercise("squat", "深蹲")))
        val id = repo.createWorkout(1_000, "2026-12-22", "腿日")
        val action = (repo.addAction(id, "squat") as TrainingMutationResult.Applied).value
        repo.addSetToAction(id, action, WorkoutSet("squat", 0, 100.0, 5, completedAt = 2_000))
        assertTrue("未完課不算歷史", repo.usedExercises(WeightUnit.KG).isEmpty())

        repo.finishWorkout(id, finishedAt = 3_000)
        assertEquals("1 sets/ 100 kg/ 5 reps", repo.usedExercises(WeightUnit.KG).single().first.lastSummary)
        assertEquals("1 sets/ 220.5 lb/ 5 reps", repo.usedExercises(WeightUnit.LB).single().first.lastSummary)

        repo.deleteWorkout(id)
        assertTrue(repo.usedExercises(WeightUnit.LB).isEmpty())
    }

    @Test fun actions_and_history_follow_every_set_change() {
        val id = repo.createWorkout(1_000, "2026-12-22", "腿日")
        assertTrue(repo.actionsForWorkout(id).isEmpty())
        val action = (repo.addAction(id, "squat") as TrainingMutationResult.Applied).value
        assertEquals(listOf(action), repo.actionsForWorkout(id).map { it.id })
        assertTrue(repo.exerciseHistory("squat", WeightUnit.KG).isEmpty())

        val set = WorkoutSet("squat", 0, 100.0, 5, completedAt = 2_000)
        val setId = (repo.addSetToAction(id, action, set) as TrainingMutationResult.Applied).value
        assertEquals("1 sets/ 100 kg/ 5 reps", repo.exerciseHistory("squat", WeightUnit.KG).single().summary)

        repo.updateSet(id, action, setId, 8, 60.0, 90, null)
        assertEquals(60.0, repo.actionsForWorkout(id).single().sets.single().weightKg, 0.0)
        assertEquals("1 sets/ 60 kg/ 8 reps/r 90 sec", repo.exerciseHistory("squat", WeightUnit.KG).single().summary)

        repo.deleteSet(id, action, setId)
        assertTrue(repo.actionsForWorkout(id).single().sets.isEmpty())
        assertTrue(repo.exerciseHistory("squat", WeightUnit.KG).isEmpty())
        repo.deleteWorkout(id)
        assertTrue(repo.actionsForWorkout(id).isEmpty())
    }

    @Test fun empty_library_is_not_remembered_and_reseed_is_visible() {
        assertTrue(repo.allExercises().isEmpty())
        db.exerciseDao().insertAll(listOf(exercise("squat", "舊名")))
        assertEquals("舊名", repo.allExercises().single().nameZh)

        db.exerciseDao().upsertAll(listOf(exercise("squat", "槓鈴-深蹲")))
        repo.onLibraryChanged()
        assertEquals("槓鈴-深蹲", repo.exercisesById().getValue("squat").nameZh)
    }

    /** 記憶體搜尋要和原本的 SQL 搜尋回相同結果與順序。 */
    @Test fun search_matches_sql_search_on_bundled_library() {
        ExerciseSeeder(ApplicationProvider.getApplicationContext(), db.exerciseDao()).seedIfEmpty()
        listOf("深蹲", " Bench ", "bench press", "PRESS", "槓鈴", "e", "(", "不存在").forEach { query ->
            assertEquals(query, db.exerciseDao().searchZh(query).map { it.id }, repo.searchExercises(query).map { it.id })
        }
    }

    private fun exercise(id: String, nameZh: String) = ExerciseEntity(
        id, id, nameZh, "腿", null, listOf("quadriceps"), emptyList(), null, null, null, null, emptyList(),
    )
}
