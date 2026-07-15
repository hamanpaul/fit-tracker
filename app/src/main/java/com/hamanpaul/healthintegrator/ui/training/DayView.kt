package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.training.calendar.CalendarMapping
import com.hamanpaul.healthintegrator.training.calendar.CalendarWorkout
import com.hamanpaul.healthintegrator.ui.training.components.WorkoutColorUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun DayView(
    repo: TrainingRepository,
    date: LocalDate,
    refreshRevision: Int,
    onCreate: (LocalDate) -> Unit,
    onOpen: (Long) -> Unit,
) {
    var workouts by remember { mutableStateOf<List<CalendarWorkout>>(emptyList()) }
    LaunchedEffect(date, refreshRevision) {
        workouts = withContext(Dispatchers.IO) {
            CalendarMapping.toCalendarWorkouts(repo.recentWorkouts(), ZoneId.systemDefault())
                .filter { it.date == date }
        }
    }
    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { onCreate(date) }) { Text("＋") }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(12.dp)) {
            Text(date.toString(), style = MaterialTheme.typography.titleLarge)
            if (workouts.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("這天還沒有訓練，按 ＋ 新增")
                }
            } else {
                LazyColumn(Modifier.weight(1f)) {
                    items(workouts) { cw ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(cw.id) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .background(WorkoutColorUi.color(cw.color), CircleShape),
                            )
                            Text(cw.subject, Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
    }
}
