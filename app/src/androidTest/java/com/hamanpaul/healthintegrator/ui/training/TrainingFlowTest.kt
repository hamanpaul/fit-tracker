package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hamanpaul.healthintegrator.data.TrainingMutationResult.Applied
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.DatabaseProvider
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TrainingFlowTest {
    @get:Rule val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val repo = TrainingRepository(db.exerciseDao(), db.workoutDao())

    private fun waitForText(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun setDetail(workoutId: Long) = compose.setContent {
        var revision by remember { mutableIntStateOf(0) }
        MaterialTheme {
            SessionDetailScreen(
                repo, WeightUnit.LB, repo.workoutById(workoutId)!!, editable = true, refreshRevision = revision,
                expanded = null, onToggle = {}, onNavigate = {}, onPrompt = {},
                onMutationResult = { revision++; it is Applied },
            )
        }
    }

    /** 回到月曆後訓練就算關閉：從設定頁返回時要停在月曆，不能再打開可能過期的訓練。 */
    @Test fun returning_to_the_calendar_closes_the_workout() {
        val today = LocalDate.now()
        val dao = DatabaseProvider.get(context).workoutDao()
        val appRepo = TrainingRepository(DatabaseProvider.get(context).exerciseDao(), dao)
        val id = appRepo.createWorkout(System.currentTimeMillis(), today.toString(), "回歸測試")
        try {
            compose.setContent { MaterialTheme { TrainingRoot() } }
            waitForText("回歸測試")
            compose.onNodeWithText("${today.dayOfMonth}").performClick()
            waitForText("＋")
            compose.onNodeWithText("回歸測試").performClick()
            waitForText("＋ 動作")
            compose.onNodeWithText("←").performClick()
            waitForText("🔒 鎖定中")
            compose.onNodeWithText("⚙").performClick()
            waitForText("單位")
            compose.onNodeWithText("←").performClick()
            waitForText("🔒 鎖定中")
            compose.onNode(hasText("＋ 動作")).assertDoesNotExist()
        } finally {
            appRepo.deleteWorkout(id)
        }
    }

    @Test fun create_button_submits_only_once() {
        var created = 0
        compose.setContent { MaterialTheme { CreateWorkout(LocalDate.of(2026, 6, 17)) { _, _, _ -> created++ } } }
        repeat(2) { compose.onNodeWithText("建立").performClick() }
        assertEquals(1, created)
    }

    @Test fun quick_moves_save_the_order_on_screen() {
        val workoutId = repo.createWorkout(1L, "2026-06-17", "排序")
        val ids = listOf("a", "b", "c").map { (repo.addAction(workoutId, it) as Applied).value }
        setDetail(workoutId)
        waitForText("a")
        // 三個動作下移 3n + 2 次等於下移 2 次；多按幾輪才碰得到「寫入完成、重讀未完成」的空檔。
        repeat(20) { compose.onNodeWithTag("action-move-down-${ids[0]}").performClick() }
        compose.waitUntil(5_000) { repo.actionsForWorkout(workoutId).map { it.id } == listOf(ids[1], ids[2], ids[0]) }
    }

    @Test fun tonnage_of_pound_weights_is_rounded() {
        val workoutId = repo.createWorkout(1L, "2026-06-17", "磅")
        val action = (repo.addAction(workoutId, "a") as Applied).value
        repo.addSetToAction(workoutId, action, WorkoutSet("a", 0, WeightUnit.LB.toKg(100.0), 10, completedAt = 1L))
        setDetail(workoutId)
        waitForText("453.6")
    }

    @Test fun clearing_a_number_restores_its_default() {
        val prefs = TrainingPrefs(context)
        try {
            runBlocking { prefs.setBodyweightKg(81.5); prefs.setMet(7.25) }
            compose.setContent { MaterialTheme { SettingsScreen(prefs, WeightUnit.KG, {}) } }
            waitForText("81.5")
            compose.onNodeWithTag("training-settings-bodyweight").performTextReplacement("")
            compose.onNodeWithTag("training-settings-met").performTextReplacement("")
            compose.waitUntil(5_000) { runBlocking { prefs.bodyweightKg() == 0.0 && prefs.met() == TrainingPrefs.DEFAULT_MET } }
        } finally {
            runBlocking { prefs.resetUserPreferences() }
        }
    }
}
