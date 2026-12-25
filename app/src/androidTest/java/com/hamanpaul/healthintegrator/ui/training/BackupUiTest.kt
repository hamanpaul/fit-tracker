package com.hamanpaul.healthintegrator.ui.training

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hamanpaul.healthintegrator.data.Backup
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.WorkoutDao
import com.hamanpaul.healthintegrator.settings.SavedSettings
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

class BackupUiTest {
    @get:Rule val compose = ViewRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    private val prefs = TrainingPrefs(context)
    private val file = File(context.cacheDir, "backup-test.json")
    private val today = LocalDate.now()
    private lateinit var original: SavedSettings
    private lateinit var root: TrainingRoot
    private var picked: Pair<Intent, FileRequest>? = null

    @Before fun open() {
        original = runBlocking { prefs.saved() }
        runBlocking { prefs.restore(SavedSettings()) }
        repo.createWorkout(1_000, "$today", "原有訓練")
        show { intent, request -> picked = intent to request }
    }

    @After fun close() {
        runBlocking { prefs.restore(original) }
        file.delete()
        db.close()
    }

    private fun show(pickFile: (Intent, FileRequest) -> Unit) = compose.setContent {
        root = TrainingRoot(context, compose.scope, repo, pickFile = pickFile)
        put(root, MATCH, MATCH)
    }

    private fun waitForText(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun choose(request: FileRequest) = compose.runOnIdle { root.onFileChosen(request, Uri.fromFile(file)) }

    private fun backup(vararg subjects: String) = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries().build().run {
            val other = TrainingRepository(exerciseDao(), workoutDao())
            subjects.forEach { other.createWorkout(2_000, "$today", it) }
            other.backup(SavedSettings(weightUnit = "LB")).also { close() }
        }

    private fun subjects() = repo.recentWorkouts().map { it.subject }

    @Test fun settings_buttons_open_the_system_file_picker() {
        compose.onNodeWithText("⚙").performClick()
        compose.onNodeWithTag("backup-export").performScrollTo().performClick()
        val (export, request) = picked!!
        assertEquals(FileRequest.EXPORT, request)
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, export.action)
        assertEquals("fit-tracker-$today.json", export.getStringExtra(Intent.EXTRA_TITLE))
        compose.onNodeWithTag("backup-import").performClick()
        assertEquals(Intent.ACTION_OPEN_DOCUMENT to FileRequest.IMPORT, picked!!.first.action to picked!!.second)
    }

    @Test fun missing_file_picker_is_reported() {
        show { _, _ -> throw ActivityNotFoundException() }
        compose.onNodeWithText("⚙").performClick()
        compose.onNodeWithTag("backup-export").performScrollTo().performClick()
        waitForText("這台裝置沒有檔案管理程式，無法選擇檔案。")
    }

    @Test fun export_overwrites_the_whole_file() {
        file.writeText("x".repeat(100_000))
        choose(FileRequest.EXPORT)
        waitForText("已匯出 1 次訓練。")
        assertEquals(repo.backup(SavedSettings()), file.inputStream().use(Backup::read))
    }

    @Test fun failed_export_is_reported() {
        file.delete(); file.mkdir()
        choose(FileRequest.EXPORT)
        waitForText("匯出失敗：無法確認檔案已存好，請換個位置再試一次。")
    }

    /** 寫入沒有錯誤、內容卻沒留下來（例如雲端硬碟空間不足），不能說匯出成功。 */
    @Test fun export_that_cannot_be_read_back_is_a_failure() {
        compose.runOnIdle { root.onFileChosen(FileRequest.EXPORT, Uri.parse("file:///dev/null")) }
        waitForText("匯出失敗：無法確認檔案已存好，請換個位置再試一次。")
    }

    @Test fun invalid_file_changes_nothing() {
        file.writeText("不是匯出檔")
        choose(FileRequest.IMPORT)
        waitForText("無法匯入：這不是 fit-tracker 的匯出檔，或是由更新版本的 App 匯出。")
        compose.onNodeWithText("匯入紀錄？").assertDoesNotExist()
        assertEquals(listOf("原有訓練"), subjects())
    }

    @Test fun import_needs_confirmation_then_replaces_records_and_settings() {
        file.outputStream().use { Backup.write(backup("匯入甲", "匯入乙"), it) }
        choose(FileRequest.IMPORT)
        waitForText("匯入紀錄？")
        compose.onNodeWithText("檔案內有 2 次訓練、0 組。手機上現有的 1 次訓練與設定會全部被取代，無法復原。").assertExists()
        compose.onNodeWithTag("backup-import-cancel").performClick()
        compose.onNodeWithText("匯入紀錄？").assertDoesNotExist()
        assertEquals(listOf("原有訓練"), subjects())
        compose.onNodeWithText("原有訓練").assertExists()

        choose(FileRequest.IMPORT)
        waitForText("匯入紀錄？")
        compose.onNodeWithTag("backup-import-confirm").performClick()
        waitForText("已匯入 2 次訓練。")
        compose.onNodeWithText("匯入甲").assertExists()
        compose.onNodeWithText("原有訓練").assertDoesNotExist()
        assertEquals(setOf("匯入甲", "匯入乙"), subjects().toSet())
        assertEquals(WeightUnit.LB, runBlocking { prefs.weightUnit() })
    }

