package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.TextView
import com.hamanpaul.healthintegrator.data.TrainingMutationResult
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.training.calc.Tonnage
import com.hamanpaul.healthintegrator.training.calendar.localDate
import com.hamanpaul.healthintegrator.training.history.DayHistory
import com.hamanpaul.healthintegrator.training.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.ZoneId

/** 單筆訓練。改變 [unit]、[workout]、[editable] 後要呼叫 [reload]。 */
class SessionDetailScreen(
    context: Context, private val scope: CoroutineScope, private val repo: TrainingRepository,
    var unit: WeightUnit, var workout: Workout, var editable: Boolean,
    private val onMutationResult: (TrainingMutationResult<*>) -> Boolean,
    private val onPicker: () -> Unit = {},
    private val onHistory: (Exercise) -> Unit = {},
    private val onEdit: (actionId: Long, WorkoutSet) -> Unit = { _, _ -> },
    private val onFinished: () -> Unit = {},
    private val onWorkoutChanged: suspend (deleted: Boolean) -> Unit = {},
) : LinearLayout(context) {
    init { orientation = VERTICAL; pad(12, 12) } // 要在加入子容器之前

    private var actions = emptyList<WorkoutExercise>()
    private var exercises = emptyMap<String, Exercise>()
    private var expanded: Long? = null
    private var busy = false
    private var savingOrder = false
    private var shown: List<Any?>? = null
    private val header = column()
    private val cards = scroll()
    private val footer = row()

    fun reload() {
        render()
        scope.launch {
            val saved = io { repo.actionsForWorkout(workout.id) }
            val byId = io { repo.exercisesById() }
            exercises = byId
            if (!savingOrder) actions = saved // 排序寫入中時，畫面上的順序才是最新的
            render()
            io { repo.usedExercises(unit) } // 先備好 picker 的歷史清單，下一步通常就是加動作
        }
    }

    /** 同一時間只執行一個寫入，避免連點重複加組或重複結束。 */
    private fun once(write: suspend () -> TrainingMutationResult<*>, onApplied: suspend () -> Unit = {}) {
        if (busy) return
        busy = true
        scope.launch {
            val applied = onMutationResult(io(write))
            busy = false
            if (applied) onApplied()
        }
    }

    /** 上下移動一位，頭尾相接；畫面先動，寫入失敗再還原。連點時依序寫入，最後存的一定是畫面上的順序。 */
    private fun move(from: Int, step: Int) {
        actions = actions.toMutableList().apply { add((from + step).mod(size), removeAt(from)) }
            .mapIndexed { i, action -> action.copy(actionIndex = i) } // 與寫入後重讀的內容相同，就不必重建
        render()
        if (savingOrder) return
        savingOrder = true
        scope.launch {
            var result: TrainingMutationResult<*>
            do {
                val order = actions.map { it.id }
                result = io { repo.reorderActions(workout.id, order) }
            } while (actions.map { it.id } != order)
            savingOrder = false
            if (!onMutationResult(result)) reload()
        }
    }

    /** 對話框確認後寫入，寫完才關閉。 */
    private fun OnceDialog.submit(write: () -> TrainingMutationResult<*>, onApplied: suspend () -> Unit = {}) {
        scope.launch {
            val result = io { write() }
            dismiss()
            if (onMutationResult(result)) onApplied()
        }
    }

    private fun confirmDelete(target: TrainingDeleteTarget, write: () -> TrainingMutationResult<*>) {
        context.trainingDeleteDialog(target, {}) { submit(write) }
    }

    private fun editWorkout() {
        val date = workout.localDate(ZoneId.systemDefault()).toString()
        context.workoutMetadataDialog(workout.title, WorkoutColor.fromKey(workout.colorLabel), date, {}) { update ->
            submit({ repo.updateWorkoutMetadata(workout.id, update) }) {
                val (subject, color, day) = update
                workout = workout.copy(name = subject, subject = subject, colorLabel = color, scheduledDate = day)
                onWorkoutChanged(false)
            }
        }
    }

    /** 內容沒變就不重建，避免打斷正在按的按鈕。 */
    private fun render() {
        val state = listOf(actions, exercises, unit, workout, editable, expanded)
        if (state == shown) return
        shown = state
        listOf(header, cards, footer).forEach { it.removeAllViews() }
        header.row {
            text(workout.title, Type.TITLE, weight = 1f)
            button("編輯", "workout-edit") { editWorkout() }
            button("刪除", "workout-delete") {
                context.workoutDeleteDialog({}) { submit({ repo.deleteWorkout(workout.id) }) { onWorkoutChanged(true) } }
            }
        }
        header.row {
            margin(top = 8, bottom = 8)
            stat("動作數", "${actions.size}")
            stat("訓練量KG", formatNumber(WeightUnit.KG.displayFromKg(Tonnage.session(actions.flatMap { it.sets }))))
        }
        val movable = editable && actions.size > 1
        actions.forEachIndexed { index, action ->
            val exercise = exercises[action.exerciseId] ?: unknownExercise(action.exerciseId)
            cards.exerciseCard(
                exercise, action.sets, unit, expanded == action.id,
                onToggle = { expanded = action.id.takeIf { expanded != it }; render() },
                editable = editable,
                onAddSet = { once({ repo.addNextSet(workout.id, action.id, action.exerciseId) }) },
                onDeleteAction = { confirmDelete(TrainingDeleteTarget.ACTION) { repo.deleteAction(workout.id, action.id) } },
                onHistory = { onHistory(exercise) },
                actionId = action.id,
                onMoveUp = { move(index, -1) }.takeIf { movable }, onMoveDown = { move(index, 1) }.takeIf { movable },
            ) {
                action.sets.forEach { set ->
                    trainingSetRow(set, unit, editable, onEdit = { onEdit(action.id, set) }) {
                        confirmDelete(TrainingDeleteTarget.SET) { repo.deleteSet(workout.id, action.id, set.id) }
                    }
                }
            }
        }
        if (editable) footer.run {
            button("＋ 動作", filled = true, weight = 1f) { onPicker() }
            button("結束", filled = true, weight = 1f) {
                once({ repo.finishWorkout(workout.id, System.currentTimeMillis()) }, onFinished)
            }.margin(left = 8)
        } else {
            footer.text(if (workout.finishedAt != null) "訓練已結束" else "訓練已在其他流程結束", Type.BODY_SMALL)
        }
    }

    private fun ViewGroup.stat(label: String, value: String) = column(weight = 1f) {
        gravity = Gravity.CENTER_HORIZONTAL
        text(value, color = ORANGE)
        text(label)
    }
}

fun ViewGroup.exerciseHistoryScreen(days: List<DayHistory>, exercise: Exercise) = column(height = MATCH) {
    pad(16, 16)
    text(exercise.nameZh, Type.TITLE)
    text(exercise.name, color = ORANGE)
    text("參數回顧")
    list({ days.size }) { i, old ->
        val row = old as LinearLayout? ?: LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            pad(vertical = 6)
            text("")
            text("", color = ORANGE)
        }
        row.apply {
            (getChildAt(0) as TextView).text = days[i].date.toString()
            (getChildAt(1) as TextView).text = days[i].summary
        }
    }
}
