package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import android.view.View
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hamanpaul.healthintegrator.data.TrainingMutationResult.Applied
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.DatabaseProvider
import com.hamanpaul.healthintegrator.data.db.WorkoutDao
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.runBlocking


import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.util.concurrent.CountDownLatch

class TrainingFlowTest {
    @get:Rule val compose = ViewRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val repo = TrainingRepository(db.exerciseDao(), db.workoutDao())

    private fun waitForText(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private lateinit var detail: SessionDetailScreen

    private fun setDetail(workoutId: Long, repo: TrainingRepository = this.repo) = compose.setContent {
        detail = SessionDetailScreen(
            context, compose.scope, repo, WeightUnit.LB, repo.workoutById(workoutId)!!, editable = true,
            onMutationResult = { detail.reload(); it is Applied },
        )
        put(detail, MATCH, MATCH)
        detail.reload()
    }

    private val today = LocalDate.now()

    /** 在正式資料庫建一筆今天的訓練並打開整個 App；結束後刪除。 */
    private fun withOpenWorkout(subject: String, test: (repo: TrainingRepository, id: Long) -> Unit) {
        val appRepo = DatabaseProvider.get(context).run { TrainingRepository(exerciseDao(), workoutDao()) }
        val id = appRepo.createWorkout(System.currentTimeMillis(), today.toString(), subject)
        appRepo.addAction(id, "Barbell_Squat")
        appRepo.workoutsByDate()
        try {
            compose.setContent { put(TrainingRoot(context, compose.scope, appRepo), MATCH, MATCH) }
            compose.onNodeWithText("${today.dayOfMonth}").performClick()
            compose.onNodeWithText(subject).performClick()
            waitForText("▼")
            test(appRepo, id)
        } finally {
            appRepo.deleteWorkout(id)
        }
    }

    /** 回到月曆後訓練就算關閉：從設定頁返回時要停在月曆，不能再打開可能過期的訓練。 */
    @Test fun returning_to_the_calendar_closes_the_workout() = withOpenWorkout("回歸測試") { _, _ ->
        compose.onNodeWithText("←").performClick()
        waitForText("🔒 鎖定中")
        compose.onNodeWithText("⚙").performClick()
        waitForText("單位")
        compose.onNodeWithText("←").performClick()
        waitForText("🔒 鎖定中")
        compose.onNodeWithText("＋ 動作").assertDoesNotExist()
    }

    /** 訓練在別處結束後，下一次寫入會失敗：要顯示原因，並收起所有修改按鈕。 */
    @Test fun workout_finished_elsewhere_becomes_read_only() = withOpenWorkout("別處結束") { _, id ->
        DatabaseProvider.get(context).workoutDao().finishWorkoutGuarded(id, System.currentTimeMillis(), null)
        compose.onNodeWithText("結束").performClick()
        waitForText("此訓練已結束，無法修改動作或組數。")
        assertTrue("訊息要攔住觸控", compose.onNodeWithText("此訓練已結束，無法修改動作或組數。").view.isClickable)
        waitForText("訓練已在其他流程結束")
        compose.onNodeWithText("＋ 動作").assertDoesNotExist()
        compose.onNodeWithTag("action-delete-header").assertDoesNotExist()
    }

    /** 詳情頁離開畫面時會釋放元件，回來要完整重建並保持展開。 */
    @Test fun returning_from_the_picker_restores_the_expanded_card() = withOpenWorkout("來回切換") { _, _ ->
        val header = compose.onNodeWithTag("action-delete-header").view.parent as View
        compose.runOnIdle { header.performClick() }
        compose.onNodeWithTag("training-action-add-set").performClick()
        waitForText("Warm-Up")
        compose.onNodeWithText("＋ 動作").performClick()
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithText("Warm-Up").assertExists()
        compose.onNodeWithTag("training-action-add-set").assertExists()
        compose.onNodeWithText("＋ 動作").assertExists()
    }

    @Test fun deleting_a_rescheduled_workout_returns_to_its_new_date() = withOpenWorkout("改期後刪除") { _, _ ->
        val newDate = today.plusDays(40).toString()
        compose.onNodeWithTag("workout-edit").performClick()
        compose.onNodeWithTag("workout-metadata-date").performTextReplacement(newDate)
        compose.onNodeWithTag("workout-metadata-confirm").performClick()
        compose.waitUntil(5_000) { openDialog == null }
        compose.onNodeWithTag("workout-delete").performClick()
        compose.onNodeWithTag("workout-delete-confirm").performClick()
        waitForText("這天還沒有訓練，按 ＋ 新增")
        assertEquals(2, compose.onAllNodesWithText(newDate).fetchSemanticsNodes().size)
    }

    @Test fun only_one_dialog_opens_at_a_time() {
        compose.setContent { repeat(2) { context.workoutDeleteDialog({}) {} } }
        assertEquals(1, compose.onAllNodesWithTag("workout-delete-confirm").fetchSemanticsNodes().size)
        compose.onNodeWithTag("workout-delete-cancel").performClick()
        compose.setContent { context.workoutDeleteDialog({}) {} }
        compose.onNodeWithTag("workout-delete-confirm").assertExists()
    }

    /** 程式填入的值（例如開啟設定時）不算輸入，否則會把預設值寫成使用者的設定。 */
    @Test fun only_typing_counts_as_input() {
        val typed = mutableListOf<String>()
        lateinit var field: Field
        compose.setContent { field = field("體重", "70", "field") { typed += it } }
        compose.runOnIdle { field.value = "71" }
        assertEquals(emptyList<String>(), typed)
        compose.onNodeWithTag("field").performTextReplacement("72")
        assertEquals(listOf("72"), typed)
    }

    @Test fun create_button_submits_only_once() {
        var created = 0
        compose.setContent { createWorkout(LocalDate.of(2026, 6, 17)) { _, _, _ -> created++ } }
        repeat(2) { compose.onNodeWithText("建立").performClick() }
        assertEquals(1, created)
    }

    /** 排序的寫入會停在這裡，直到測試放行。 */
    private val reorderGate = CountDownLatch(1)
    private val slowRepo = TrainingRepository(db.exerciseDao(), object : WorkoutDao by db.workoutDao() {
        override fun reorderActionsGuarded(workoutId: Long, orderedActionIds: List<Long>) =
            reorderGate.await().let { db.workoutDao().reorderActionsGuarded(workoutId, orderedActionIds) }
    })

    /** 建立 a、b、c 三個動作，執行 [test] 後才放行寫入；回傳最後存下來的順序（原本位置的編號）。 */
    private fun orderAfter(test: (moveFirstDown: () -> Unit) -> Unit): List<Int> {
        val workoutId = repo.createWorkout(1L, "2026-06-17", "排序")
        val ids = listOf("a", "b", "c").map { (repo.addAction(workoutId, it) as Applied).value }
        setDetail(workoutId, slowRepo)
        waitForText("a")
        test { compose.onNodeWithTag("action-move-down-${ids[0]}").performClick() }
        reorderGate.countDown()
        Thread.sleep(500)
        compose.waitForIdle()
        return db.workoutDao().exercisesForWorkout(workoutId).map { ids.indexOf(it.id) }
    }

    @Test fun quick_moves_save_the_order_on_screen() =
        assertEquals(listOf(1, 2, 0), orderAfter { moveFirstDown -> repeat(2) { moveFirstDown() } })

    /** 排序還沒寫完時，重讀到的舊順序不能蓋掉畫面，否則接著會被存回去。 */
    @Test fun a_reload_during_a_move_does_not_undo_it() = assertEquals(
        listOf(1, 0, 2),
        orderAfter { moveFirstDown ->
            moveFirstDown()
            compose.runOnIdle { detail.reload() }
            Thread.sleep(200)
        },
    )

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
            compose.setContent { put(SettingsScreen(context, compose.scope, prefs, WeightUnit.KG, {}), MATCH, MATCH) }
            waitForText("81.5")
            compose.onNodeWithTag("training-settings-bodyweight").performTextReplacement("")
            compose.onNodeWithTag("training-settings-met").performTextReplacement("")
            compose.waitUntil(5_000) { runBlocking { prefs.bodyweightKg() == 0.0 && prefs.met() == TrainingPrefs.DEFAULT_MET } }
        } finally {
            runBlocking { prefs.resetUserPreferences() }
        }
    }
}
