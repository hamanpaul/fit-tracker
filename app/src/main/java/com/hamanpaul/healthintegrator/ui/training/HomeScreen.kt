package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Scaffold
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
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Orange = Color(0xFFFF9800)
private fun fmt(d: Double): String = if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()

@Composable
fun HomeScreen(repo: TrainingRepository, unit: WeightUnit, onNew: () -> Unit, onOpen: (Long) -> Unit) {
    var rows by remember { mutableStateOf<List<Triple<Long, String, Double>>>(emptyList()) }
    LaunchedEffect(Unit) {
        rows = withContext(Dispatchers.IO) {
            repo.recentWorkouts().map { Triple(it.id, it.name ?: "(未命名)", repo.sessionTonnage(it.id)) }
        }
    }
    Scaffold(floatingActionButton = { FloatingActionButton(onClick = onNew) { Text("＋") } }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad)) {
            items(rows) { row ->
                Column(Modifier.fillMaxWidth().clickable { onOpen(row.first) }.padding(12.dp)) {
                    Text(row.second)
                    Text("訓練量 ${fmt(row.third)} kg", color = Orange)
                }
            }
        }
    }
}
