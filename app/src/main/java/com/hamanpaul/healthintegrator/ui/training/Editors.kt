package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.hamanpaul.healthintegrator.data.Backup
import com.hamanpaul.healthintegrator.data.WorkoutMetadataUpdate
import com.hamanpaul.healthintegrator.training.input.SetValueDraft
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import com.hamanpaul.healthintegrator.training.session.Locations
import java.time.LocalDate

/** 單組數值編輯：直接輸入與 +/- 共用同一份文字草稿。重量以顯示單位編輯，[onConfirm] 收到 kg。 */
class EditValue(
    context: Context, initialReps: Int, initialWeightKg: Double, initialRest: Int?, initialFatigue: Fatigue?, unit: WeightUnit,
    onConfirm: (reps: Int, weightKg: Double, rest: Int?, fatigue: Fatigue?) -> Unit,
    onCancel: () -> Unit,
) : LinearLayout(context) {
    private var draft = SetValueDraft.fromInitial(initialReps, initialWeightKg, initialRest, unit)
        set(value) { field = value; updates.forEach { it() } }
    var unit = unit
        set(value) { val old = field; field = value; draft = draft.reexpressWeight(from = old, to = value) }

    /** 把目前草稿顯示到畫面上的各個步驟。 */
    private val updates = mutableListOf<() -> Unit>()

    init {
        orientation = VERTICAL
        var fatigue = initialFatigue
        scroll("edit-value-scroll") {
            pad(16, 16)
            val whole = "請輸入非負整數"
            input({ "次數 reps" }, "reps", whole, { repsText }, { repsError }, { copy(repsText = it) }) { stepReps(it) }
            input({ "重量 (${this@EditValue.unit.label})" }, "weight", "請輸入非負小數",
                { weightText }, { weightError }, { copy(weightText = it) }) { stepWeight(it.toDouble()) }
            input({ "休息 (秒)" }, "rest", whole, { restText }, { restError }, { copy(restText = it) }) { stepRest(it * 5) }
            fatigueChips(fatigue) { fatigue = it }
            val confirm = button("確定", "edit-value-confirm", filled = true, width = MATCH) {
                draft.confirmed(this@EditValue.unit)?.let { onConfirm(it.reps, it.weightKg, it.restSeconds, fatigue) }
            }
            confirm.margin(top = 16)
            updates += { confirm.isEnabled = draft.isValid }
            button("取消", "edit-value-cancel", width = MATCH, onClick = onCancel)
        }
        updates.forEach { it() }
    }

    private fun ViewGroup.input(
        label: () -> String, tag: String, message: String, value: SetValueDraft.() -> String,
        invalid: SetValueDraft.() -> Boolean, typed: SetValueDraft.(String) -> SetValueDraft, step: SetValueDraft.(Int) -> SetValueDraft,
    ) = row {
        margin(bottom = 8)
        val name = text("", weight = 1f)
        button("−", "edit-value-$tag-decrement") { draft = draft.step(-1) }
        column(112.dp) {
            val input = field(null, draft.value(), "edit-value-$tag", DECIMAL) { draft = draft.typed(it) }
            val error = text(message, Type.LABEL_SMALL, ERROR)
            updates += {
                name.text = label()
                input.value = draft.value()
                input.isError = draft.invalid()
                error.visibility = if (draft.invalid()) View.VISIBLE else View.GONE
            }
        }
        button("＋", "edit-value-$tag-increment") { draft = draft.step(1) }
    }
}

/** 疲勞度單選，再點一次取消。 */
fun ViewGroup.fatigueChips(selected: Fatigue?, onSelect: (Fatigue?) -> Unit) {
    val chips = column()
    fun render(current: Fatigue?) {
        chips.removeAllViews()
        Fatigue.entries.chunked(3).forEach { line ->
            chips.row {
                line.forEach { f ->
                    chip(f.label, current == f, 1f) { f.takeIf { current != f }.let { onSelect(it); render(it) } }
                }
            }
        }
    }
    render(selected)
}

