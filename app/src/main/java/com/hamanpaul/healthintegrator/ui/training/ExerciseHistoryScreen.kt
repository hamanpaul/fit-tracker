package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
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
import com.hamanpaul.healthintegrator.training.history.DayHistory
import com.hamanpaul.healthintegrator.training.history.ExerciseHistoryAgg
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

private val Orange = Color(0xFFFF9800)

@Composable
fun ExerciseHistoryScreen(repo: TrainingRepository, unit: WeightUnit, exercise: Exercise) {
    var days by remember { mutableStateOf<List<DayHistory>>(emptyList()) }
    LaunchedEffect(exercise.id) {
        val sets = withContext(Dispatchers.IO) { repo.exerciseHistory(exercise.id) }
        days = ExerciseHistoryAgg.byDate(sets, unit, ZoneId.systemDefault())
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(exercise.nameZh, style = MaterialTheme.typography.titleLarge)
        Text(exercise.name, color = Orange)
        Text("參數回顧")
        LazyColumn {
            items(days) { d ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(d.date.toString())
                    Text(d.summary, color = Orange)
                }
            }
        }
    }
}
