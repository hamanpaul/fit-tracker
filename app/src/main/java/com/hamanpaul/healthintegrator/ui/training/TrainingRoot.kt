package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.hamanpaul.healthintegrator.data.ExerciseSeeder
import com.hamanpaul.healthintegrator.data.TrainingMutationResult
import com.hamanpaul.healthintegrator.data.TrainingMutationResult.Applied
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.WorkoutMetadataUpdate
import com.hamanpaul.healthintegrator.data.db.DatabaseProvider
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.settings.deleteRemovedFeatureSettings
import com.hamanpaul.healthintegrator.training.calendar.localDate
import com.hamanpaul.healthintegrator.training.library.ExerciseLibrary
import com.hamanpaul.healthintegrator.training.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** 寫入結果對應到畫面：只有成功才刷新；失敗一律給通用訊息，不外露例外內容。 */
fun <T> handleTrainingMutationResult(
    result: TrainingMutationResult<T>, onApplied: (T) -> Unit, onFeedback: (String) -> Unit,
) = when (result) {
    is Applied -> onApplied(result.value)
    TrainingMutationResult.NotFound -> onFeedback("找不到項目，請重新開啟後再試。")
    TrainingMutationResult.FinishedWorkout -> onFeedback("此訓練已結束，無法修改動作或組數。")
    is TrainingMutationResult.Failed -> onFeedback("操作失敗，請稍後再試。")
}

