package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import android.graphics.Color
import android.text.TextUtils
import android.view.DragEvent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.hamanpaul.healthintegrator.training.calendar.CalendarMonth
import com.hamanpaul.healthintegrator.training.calendar.CalendarWorkout
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import java.time.LocalDate
import java.time.YearMonth

/** 第 0 欄是週日（紅），第 6 欄是週六（藍）。 */
private val WEEKEND = mapOf(0 to 0xFFD32F2F.toInt(), 6 to 0xFF1976D2.toInt())

/** 七等分的一週；每格高度為寬度 ÷ 0.85。 */
private class Week(context: Context) : LinearLayout(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = (MeasureSpec.getSize(widthMeasureSpec) / 7 / 0.85f).toInt()
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
    }
}

/** 月曆首頁；解鎖後長按訓練標籤可拖到別天。[month] 或 [entries] 改變時重畫。 */
class CalendarHome(
    context: Context, entries: Map<LocalDate, List<CalendarWorkout>>, month: YearMonth,
    private val onMonth: (YearMonth) -> Unit, private val onDay: (LocalDate) -> Unit,
    private val onMoveWorkout: (Long, LocalDate) -> Unit,
) : LinearLayout(context) {
    var entries = entries
        set(value) { field = value; render() }
    private var month = month
        set(value) { field = value; onMonth(value); render() }
    private var dragEnabled = false
        set(value) { field = value; render() }

    init {
        orientation = VERTICAL
        render()
    }

    private fun render() {
        removeAllViews()
        pad(if (dragEnabled) 4 else 12, if (dragEnabled) 4 else 12)
        background = if (dragEnabled) rounded(0xFFE8F5E9.toInt(), 8) else null
        row {
            button("<") { this@CalendarHome.month = month.minusMonths(1) }
            text("%04d/%02d".format(month.year, month.monthValue), Type.TITLE, weight = 1f).gravity = Gravity.CENTER
            button(if (dragEnabled) "🔓 拖曳開" else "🔒 鎖定中") { dragEnabled = !dragEnabled }
            button(">") { this@CalendarHome.month = month.plusMonths(1) }
        }
        row {
            "日一二三四五六".forEachIndexed { i, label ->
                text("$label", color = WEEKEND[i] ?: Color.GRAY, weight = 1f).gravity = Gravity.CENTER
            }
        }
        CalendarMonth.weeks(month).forEach { days ->
            val week = put(Week(context), MATCH)
            days.forEachIndexed { i, date -> if (date == null) week.column(weight = 1f) else week.day(date, WEEKEND[i]) }
        }
    }

    private fun ViewGroup.day(date: LocalDate, tint: Int?) = column(height = MATCH, weight = 1f) {
        pad(2, 2)
        clipToPadding = false
        onTap { onDay(date) }
        column(height = MATCH) {
            if (date == LocalDate.now()) background = rounded(0xFFFFF9C4.toInt(), 4)
            text("${date.dayOfMonth}", Type.LABEL_SMALL, tint ?: ON_SURFACE)
            entries[date].orEmpty().take(3).forEach { workout -> label(workout) { onDay(date) } }
        }
        setOnDragListener { _, event ->
            val dragged = event.localState as? CalendarWorkout
            if (event.action == DragEvent.ACTION_DROP && dragged != null && dragged.date != date) onMoveWorkout(dragged.id, date)
            dragged != null
        }
    }

    private fun ViewGroup.label(workout: CalendarWorkout, onTap: () -> Unit) {
        val fill = workout.color.argb
        val color = if (Color.luminance(fill) > 0.5f) Color.BLACK else Color.WHITE
        text(workout.subject, Type.CHIP, color, MATCH).apply {
            margin(top = 2)
            background = rounded(fill, 2)
            gravity = Gravity.CENTER
            pad(2, 1)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            if (dragEnabled) {
                setOnClickListener { onTap() }
                setOnLongClickListener { startDragAndDrop(null, View.DragShadowBuilder(it), workout, 0) }
            }
        }
    }
}

fun ViewGroup.dayView(date: LocalDate, workouts: List<CalendarWorkout>, onCreate: () -> Unit, onOpen: (Long) -> Unit) {
    column(height = MATCH) {
        pad(12, 12)
        text(date.toString(), Type.TITLE)
        if (workouts.isEmpty()) {
            text("這天還沒有訓練，按 ＋ 新增").apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(MATCH, MATCH)
            }
        } else scroll {
            workouts.forEach { workout ->
                row {
                    onTap { onOpen(workout.id) }
                    pad(12, 12)
                    put(View(context), 8.dp, 8.dp).background = rounded(workout.color.argb, 4)
                    text(workout.subject).margin(left = 8)
                }
            }
        }
    }
    text("＋", color = 0xFF21005D.toInt()).apply {
        layoutParams = FrameLayout.LayoutParams(56.dp, 56.dp, Gravity.BOTTOM or Gravity.END)
        margin(right = 16, bottom = 16)
        gravity = Gravity.CENTER
        elevation = 6.dp.toFloat()
        onTap(rounded(0xFFEADDFF.toInt(), 16), rounded(Color.WHITE, 16), onCreate)
    }
}

fun ViewGroup.createWorkout(date: LocalDate, onCreate: (subject: String, WorkoutColor, LocalDate) -> Unit) = column {
    var subject = ""
    var color = WorkoutColor.DEFAULT
    pad(16, 16)
    field("名稱 (例: 腿/Squat)") { subject = it }
    text("顏色").margin(top = 12)
    val swatches = row { margin(top = 8) }
    fun paint() {
        swatches.removeAllViews()
        WorkoutColor.entries.forEach { choice ->
            swatches.put(FrameLayout(context), 28.dp, 28.dp).apply {
                pad(2, 2)
                contentDescription = choice.key
                setOnClickListener { color = choice; paint() }
                put(View(context), MATCH, MATCH).background = rounded(choice.argb, 4).apply {
                    if (choice == color) setStroke(2.dp, Color.BLACK)
                }
            }
        }
    }
    paint()
    text("日期：$date").margin(top = 12, bottom = 16)
    lateinit var create: View
    create = button("建立", filled = true, width = MATCH) {
        if (create.isEnabled) onCreate(subject.ifBlank { date.toString() }, color, date)
        create.isEnabled = false
    }
}
