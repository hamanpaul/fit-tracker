package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import com.hamanpaul.healthintegrator.ui.training.components.WorkoutColorUi
import java.time.LocalDate

@Composable
fun CreateWorkout(
    date: LocalDate,
    onCreate: (subject: String, color: WorkoutColor, date: LocalDate) -> Unit,
) {
    var subject by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(WorkoutColor.DEFAULT) }

    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        OutlinedTextField(
            value = subject,
            onValueChange = { subject = it },
            label = { Text("名稱 (例: 腿/Squat)") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Text("顏色")
        Row(Modifier.padding(top = 8.dp)) {
            WorkoutColor.entries.forEach { wc ->
                val selected = wc == color
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .padding(2.dp)
                        .background(WorkoutColorUi.color(wc), RoundedCornerShape(4.dp))
                        .then(
                            if (selected) Modifier.border(2.dp, Color.Black, RoundedCornerShape(4.dp))
                            else Modifier
                        )
                        .clickable { color = wc },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("日期：$date")
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { onCreate(subject.ifBlank { date.toString() }, color, date) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("建立")
        }
    }
}
