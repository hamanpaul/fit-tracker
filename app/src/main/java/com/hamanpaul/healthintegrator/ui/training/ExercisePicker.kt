package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.training.library.FamilyClassifier
import com.hamanpaul.healthintegrator.training.model.Exercise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ExercisePicker(repo: TrainingRepository, onPick: (Exercise) -> Unit) {
    var query by remember { mutableStateOf("") }
    var expandedFamily by remember { mutableStateOf<String?>(null) }
    var familyItems by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var searchItems by remember { mutableStateOf<List<Exercise>>(emptyList()) }

    LaunchedEffect(query) {
        searchItems = if (query.isBlank()) emptyList()
            else withContext(Dispatchers.IO) { repo.searchExercises(query) }
    }
    LaunchedEffect(expandedFamily) {
        val f = expandedFamily ?: return@LaunchedEffect
        familyItems = emptyList() // 切系時先清空，避免閃到上一系的清單
        familyItems = withContext(Dispatchers.IO) { repo.exercisesByFamily(f) }
    }

    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(query, { query = it }, label = { Text("搜尋動作") }, modifier = Modifier.fillMaxWidth())
        LazyColumn {
            if (query.isBlank()) {
                FamilyClassifier.ALL.forEach { family ->
                    item {
                        Text(
                            "$family 系",
                            modifier = Modifier.fillMaxWidth()
                                .clickable { expandedFamily = if (expandedFamily == family) null else family }
                                .padding(12.dp),
                        )
                    }
                    if (expandedFamily == family) {
                        items(familyItems) { ex -> ExercisePickRow(ex) { onPick(ex) } }
                    }
                }
            } else {
                items(searchItems) { ex -> ExercisePickRow(ex) { onPick(ex) } }
            }
        }
    }
}

@Composable
private fun ExercisePickRow(ex: Exercise, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp)) {
        Text(ex.nameZh)
        Text(ex.name, color = Color(0xFFFF9800))
    }
}