/** App 的唯一畫面：上方標題列加目前的內容。[repo] 的月曆要先載入好，第一次繪製就能用。 */
class TrainingRoot(
    context: Context, private val scope: CoroutineScope, private val repo: TrainingRepository,
    private val onScreenChanged: (isHome: Boolean) -> Unit = {},
) : LinearLayout(context) {
    init { orientation = VERTICAL } // 要在加入子容器之前

    private val prefs = TrainingPrefs(context)
    private var unit = WeightUnit.KG
    private var month = YearMonth.now()
    private var entries = repo.workoutsByDate()

    /** 開啟中的訓練；回到月曆就放掉，之後（例如拖曳改日期）才不會再顯示舊資料。 */
    private var detail: SessionDetailScreen? = null

    /** 返回鍵要去的畫面；月曆是 null，交給系統離開 App。 */
    private var back: (() -> Unit)? = null
    private val bar = row(height = 64.dp)
    private val layer = put(FrameLayout(context), MATCH, 0, 1f)
    private val content = layer.put(FrameLayout(context), MATCH, MATCH)

    init {
        isFocusableInTouchMode = true; defaultFocusHighlightEnabled = false // 進入畫面時不讓輸入欄自動取得焦點
        showCalendar()
        scope.launch {
            unit = prefs.weightUnit()
            val reseed = ExerciseLibrary.shouldReseed(ExerciseLibrary.VERSION, prefs.exerciseLibraryVersion())
            io {
                deleteRemovedFeatureSettings(context)
                ExerciseSeeder(context, DatabaseProvider.get(context).exerciseDao()).run { if (reseed) upsertAll() else seedIfEmpty() }
            }
            if (reseed) {
                prefs.setExerciseLibraryVersion(ExerciseLibrary.VERSION)
                repo.onLibraryChanged()
                (content.getChildAt(0) as? ExercisePicker)?.load()
            }
        }
    }

    fun navigateBack(): Boolean = back?.invoke() != null

    private fun show(title: String, back: (() -> Unit)?, build: FrameLayout.() -> Unit) {
        this.back = back
        val keyboard = context.getSystemService(InputMethodManager::class.java)
        if (content.findFocus() is EditText) keyboard.hideSoftInputFromWindow(windowToken, 0)
        content.removeAllViews()
        content.build()
        bar.removeAllViews()
        if (back != null) bar.button("←", onClick = back).margin(left = 4)
        bar.text(title, Type.TITLE, weight = 1f).margin(left = if (back == null) 16 else 4)
        bar.button("⚙", onClick = ::showSettings).margin(right = 4)
        onScreenChanged(back == null)
    }

    private fun showCalendar() {
        detail = null
        show("重訓", null) { put(CalendarHome(context, entries, month, { month = it }, ::showDay, ::moveWorkout), MATCH) }
    }

    private fun showDay(date: LocalDate): Unit = show("$date", ::showCalendar) {
        dayView(date, entries[date].orEmpty(), { showCreate(date) }, ::openWorkout)
    }

    private fun showCreate(date: LocalDate) = show("$date", { showDay(date) }) { createWorkout(date, ::createWorkout) }

    private fun showSettings() {
        if (content.getChildAt(0) is SettingsScreen) return
        show(detail?.workout?.title ?: "重訓", if (detail != null) ::showDetail else ::showCalendar) {
            put(SettingsScreen(context, scope, prefs, unit, { unit = it }), MATCH, MATCH)
        }
    }

    private fun showDetail() {
        val open = detail ?: return
        open.unit = unit
        show(open.workout.title, ::showCalendar) { put(open, MATCH, MATCH) }
        open.reload()
    }

    /** 開啟中訓練的下一層畫面，返回時回到訓練。 */
    private fun showInDetail(build: FrameLayout.(workoutId: Long) -> Unit) {
        val open = detail?.workout ?: return
        show(open.title, ::showDetail) { build(open.id) }
    }

    private fun showPicker() = showInDetail { id ->
        val add = { exercise: Exercise -> mutate({ repo.addAction(id, exercise.id) }) }
        put(ExercisePicker(context, scope, repo, id, unit, add, ::showDetail), MATCH, MATCH)
    }

    private fun showHistory(exercise: Exercise) {
        scope.launch {
            val days = io { repo.exerciseHistory(exercise.id, unit) }
            if (detail?.parent != null) showInDetail { exerciseHistoryScreen(days, exercise) }
        }
    }

    private fun showEditor(actionId: Long, set: WorkoutSet) = showInDetail { id ->
        put(EditValue(context, set.reps, set.weightKg, set.restSeconds, set.fatigue, unit, { reps, kg, rest, fatigue ->
            mutate({ repo.updateSet(id, actionId, set.id, reps, kg, rest, fatigue) }, ::showDetail)
        }, ::showDetail), MATCH, MATCH)
    }

    /** 訊息疊在內容之上，換頁也會留著；要能攔住觸控，否則會點到後面的「結束」。 */
    private fun showSnackbar(message: String) = layer.text(message, Type.BODY_MEDIUM, 0xFFF5EFF7.toInt()).run {
        isClickable = true
        layoutParams = FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply { setMargins(12.dp, 12.dp, 12.dp, 12.dp) }
        background = rounded(0xFF322F35.toInt(), 4)
        elevation = 6.dp.toFloat()
        pad(16, 14)
        postDelayed({ layer.removeView(this) }, 4_000)
        Unit
    }

    private fun consume(result: TrainingMutationResult<*>): Boolean {
        val isDetailShown = detail?.parent != null
        if (result == TrainingMutationResult.FinishedWorkout) {
            detail?.editable = false
            showDetail()
        }
        handleTrainingMutationResult(result, { if (isDetailShown) detail?.reload() }, ::showSnackbar)
        return result is Applied
    }

    private fun mutate(write: () -> TrainingMutationResult<*>, onApplied: suspend () -> Unit = {}) {
        scope.launch { if (consume(io { write() })) onApplied() }
    }

    private suspend fun reloadCalendar() {
        entries = io { repo.workoutsByDate() }
        (content.getChildAt(0) as? CalendarHome)?.entries = entries
    }

    private fun openWorkout(id: Long) {
        scope.launch {
            val workout = io { repo.workoutById(id) }
            if (workout == null) consume(TrainingMutationResult.NotFound) else {
                detail = SessionDetailScreen(
                    context, scope, repo, unit, workout, workout.finishedAt == null, ::consume,
                    onPicker = ::showPicker, onHistory = ::showHistory, onEdit = ::showEditor, onFinished = ::showCalendar,
                ) { deleted ->
                    reloadCalendar()
                    val date = detail?.workout?.localDate(ZoneId.systemDefault()) // 可能剛改過日期
                    if (deleted) detail = null
                    if (deleted && date != null) showDay(date) else showDetail()
                }
                showDetail()
            }
        }
    }

    private fun createWorkout(subject: String, color: WorkoutColor, date: LocalDate) {
        scope.launch {
            val id = io { repo.createWorkout(System.currentTimeMillis(), "$date", subject, color.key) }
            reloadCalendar()
            openWorkout(id)
        }
    }

    private fun moveWorkout(id: Long, date: LocalDate) = mutate({
        repo.workoutById(id)?.let {
            val subject = it.subject ?: it.name ?: ""
            repo.updateWorkoutMetadata(id, WorkoutMetadataUpdate(subject, it.colorLabel ?: "", date.toString()))
        } ?: TrainingMutationResult.NotFound
    }, ::reloadCalendar)
}
