package com.hamanpaul.healthintegrator

import android.app.Activity
import android.app.Application
import android.app.Instrumentation.ActivityResult
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.hamanpaul.healthintegrator.data.Backup
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.db.DatabaseProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.LocalDate

class MainActivityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val repo = DatabaseProvider.get(ApplicationProvider.getApplicationContext<Context>())
        .run { TrainingRepository(exerciseDao(), workoutDao()) }
    private var id = 0L

    @Before fun createWorkout() { id = repo.createWorkout(System.currentTimeMillis(), LocalDate.now().toString(), "啟動測試") }
    @After fun deleteWorkout() { repo.deleteWorkout(id) }

    private fun texts(view: View): List<String> = when (view) {
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        is TextView -> listOf(view.text.toString())
        else -> emptyList()
    }

    private fun ActivityScenario<MainActivity>.texts(): List<String> {
        instrumentation.waitForIdleSync()
        var found = emptyList<String>()
        onActivity { found = texts(it.window.decorView) }
        return found
    }

    /** 在 onStart（第一次繪製之前）就檢查，事後才補上的標籤不算。 */
    @Test fun calendar_is_complete_before_the_first_frame() {
        var beforeDrawing = emptyList<String>()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val callbacks = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) { beforeDrawing = texts(activity.window.decorView) }
            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        }
        app.registerActivityLifecycleCallbacks(callbacks)
        try {
            ActivityScenario.launch(MainActivity::class.java).use { assertTrue("啟動測試" in beforeDrawing) }
        } finally {
            app.unregisterActivityLifecycleCallbacks(callbacks)
        }
    }

    private fun ActivityScenario<MainActivity>.click(label: String) = onActivity { activity ->
        fun find(view: View): View? = when {
            view is TextView && view.text.toString() == label -> view
            view is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
            else -> null
        }
        find(activity.window.decorView)!!.performClick()
    }

    /** 代替系統檔案選擇器回傳結果，驗證按鈕、request code 與取消的對應。 */
    @Test fun chosen_file_reaches_the_matching_action() {
        val file = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "picked.json").apply { delete() }
        fun answer(action: String, type: String, code: Int) = instrumentation.addMonitor(
            IntentFilter(action, type).apply { addCategory(Intent.CATEGORY_OPENABLE) },
            ActivityResult(code, Intent().setData(Uri.fromFile(file))), true,
        )
        fun ActivityScenario<MainActivity>.waitFor(text: String) {
            repeat(100) { if (texts().any { shown -> text in shown }) return; Thread.sleep(100) }
            throw AssertionError("沒有出現「$text」：${texts()}")
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.click("⚙")
            val cancelled = answer(Intent.ACTION_CREATE_DOCUMENT, "application/json", Activity.RESULT_CANCELED)
            scenario.click("匯出紀錄")
            instrumentation.waitForIdleSync()
            assertEquals(1, cancelled.hits)
            assertTrue("取消後不得寫檔", !file.exists())
            instrumentation.removeMonitor(cancelled)

            val export = answer(Intent.ACTION_CREATE_DOCUMENT, "application/json", Activity.RESULT_OK)
            scenario.click("匯出紀錄")
            scenario.waitFor("已匯出")
            assertTrue(file.inputStream().use(Backup::read).workouts.any { it.id == id })
            instrumentation.removeMonitor(export)

            file.writeText("不是匯出檔")
            val import = answer(Intent.ACTION_OPEN_DOCUMENT, "*/*", Activity.RESULT_OK)
            scenario.click("匯入紀錄")
            scenario.waitFor("無法匯入")
            instrumentation.removeMonitor(import)
        }
        file.delete()
    }

    @Test fun back_key_returns_to_the_calendar() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.click("⚙")
            assertTrue("單位" in scenario.texts())
            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            assertTrue("🔒 鎖定中" in scenario.texts())
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
        }
    }
}
