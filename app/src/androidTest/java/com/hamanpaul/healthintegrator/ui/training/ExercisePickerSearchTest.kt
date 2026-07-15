package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.ExerciseEntity
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExercisePickerSearchTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var db: AppDatabase
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.exerciseDao().insertAll(
            listOf(
                exercise("Barbell_Squat", "Barbell Squat", "槓鈴-深蹲", "腿", "quadriceps", "barbell"),
                exercise(
                    "Barbell_Bench_Press_-_Medium_Grip",
                    "Barbell Bench Press - Medium Grip",
                    "槓鈴-臥推(中握)",
                    "胸",
                    "chest",
                    "barbell",
                ),
            ),
        )
    }

    @After fun close() = db.close()

    @Test
    fun empty_query_opens_with_family_catalog_and_visible_search() {
        setPicker()

        compose.onNodeWithText("搜尋動作").assertExists()
        compose.onNodeWithText("腿 系").assertExists()
        compose.onNodeWithText("胸 系").assertExists()

        compose.onNodeWithText("腿 系").performClick()
        waitForText("槓鈴-深蹲")
        compose.onNodeWithText("搜尋動作").performTextInput("Bench")
        waitForText("槓鈴-臥推(中握)")

        compose.onNodeWithText("搜尋動作").performTextClearance()
        waitForText("槓鈴-深蹲")
        compose.onNodeWithText("建議動作").assertExists()
    }

    @Test
    fun query_in_pattern_mode_is_global_and_clear_restores_selected_pattern() {
        setPicker()
        compose.onNodeWithText("型態").performClick()
        compose.onNodeWithText("下肢").performClick()
        waitForText("槓鈴-深蹲")

        compose.onNodeWithText("搜尋動作").performTextInput(" Bench Press ")
        waitForText("槓鈴-臥推(中握)")
        compose.onNodeWithText("槓鈴-深蹲").assertDoesNotExist()

        compose.onNodeWithText("搜尋動作").performTextClearance()
        waitForText("槓鈴-深蹲")
        compose.onNodeWithText("槓鈴-臥推(中握)").assertDoesNotExist()
    }

    private fun setPicker() {
        val repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
        compose.setContent {
            MaterialTheme {
                ExercisePicker(
                    repo = repo,
                    workoutId = 1L,
                    unit = WeightUnit.KG,
                    onAdd = {},
                    onDone = {},
                )
            }
        }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun exercise(
        id: String,
        name: String,
        nameZh: String,
        family: String,
        muscle: String,
        equipment: String,
    ) = ExerciseEntity(
        id = id,
        name = name,
        nameZh = nameZh,
        family = family,
        category = "strength",
        primaryMuscles = listOf(muscle),
        secondaryMuscles = emptyList(),
        equipment = equipment,
        mechanic = null,
        level = null,
        force = null,
        instructions = emptyList(),
    )
}