    /** 寫入途中旋轉螢幕：舊畫面已關閉，結果要出現在新畫面，而且不能留著舊月曆。 */
    @Test fun import_finishes_on_the_screen_that_replaced_the_original() {
        file.outputStream().use { Backup.write(backup("匯入甲"), it) }
        val oldScope = MainScope()
        compose.setContent { root = TrainingRoot(context, oldScope, repo); put(root, MATCH, MATCH) }
        val newRepo = TrainingRepository(db.exerciseDao(), db.workoutDao()).apply { workoutsByDate() }
        choose(FileRequest.IMPORT)
        waitForText("匯入紀錄？")

        val locked = CountDownLatch(1)
        val release = CountDownLatch(1)
        val writer = thread { db.runInTransaction { locked.countDown(); release.await() } } // 讓匯入停在等待寫入
        locked.await()
        compose.onNodeWithTag("backup-import-confirm").performClick()
        compose.setContent { oldScope.cancel(); put(TrainingRoot(context, compose.scope, newRepo), MATCH, MATCH) }
        compose.onNodeWithText("原有訓練").assertExists()
        release.countDown(); writer.join()

        waitForText("已匯入 1 次訓練。")
        compose.onNodeWithText("匯入甲").assertExists()
        compose.onNodeWithText("原有訓練").assertDoesNotExist()
    }

    /** 同時開著兩個畫面、上層那個先關掉：下層的匯入仍要更新自己。 */
    @Test fun import_updates_its_own_screen_after_a_newer_one_closed() {
        file.outputStream().use { Backup.write(backup("匯入甲"), it) }
        compose.runOnIdle {
            val newer = TrainingRoot(context, compose.scope, repo)
            compose.content.addView(newer)
            compose.content.removeView(newer)
        }
        choose(FileRequest.IMPORT)
        waitForText("匯入紀錄？")
        compose.onNodeWithTag("backup-import-confirm").performClick()
        waitForText("已匯入 1 次訓練。")
        compose.onNodeWithText("匯入甲").assertExists()
    }

    @Test fun import_is_not_silently_dropped_behind_another_dialog() {
        file.outputStream().use { Backup.write(backup("匯入甲"), it) }
        compose.runOnIdle { context(root).trainingPreferencesResetDialog({}) {} }
        choose(FileRequest.IMPORT)
        waitForText("請先關閉對話框，再匯入一次。")
        compose.onNodeWithTag("training-prefs-reset-cancel").performClick()
        assertEquals(listOf("原有訓練"), subjects())
    }

    private fun context(root: TrainingRoot) = root.context

    @Test fun numbers_that_cannot_be_exported_are_not_saved() {
        compose.onNodeWithText("⚙").performClick()
        listOf("NaN", "1e999").forEach { compose.onNodeWithTag("training-settings-met").performTextReplacement(it) }
        compose.onNodeWithTag("training-settings-met").performTextReplacement("6")
        compose.waitUntil(5_000) { runBlocking { prefs.met() == 6.0 } }
        compose.onNodeWithTag("training-settings-met").performTextReplacement("NaN")
        compose.waitForIdle()
        assertEquals(6.0, runBlocking { prefs.met() }, 0.0)
    }

    /** 設定已寫入、資料庫卻提交失敗：紀錄與設定都要回到原樣。 */
    @Test fun import_that_cannot_be_applied_keeps_records_and_settings() {
        val failing = object : WorkoutDao by db.workoutDao() {
            override fun restore(backup: Backup, saveSettings: () -> Unit) { saveSettings(); error("提交失敗") }
        }
        val before = SavedSettings(met = 6.0, locations = listOf("公園"))
        runBlocking { prefs.restore(before) }
        compose.setContent {
            root = TrainingRoot(context, compose.scope, TrainingRepository(db.exerciseDao(), failing).apply { workoutsByDate() })
            put(root, MATCH, MATCH)
        }
        file.outputStream().use { Backup.write(backup("匯入甲"), it) }
        choose(FileRequest.IMPORT)
        waitForText("匯入紀錄？")
        compose.onNodeWithTag("backup-import-confirm").performClick()
        waitForText("匯入失敗，原有紀錄沒有變動。")
        compose.onNodeWithText("匯入紀錄？").assertDoesNotExist()
        assertEquals(listOf("原有訓練"), subjects())
        assertEquals(before, runBlocking { prefs.saved() })
    }
}
