package com.hamanpaul.healthintegrator

import android.app.Activity
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.window.OnBackInvokedCallback
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.db.DatabaseProvider
import com.hamanpaul.healthintegrator.ui.training.FileRequest
import com.hamanpaul.healthintegrator.ui.training.TrainingRoot
import com.hamanpaul.healthintegrator.ui.training.openDialog
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import java.util.concurrent.FutureTask
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val scope = MainScope()
    private lateinit var root: TrainingRoot
    private val backGesture by lazy { OnBackInvokedCallback { root.navigateBack() } }
    private val trimMemory = Runnable { thread { SQLiteDatabase.releaseMemory(); Runtime.getRuntime().gc() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 月曆與視窗同時載入，第一個 frame 就是完整畫面；少畫幾次也少配置幾個全螢幕緩衝區。
        val db = DatabaseProvider.get(this)
        val repo = FutureTask { TrainingRepository(db.exerciseDao(), db.workoutDao()).apply { workoutsByDate() } }
        thread(block = repo::run)
        window.decorView
        root = TrainingRoot(this, scope, repo.get(), ::onScreenChanged) { intent, request ->
            startActivityForResult(intent, request.ordinal)
        }
        setContentView(root)
    }

    /** Android 13 起的返回手勢：不在月曆時才攔截，月曆上由系統播放回桌面的動畫。 */
    private fun onScreenChanged(isHome: Boolean) {
        if (Build.VERSION.SDK_INT < 33) return
        if (isHome) onBackInvokedDispatcher.unregisterOnBackInvokedCallback(backGesture)
        else onBackInvokedDispatcher.registerOnBackInvokedCallback(0, backGesture)
    }

    @Suppress("DEPRECATION") @Deprecated("Android 12 以下的返回鍵")
    override fun onBackPressed() {
        if (!root.navigateBack()) super.onBackPressed()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val file = data?.data
        if (resultCode == RESULT_OK && file != null) root.onFileChosen(FileRequest.entries[requestCode], file)
    }

    /** 手指離開 2 秒後（慣性捲動多半已停），在背景釋放 SQLite 頁面快取，並回收捲動與切頁留下的垃圾。 */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        window.decorView.removeCallbacks(trimMemory)
        window.decorView.postDelayed(trimMemory, 2_000)
        return super.dispatchTouchEvent(event)
    }

    override fun onDestroy() {
        openDialog?.dismiss()
        scope.cancel()
        super.onDestroy()
    }
}
