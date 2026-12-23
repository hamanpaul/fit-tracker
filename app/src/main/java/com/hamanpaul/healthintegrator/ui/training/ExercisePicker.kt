package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.training.history.ExerciseUsageAgg
import com.hamanpaul.healthintegrator.training.history.UsedExercise
import com.hamanpaul.healthintegrator.training.library.ExercisePickerCatalog
import com.hamanpaul.healthintegrator.training.library.FamilyClassifier
import com.hamanpaul.healthintegrator.training.library.MovementPattern
import com.hamanpaul.healthintegrator.training.library.SuggestedExercises
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.ui.training.components.ExerciseThumb
import com.hamanpaul.healthintegrator.ui.training.components.Orange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class BrowseMode(val label: String) { FAMILY("系"), PATTERN("型態"), HISTORY("歷史") }

private class PickerData(
    val all: List<Exercise> = emptyList(),
    val byFamily: Map<String, List<Exercise>> = emptyMap(),
    val used: List<Pair<UsedExercise, Exercise>> = emptyList(),
    val seedCounts: Map<String, Int> = emptyMap(),
)

/** [libraryRevision] 變動代表動作庫剛寫入完成，需重新載入。 */
@Composable
fun ExercisePicker(
    repo: TrainingRepository, workoutId: Long, unit: WeightUnit,
    onAdd: (Exercise) -> Unit, onDone: () -> Unit, libraryRevision: Int = 0,
) {
    var mode by remember { mutableStateOf(BrowseMode.FAMILY) }
    var query by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var family by remember { mutableStateOf<String?>(null) }
    var pattern by remember { mutableStateOf<MovementPattern?>(null) }
    var localAdds by remember { mutableStateOf(mapOf<String, Int>()) }
    val data by produceState(PickerData(), workoutId, libraryRevision) {
        value = withContext(Dispatchers.IO) {
            val counts = ExerciseUsageAgg.actionCountsByExercise(repo.actionsForWorkout(workoutId))
            PickerData(repo.allExercises(), repo.exercisesByFamily(), repo.usedExercises(unit), counts)
        }
    }
    LaunchedEffect(query, libraryRevision) {
        found = if (query.isBlank()) emptyList() else withContext(Dispatchers.IO) { repo.searchExercises(query) }
    }
    val added = ExerciseUsageAgg.mergedCounts(data.seedCounts, localAdds)
    val sections = remember(family, data) {
        family?.let { f ->
            val recent = data.used.map { it.first.exerciseId }
            ExercisePickerCatalog.sectionsForFamily(f, data.byFamily[f].orEmpty(), recent, SuggestedExercises.BY_FAMILY.getValue(f))
        }.orEmpty()
    }
    val inPattern = remember(pattern, data) {
        pattern?.let { p -> data.all.filter { MovementPattern.classify(it) == p } }.orEmpty()
    }

    fun LazyListScope.rows(prefix: String, exercises: List<Exercise>, subtitle: (Int) -> String? = { null }) {
        items(exercises.size, key = { "$prefix-${exercises[it].id}" }) { i ->
            val exercise = exercises[i]
            ExercisePickRow(exercise, added[exercise.id] ?: 0, subtitle(i)) {
                onAdd(exercise)
                localAdds = localAdds + (exercise.id to (localAdds[exercise.id] ?: 0) + 1)
            }
        }
    }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Chips(BrowseMode.entries, mode, { it.label }) { mode = it }
            Spacer(Modifier.weight(1f))
            TextButton(onDone, Modifier.padding(end = 8.dp)) { Text("完成") }
        }
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 8.dp), label = { Text("搜尋動作") },
        )
        LazyColumn {
            when {
                query.isNotBlank() -> rows("search", found)
                mode == BrowseMode.FAMILY -> FamilyClassifier.ALL.forEach { f ->
                    item {
                        Text("$f 系", Modifier.fillMaxWidth().clickable { family = f.takeIf { family != f } }.padding(12.dp))
                    }
                    if (family == f) sections.forEach { section ->
                        item("family-$f-${section.kind.name}") {
                            Text(section.kind.label, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), Orange)
                        }
                        rows("family-$f", section.exercises)
                    }
                }
                mode == BrowseMode.PATTERN -> {
                    item { Chips(MovementPattern.ALL, pattern, { it.label }) { pattern = it.takeIf { pattern != it } } }
                    rows("pattern", inPattern)
                }
                else -> rows("used", data.used.map { it.second }) { i ->
                    data.used[i].first.let { "${it.lastUsedDate} · ${it.lastSummary}" }
                }
            }
        }
    }
}

@Composable
private fun <T> Chips(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
        options.forEach { FilterChip(selected == it, { onSelect(it) }, { Text(label(it)) }, Modifier.padding(end = 4.dp)) }
    }
}

@Composable
private fun ExercisePickRow(exercise: Exercise, count: Int, subtitle: String?, onAdd: () -> Unit) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        ExerciseThumb(exercise.id, 48.dp)
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(exercise.nameZh)
            Text(exercise.name, color = Orange)
            subtitle?.let { Text(it, color = Orange) }
        }
        TextButton(onAdd) { Text(if (count == 0) "＋" else "+$count") }
    }
}