private fun ViewGroup.message(text: String) = text(text, Type.BODY_MEDIUM, ON_SURFACE_VARIANT)

fun Context.workoutDeleteDialog(onDismiss: () -> Unit, onConfirm: OnceDialog.() -> Unit) =
    OnceDialog(this, "刪除整筆訓練？", "workout-delete", "確認刪除", onDismiss, onConfirm) {
        message("刪除只影響本機；先前已匯出的 SMB/Garmin 資料不會被召回。")
    }

enum class TrainingDeleteTarget(val label: String) { ACTION("動作"), SET("組數") }

fun Context.trainingDeleteDialog(target: TrainingDeleteTarget, onDismiss: () -> Unit, onConfirm: OnceDialog.() -> Unit) =
    OnceDialog(this, "刪除${target.label}？", "training-delete", "確認刪除", onDismiss, onConfirm) {
        message("確認後會從這筆訓練刪除${target.label}。")
    }

fun Context.trainingPreferencesResetDialog(onDismiss: () -> Unit, onConfirm: OnceDialog.() -> Unit) =
    OnceDialog(this, "重設訓練偏好？", "training-prefs-reset", "確認重設", onDismiss, onConfirm) {
        message("單位、體重、MET 與地點會恢復預設值；動作資料庫版本不受影響。")
    }

fun Context.importDialog(backup: Backup, current: Int, onConfirm: OnceDialog.() -> Unit) =
    OnceDialog(this, "匯入紀錄？", "backup-import", "取代並匯入", {}, onConfirm) {
        message(
            "檔案內有 ${backup.workouts.size} 次訓練、${backup.sets.size} 組。" +
                "手機上現有的 $current 次訓練與設定會全部被取代，無法復原。",
        )
    }

fun Context.workoutMetadataDialog(
    initialSubject: String, initialColor: WorkoutColor, initialScheduledDate: String,
    onDismiss: () -> Unit, onConfirm: OnceDialog.(WorkoutMetadataUpdate) -> Unit,
): OnceDialog {
    var update = WorkoutMetadataUpdate(initialSubject.trim(), initialColor.key, initialScheduledDate)
    return OnceDialog(this, "編輯訓練", "workout-metadata", "儲存", onDismiss, { onConfirm(update) }) { dialog ->
        lateinit var date: Field
        fun change(changed: WorkoutMetadataUpdate) {
            update = changed
            val validDate = runCatching { "${LocalDate.parse(changed.scheduledDate)}" == changed.scheduledDate }.getOrDefault(false)
            date.isError = changed.scheduledDate.isNotEmpty() && !validDate
            dialog.valid = changed.subject.isNotEmpty() && validDate
        }
        field("主旨", initialSubject, "workout-metadata-subject") { change(update.copy(subject = it.trim())) }
        date = field("日期 (YYYY-MM-DD)", initialScheduledDate, "workout-metadata-date") {
            change(update.copy(scheduledDate = it.trim()))
        }
        date.margin(top = 8, bottom = 8)
        val colors = column()
        fun paint() {
            colors.removeAllViews()
            WorkoutColor.entries.chunked(3).forEach { line ->
                colors.row {
                    line.forEach { choice ->
                        chip(choice.key, update.colorLabel == choice.key, 1f, "workout-metadata-color-${choice.key}") {
                            if (colors.isEnabled) change(update.copy(colorLabel = choice.key))
                            paint()
                        }
                    }
                }
            }
        }
        paint()
        change(update)
    }
}

fun Context.locationRenameDialog(
    locations: List<String>, location: String, onDismiss: () -> Unit, onConfirm: OnceDialog.(List<String>) -> Unit,
): OnceDialog {
    var updated = locations
    return OnceDialog(this, "重新命名地點", "location-rename", "儲存", onDismiss, { onConfirm(updated) }) { dialog ->
        dialog.valid = false
        field("地點名稱", location, "location-rename-value") {
            updated = Locations.rename(locations, location, it)
            dialog.valid = updated != locations
        }
    }
}
