package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.hamanpaul.healthintegrator.MainActivity
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.rules.ExternalResource
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** 以標籤或文字找 View 並送出真正的觸控事件；方法名稱沿用 Compose 測試，讓斷言維持原樣。 */
class ViewRule : ExternalResource() {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var activity: ActivityScenario<MainActivity>
    lateinit var content: FrameLayout
        private set
    val scope = MainScope()

    override fun before() { activity = ActivityScenario.launch(MainActivity::class.java) }

    override fun after() {
        onMain { scope.cancel() }
        activity.close()
    }

    fun setContent(build: FrameLayout.() -> Unit) {
        activity.onActivity {
            content = FrameLayout(it)
            it.setContentView(content)
            content.build()
        }
        waitForIdle()
    }

    fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    fun <T> runOnIdle(block: () -> T): T = onMain(block).also { waitForIdle() }

    /** 等主執行緒閒置，而且下一個 frame 已排版完成。 */
    fun waitForIdle() {
        val frame = CountDownLatch(1)
        instrumentation.runOnMainSync {
            Choreographer.getInstance().postFrameCallback { Handler(Looper.getMainLooper()).post(frame::countDown) }
        }
        assertTrue("主執行緒 5 秒內沒有畫出下一個 frame", frame.await(5, TimeUnit.SECONDS))
        instrumentation.waitForIdleSync()
    }

    fun waitUntil(timeoutMillis: Long, condition: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + timeoutMillis
        while (!condition()) {
            if (SystemClock.uptimeMillis() > end) throw AssertionError("等了 $timeoutMillis ms 仍未成立")
            Thread.sleep(20)
        }
    }

    fun onNodeWithTag(tag: String) = Node("tag=$tag") { it.tag == tag }
    fun onAllNodesWithTag(tag: String) = onNodeWithTag(tag)
    fun onNodeWithText(text: String) = Node("text=$text") {
        it is TextView && (it.text.toString() == text || it is EditText && it.hint?.toString() == text)
    }
    fun onAllNodesWithText(text: String) = onNodeWithText(text)

    /** 經由系統輸入長按 [view] 再拖動，因為拖放由系統處理。 */
    fun dragByFinger(view: View, dx: Int, dy: Int) {
        waitForIdle()
        val at = IntArray(2).also(view::getLocationOnScreen)
        val x = at[0] + view.width / 2f
        val y = at[1] + view.height / 2f
        val start = SystemClock.uptimeMillis()
        fun send(action: Int, step: Int) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x + dx * step / 10f, y + dy * step / 10f, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            instrumentation.uiAutomation.injectInputEvent(event, true)
        }
        send(MotionEvent.ACTION_DOWN, 0)
        Thread.sleep(1_000)
        for (step in 1..10) { send(MotionEvent.ACTION_MOVE, step); Thread.sleep(20) }
        send(MotionEvent.ACTION_UP, 10)
        Thread.sleep(500)
        waitForIdle()
    }

    inner class Node(private val name: String, private val match: (View) -> Boolean) {
        /** 所有視窗（含對話框）中看得到的符合項目。 */
        fun fetchSemanticsNodes(): List<View> {
            waitForIdle()
            return onMain(::find)
        }

        private fun find(): List<View> {
            fun walk(view: View): List<View> = when {
                view.visibility != View.VISIBLE -> emptyList()
                view is ViewGroup -> listOf(view) + (0 until view.childCount).flatMap { walk(view.getChildAt(it)) }
                else -> listOf(view)
            }
            return WindowInspector.getGlobalWindowViews().flatMap(::walk).filter(match)
        }

        private fun List<View>.one(): View = also { assertEquals("$name 的數量", 1, it.size) }.single()

        val view: View get() = fetchSemanticsNodes().one()
        val text: String get() = (view as TextView).text.toString()

        fun assertExists() = apply { view }
        fun assertDoesNotExist() = assertEquals("$name 的數量", 0, fetchSemanticsNodes().size)
        fun assertIsEnabled() = apply { assertTrue("$name 應可用", view.isEnabled) }
        fun assertIsNotEnabled() = apply { assertFalse("$name 應停用", view.isEnabled) }
        fun assertTextEquals(expected: String) = assertEquals(expected, text)
        fun assertIsScrollable() = assertTrue(view is ScrollView)
        fun assertHasNoClickAction() = assertFalse(view.isClickable)

        fun performScrollTo() = apply {
            view.let { v -> onMain { v.requestRectangleOnScreen(Rect(0, 0, v.width, v.height), true) } }
            waitForIdle()
        }

        /** 對視窗根部送出按下與放開，命中判定與停用狀態都和手指點擊相同。 */
        fun performClick() = apply {
            waitForIdle()
            onMain {
                val target = find().one() // 與送出觸控在同一次執行，中間不會被重畫換掉
                val at = IntArray(2).also(target::getLocationInWindow)
                val x = at[0] + target.width / 2f
                val y = at[1] + target.height / 2f
                val now = SystemClock.uptimeMillis()
                listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
                    MotionEvent.obtain(now, now + action * 20L, action, x, y, 0).run {
                        target.rootView.dispatchTouchEvent(this)
                        recycle()
                    }
                }
            }
            waitForIdle()
        }

        fun performTextInput(text: String) = edit { append(text) }
        fun performTextReplacement(text: String) = edit { setText(text) }
        fun performTextClearance() = edit { setText("") }

        private fun edit(change: EditText.() -> Unit) {
            val field = assertIsEnabled().view as EditText
            onMain { field.change() }
            waitForIdle()
        }
    }
}

