package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toOffset
import com.hamanpaul.healthintegrator.training.calendar.CalendarMonth
import com.hamanpaul.healthintegrator.training.calendar.CalendarWorkout
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import com.hamanpaul.healthintegrator.ui.training.components.WorkoutColorUi
import java.time.LocalDate
import java.time.YearMonth

/** 第 0 欄是週日（紅），第 6 欄是週六（藍）。 */
private val WEEKEND = mapOf(0 to Color(0xFFD32F2F), 6 to Color(0xFF1976D2))

@Composable
fun CalendarHome(
    entries: Map<LocalDate, List<CalendarWorkout>>,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    onDay: (LocalDate) -> Unit,
    onMoveWorkout: (Long, LocalDate) -> Unit,
) {
    val cells = remember(month) { mutableMapOf<LocalDate, LayoutCoordinates>() }
    var dragEnabled by remember { mutableStateOf(false) }

    Column(
        if (dragEnabled) Modifier.background(Color(0xFFE8F5E9), RoundedCornerShape(8.dp)).padding(4.dp)
        else Modifier.padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ onMonth(month.minusMonths(1)) }) { Text("<") }
            Text(
                "%04d/%02d".format(month.year, month.monthValue),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            TextButton({ dragEnabled = !dragEnabled }) { Text(if (dragEnabled) "🔓 拖曳開" else "🔒 鎖定中") }
            TextButton({ onMonth(month.plusMonths(1)) }) { Text(">") }
        }
        Row {
            "日一二三四五六".forEachIndexed { i, label ->
                Text("$label", Modifier.weight(1f), WEEKEND[i] ?: Color.Gray, textAlign = TextAlign.Center)
            }
        }
        CalendarMonth.weeks(month).forEach { week ->
            Row {
                week.forEachIndexed { i, date ->
                    Box(Modifier.weight(1f).aspectRatio(0.85f)) {
                        if (date != null) DayCell(date, WEEKEND[i], cells, onDay) {
                            entries[date].orEmpty().take(3).forEach { workout ->
                                WorkoutChip(workout, dragEnabled) { point ->
                                    cells.entries.firstOrNull { (_, c) -> c.isAttached && point in c.boundsInWindow() }
                                        ?.key?.takeIf { it != date }?.let { onMoveWorkout(workout.id, it) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    tint: Color?,
    cells: MutableMap<LocalDate, LayoutCoordinates>,
    onDay: (LocalDate) -> Unit,
    workouts: @Composable () -> Unit,
) {
    val background = if (date == LocalDate.now()) Color(0xFFFFF9C4) else Color.Transparent
    Column(
        Modifier.fillMaxSize().clickable { onDay(date) }.padding(2.dp).background(background, RoundedCornerShape(4.dp))
            .onGloballyPositioned { cells[date] = it },
    ) {
        Text("${date.dayOfMonth}", style = MaterialTheme.typography.labelSmall, color = tint ?: Color.Unspecified)
        workouts()
    }
}

/** 月曆格內的訓練標籤；開啟拖曳後長按可拖到別天，放開時回報標籤中心的視窗座標（已含拖曳位移）。 */
@Composable
private fun WorkoutChip(workout: CalendarWorkout, dragEnabled: Boolean, onDrop: (Offset) -> Unit) {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val background = WorkoutColorUi.color(workout.color)
    val drag = if (!dragEnabled) Modifier else Modifier.pointerInput(workout) {
        detectDragGesturesAfterLongPress(
            onDragStart = { dragging = true; offset = Offset.Zero },
            onDrag = { change, amount -> change.consume(); offset += amount },
            onDragEnd = {
                coordinates?.takeIf { it.isAttached }?.let { onDrop(it.localToWindow(it.size.center.toOffset())) }
                dragging = false
            },
            onDragCancel = { dragging = false },
        )
    }
    Text(
        workout.subject,
        Modifier
            .fillMaxWidth()
            .padding(top = 2.dp)
            .then(if (!dragging) Modifier else Modifier.graphicsLayer {
                translationX = offset.x
                translationY = offset.y
                alpha = 0.8f
                shadowElevation = 4.dp.toPx()
            })
            .background(background, RoundedCornerShape(2.dp))
            .onGloballyPositioned { coordinates = it }
            .then(drag)
            .padding(horizontal = 2.dp, vertical = 1.dp),
        color = if (background.luminance() > 0.5f) Color.Black else Color.White,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun DayView(date: LocalDate, workouts: List<CalendarWorkout>, onCreate: () -> Unit, onOpen: (Long) -> Unit) {
    Scaffold(floatingActionButton = { FloatingActionButton(onCreate) { Text("＋") } }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(12.dp)) {
            Text(date.toString(), style = MaterialTheme.typography.titleLarge)
            if (workouts.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { Text("這天還沒有訓練，按 ＋ 新增") }
            }
            LazyColumn {
                items(workouts) { workout ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(workout.id) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(8.dp).background(WorkoutColorUi.color(workout.color), CircleShape))
                        Text(workout.subject, Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun CreateWorkout(date: LocalDate, onCreate: (subject: String, WorkoutColor, LocalDate) -> Unit) {
    var subject by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(WorkoutColor.DEFAULT) }
    var submitted by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(4.dp)

    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        OutlinedTextField(
            subject, { subject = it }, Modifier.fillMaxWidth(), label = { Text("名稱 (例: 腿/Squat)") },
        )
        Text("顏色", Modifier.padding(top = 12.dp))
        Row(Modifier.padding(top = 8.dp)) {
            WorkoutColor.entries.forEach { choice ->
                val border = if (choice == color) Color.Black else Color.Transparent
                Box(
                    Modifier.size(28.dp).padding(2.dp).background(WorkoutColorUi.color(choice), shape)
                        .border(2.dp, border, shape).clickable { color = choice },
                )
            }
        }
        Text("日期：$date", Modifier.padding(top = 12.dp, bottom = 16.dp))
        Button({
            if (!submitted) onCreate(subject.ifBlank { date.toString() }, color, date)
            submitted = true
        }, Modifier.fillMaxWidth(), enabled = !submitted) { Text("建立") }
    }
}
