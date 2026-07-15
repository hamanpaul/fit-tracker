package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.training.history.ExerciseUsageAgg
import com.hamanpaul.healthintegrator.training.history.UsedExercise
import com.hamanpaul.healthintegrator.training.library.ExercisePickerCatalog
import com.hamanpaul.healthintegrator.training.library.FamilyClassifier
import com.hamanpaul.healthintegrator.training.library.MovementPattern
import com.hamanpaul.healthintegrator.training.library.SuggestedExercises
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.ui.training.components.ExerciseThumb
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

private enum class BrowseMode { FAMILY, PATTERN, HISTORY }

@Composable
fun ExercisePicker(
    repo: TrainingRepository,
    workoutId: Long,
    unit: WeightUnit,
    onAdd: (Exercise) -> Unit,
    onDone: () -> Unit,
) {
    var browseMode by remember { mutableStateOf(BrowseMode.FAMILY) }
    var query by remember { mutableStateOf("") }
    var expandedFamily by remember { mutableStateOf<String?>(null) }
    var familyItems by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var searchItems by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var allExercises by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var selectedPattern by remember { mutableStateOf<MovementPattern?>(null) }
    var seedCounts by remember { mutableStateOf(mapOf<String, Int>()) }
    var localAdds by remember { mutableStateOf(mapOf<String, Int>()) }
    // 顯示值 = seed + 本地增量；兩者分開存，遲到的 seed 不會覆寫使用者點擊。
    val addedCount = ExerciseUsageAgg.mergedCounts(seedCounts, localAdds)
    var usedItems by remember { mutableStateOf<List<Pair<UsedExercise, Exercise>>>(emptyList()) }

    LaunchedEffect(query) {
        val normalized = query.trim()
        searchItems = if (normalized.isEmpty()) emptyList()
        else withContext(Dispatchers.IO) { repo.searchExercises(normalized) }
    }
    LaunchedEffect(expandedFamily) {
        val f = expandedFamily ?: return@LaunchedEffect
        familyItems = emptyList()
        familyItems = withContext(Dispatchers.IO) { repo.exercisesByFamily(f) }
    }
    LaunchedEffect(Unit) {
        allExercises = withContext(Dispatchers.IO) { repo.allExercises() }
    }
    LaunchedEffect(workoutId) {
        seedCounts = withContext(Dispatchers.IO) {
            ExerciseUsageAgg.actionCountsByExercise(repo.actionsForWorkout(workoutId))
        }
        usedItems = withContext(Dispatchers.IO) {
            val usages = ExerciseUsageAgg.recentFirst(repo.finishedSets(), unit, ZoneId.systemDefault())
            val byId = repo.exercisesByIds(usages.map { it.exerciseId }).associateBy { it.id }
            usages.mapNotNull { u -> byId[u.exerciseId]?.let { ex -> u to ex } }
        }
    }

    val familySections = remember(expandedFamily, familyItems, usedItems) {
        val family = expandedFamily
        if (family == null) {
            emptyList()
        } else {
            ExercisePickerCatalog.sectionsForFamily(
                family = family,
                exercises = familyItems,
                recentExerciseIds = usedItems.map { it.first.exerciseId },
                suggestedExerciseIds = SuggestedExercises.BY_FAMILY.getValue(family),
            )
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrowseMode.entries.forEach { mode ->
                val label = when (mode) {
                    BrowseMode.FAMILY -> "系"
                    BrowseMode.PATTERN -> "型態"
                    BrowseMode.HISTORY -> "歷史"
                }
                FilterChip(
                    selected = browseMode == mode,
                    onClick = { browseMode = mode },
                    label = { Text(label) },
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDone) { Text("完成") }
        }

        OutlinedTextField(
            query, { query = it },
            label = { Text("搜尋動作") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        )

        LazyColumn {
            if (query.isNotBlank()) {
                items(searchItems, key = { "search-${it.id}" }) { ex ->
                    ExercisePickRow(ex, addedCount[ex.id] ?: 0) {
                        onAdd(ex)
                        localAdds = localAdds + (ex.id to ((localAdds[ex.id] ?: 0) + 1))
                    }
                }
            } else {
                when (browseMode) {
                    BrowseMode.FAMILY -> {
                        FamilyClassifier.ALL.forEach { family ->
                            item {
                                Text(
                                    "$family 系",
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable {
                                            expandedFamily = if (expandedFamily == family) null else family
                                        }
                                        .padding(12.dp),
                                )
                            }
                            if (expandedFamily == family) {
                                familySections.forEach { section ->
                                    item(key = "family-$family-${section.kind.name}") {
                                        Text(
                                            section.kind.label,
                                            color = Color(0xFFFF9800),
                                            modifier = Modifier.fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 6.dp),
                                        )
                                    }
                                    items(section.exercises, key = { "family-$family-${it.id}" }) { ex ->
                                        ExercisePickRow(ex, addedCount[ex.id] ?: 0) {
                                            onAdd(ex)
                                            localAdds = localAdds +
                                                (ex.id to ((localAdds[ex.id] ?: 0) + 1))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BrowseMode.PATTERN -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MovementPattern.ALL.forEach { pattern ->
                                    FilterChip(
                                        selected = selectedPattern == pattern,
                                        onClick = {
                                            selectedPattern = if (selectedPattern == pattern) null else pattern
                                        },
                                        label = { Text(pattern.label) },
                                        modifier = Modifier.padding(end = 4.dp),
                                    )
                                }
                            }
                        }
                        val filtered = selectedPattern?.let { p ->
                            allExercises.filter { MovementPattern.classify(it) == p }
                        } ?: emptyList()
                        items(filtered, key = { "pattern-${it.id}" }) { ex ->
                            ExercisePickRow(ex, addedCount[ex.id] ?: 0) {
                                onAdd(ex)
                                localAdds = localAdds + (ex.id to ((localAdds[ex.id] ?: 0) + 1))
                            }
                        }
                    }

                    BrowseMode.HISTORY -> {
                        items(usedItems, key = { it.first.exerciseId }) { (usage, ex) ->
                            ExercisePickRow(
                                ex,
                                addedCount[ex.id] ?: 0,
                                subtitle = "${usage.lastUsedDate} · ${usage.lastSummary}",
                            ) {
                                onAdd(ex)
                                localAdds = localAdds + (ex.id to ((localAdds[ex.id] ?: 0) + 1))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExercisePickRow(ex: Exercise, count: Int, subtitle: String? = null, onAdd: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExerciseThumb(ex.id, 48.dp)
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(ex.nameZh)
            Text(ex.name, color = Color(0xFFFF9800))
            if (subtitle != null) Text(subtitle, color = Color(0xFFFF9800))
        }
        TextButton(onClick = onAdd) {
            Text(if (count == 0) "＋" else "+$count")
        }
    }
}
