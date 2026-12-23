package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.training.history.ExerciseUsageAgg
import com.hamanpaul.healthintegrator.training.history.UsedExercise
import com.hamanpaul.healthintegrator.training.library.ExercisePickerCatalog
import com.hamanpaul.healthintegrator.training.library.FamilyClassifier
import com.hamanpaul.healthintegrator.training.library.MovementPattern
import com.hamanpaul.healthintegrator.training.library.SuggestedExercises
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private enum class BrowseMode(val label: String) { FAMILY("系"), PATTERN("型態"), HISTORY("歷史") }

/** 清單的一列：回傳要顯示的 View，參數是可重用的舊列。 */
private typealias Row = (old: View?) -> View

/** 挑選動作：依系、型態或歷史瀏覽，或直接搜尋全庫。動作庫剛寫入完成時呼叫 [load] 重新載入。 */
class ExercisePicker(
    context: Context, private val scope: CoroutineScope, private val repo: TrainingRepository,
    private val workoutId: Long, private val unit: WeightUnit, private val onAdd: (Exercise) -> Unit, onDone: () -> Unit,
) : LinearLayout(context) {
    private var mode = BrowseMode.FAMILY
    private var query = ""
    private var family: String? = null
    private var pattern: MovementPattern? = null
    private val added = mutableMapOf<String, Int>()

    private var exercises = emptyList<Exercise>()
    private var used = emptyList<Pair<UsedExercise, Exercise>>()
    private var searching: Job? = null
    private var items = emptyList<Row>()

    private lateinit var modes: LinearLayout
    private val rows: BaseAdapter

    init {
        orientation = VERTICAL
        row {
            modes = row(weight = 1f) { pad(8, 4) }
            button("完成", onClick = onDone).margin(right = 8)
        }
        field("搜尋動作") { query = it; refresh() }.margin(left = 8, right = 8)
        rows = list({ items.size }) { i, old -> items[i](old) }
        refresh()
        scope.launch {
            val saved = io { repo.actionsForWorkout(workoutId) }
            ExerciseUsageAgg.actionCountsByExercise(saved).forEach { (id, count) -> added.merge(id, count, Int::plus) }
            load()
        }
    }

    fun load() {
        scope.launch {
            val all = io { repo.allExercises() }
            used = io { repo.usedExercises(unit) }
            exercises = all
            refresh()
        }
    }

    private fun refresh() {
        modes.removeAllViews()
        BrowseMode.entries.forEach { m -> modes.chip(m.label, mode == m) { mode = m; refresh() } }
        searching?.cancel()
        if (query.isBlank()) return show(browse())
        searching = scope.launch { show(io { repo.searchExercises(query) }.map { pick(it) }) }
    }

    private fun show(found: List<Row>) {
        items = found
        rows.notifyDataSetChanged()
    }

    private fun pick(exercise: Exercise, subtitle: String? = null): Row =
        { old -> (old as? PickRow ?: PickRow()).apply { bind(exercise, subtitle) } }

    private fun header(build: FrameLayout.() -> Unit): Row = { FrameLayout(context).apply(build) }

    private fun browse(): List<Row> = when (mode) {
        BrowseMode.FAMILY -> FamilyClassifier.ALL.flatMap { f ->
            val title = header {
                text("$f 系", width = MATCH).apply {
                    onTap { family = f.takeIf { family != it }; refresh() }
                    pad(12, 12)
                }
            }
            val sections = if (family != f) emptyList() else ExercisePickerCatalog.sectionsForFamily(
                f, exercises, used.map { it.first.exerciseId }, SuggestedExercises.BY_FAMILY.getValue(f),
            )
            listOf(title) + sections.flatMap { section ->
                listOf(header { text(section.kind.label, color = ORANGE).pad(20, 6) }) + section.exercises.map { pick(it) }
            }
        }
        BrowseMode.PATTERN -> {
            val patterns = header {
                row {
                    pad(8, 4)
                    MovementPattern.ALL.forEach { p -> chip(p.label, pattern == p) { pattern = p.takeIf { pattern != p }; refresh() } }
                }
            }
            listOf(patterns) + exercises.filter { MovementPattern.classify(it) == pattern }.map { pick(it) }
        }
        BrowseMode.HISTORY -> used.map { (last, exercise) -> pick(exercise, "${last.lastUsedDate} · ${last.lastSummary}") }
    }

    private inner class PickRow : LinearLayout(context) {
        private val thumb = put(ExerciseThumb(context, scope), 48.dp, 48.dp)
        private val texts = column(weight = 1f) { margin(left = 8) }
        private val nameZh = texts.text("")
        private val name = texts.text("", color = ORANGE)
        private val subtitle = texts.text("", color = ORANGE)
        private lateinit var exercise: Exercise
        private val add = button("") {
            added.merge(exercise.id, 1, Int::plus)
            count()
            onAdd(exercise)
        }

        init {
            gravity = Gravity.CENTER_VERTICAL
            pad(12, 4)
        }

        fun bind(exercise: Exercise, note: String?) {
            this.exercise = exercise
            thumb.load(exercise.id)
            nameZh.text = exercise.nameZh
            name.text = exercise.name
            subtitle.text = note
            subtitle.visibility = if (note == null) GONE else VISIBLE
            count()
        }

        private fun count() { add.text = added[exercise.id]?.let { "+$it" } ?: "＋" }
    }
}
