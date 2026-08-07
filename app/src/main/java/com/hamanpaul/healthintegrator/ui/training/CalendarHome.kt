package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.training.calendar.CalendarMapping
import com.hamanpaul.healthintegrator.training.calendar.CalendarMonth
import com.hamanpaul.healthintegrator.training.calendar.CalendarWorkout
import com.hamanpaul.healthintegrator.ui.training.components.WorkoutColorUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@Composable
fun CalendarHome(
    repo: TrainingRepository,
    month: YearMonth,
    refreshRevision: Int,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDay: (LocalDate) -> Unit,
    onMoveWorkout: (Long, LocalDate) -> Unit,
) {
    var entries by remember { mutableStateOf<Map<LocalDate, List<CalendarWorkout>>>(emptyMap()) }
    val dateCoordinates = remember { mutableMapOf<LocalDate, LayoutCoordinates>() }
    var draggingWorkout by remember { mutableStateOf<CalendarWorkout?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragEnabled by remember { mutableStateOf(false) }

    LaunchedEffect(month, refreshRevision) {
        val cw = withContext(Dispatchers.IO) {
            CalendarMapping.toCalendarWorkouts(repo.recentWorkouts(), ZoneId.systemDefault())
        }
        entries = CalendarMonth.entriesByDate(cw)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .let {
                if (dragEnabled) {
                    it.background(Color(0xFFE8F5E9), RoundedCornerShape(8.dp)).padding(4.dp)
                } else it.padding(12.dp)
            }
    ) {
        // Month nav row
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onPrevMonth) { Text("<") }
            Text(
                "%04d/%02d".format(month.year, month.monthValue),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = { dragEnabled = !dragEnabled }) {
                Text(if (dragEnabled) "🔓 拖曳開" else "🔒 鎖定中")
            }
            TextButton(onClick = onNextMonth) { Text(">") }
        }
        // Weekday header: Sunday-first
        Row(Modifier.fillMaxWidth()) {
            listOf("日", "一", "二", "三", "四", "五", "六").forEachIndexed { index, label ->
                val color = when (index) {
                    0 -> Color(0xFFD32F2F) // Sunday: Red
                    6 -> Color(0xFF1976D2) // Saturday: Blue
                    else -> Color.Gray
                }
                Text(
                    label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = color,
                )
            }
        }
        // Calendar grid
        CalendarMonth.weeks(month).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    val isToday = date == LocalDate.now()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.85f)
                            .clickable(enabled = date != null) { date?.let(onDay) }
                            .padding(2.dp)
                            .let {
                                if (isToday) {
                                    it.background(Color(0xFFFFF9C4), RoundedCornerShape(4.dp))
                                } else it
                            }
                            .let {
                                if (date != null) {
                                    it.onGloballyPositioned { coords ->
                                        dateCoordinates[date] = coords
                                    }
                                } else it
                            },
                    ) {
                        if (date != null) {
                            Column {
                                val textColor = when (date.dayOfWeek) {
                                    DayOfWeek.SUNDAY -> Color(0xFFD32F2F)
                                    DayOfWeek.SATURDAY -> Color(0xFF1976D2)
                                    else -> Color.Unspecified
                                }
                                Text(
                                    "${date.dayOfMonth}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor,
                                )
                                entries[date].orEmpty().take(3).forEach { entry ->
                                    var textCoords: LayoutCoordinates? = null
                                    val isDragging = draggingWorkout?.id == entry.id
                                    val bgColor = WorkoutColorUi.color(entry.color)
                                    val fgColor = if (bgColor.luminance() > 0.5f) Color.Black else Color.White
                                    Text(
                                        text = entry.subject,
                                        color = fgColor,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 2.dp)
                                            .let {
                                                if (isDragging) {
                                                    it.graphicsLayer {
                                                        translationX = dragOffset.x
                                                        translationY = dragOffset.y
                                                        alpha = 0.8f
                                                        shadowElevation = 4.dp.toPx()
                                                    }
                                                } else it
                                            }
                                            .background(
                                                bgColor,
                                                RoundedCornerShape(2.dp),
                                            )
                                            .onGloballyPositioned { coords ->
                                                textCoords = coords
                                            }
                                            .let {
                                                if (dragEnabled) {
                                                    it.pointerInput(entry) {
                                                        detectDragGesturesAfterLongPress(
                                                            onDragStart = {
                                                                draggingWorkout = entry
                                                                dragOffset = Offset.Zero
                                                            },
                                                            onDrag = { change, dragAmount ->
                                                                change.consume()
                                                                dragOffset += dragAmount
                                                            },
                                                            onDragEnd = {
                                                                val currentCoords = textCoords
                                                                if (currentCoords != null && currentCoords.isAttached) {
                                                                    val touchPoint = currentCoords.localToWindow(dragOffset)
                                                                    var targetDate: LocalDate? = null
                                                                    for ((d, coords) in dateCoordinates) {
                                                                        if (coords.isAttached && coords.boundsInWindow().contains(touchPoint)) {
                                                                            targetDate = d
                                                                            break
                                                                        }
                                                                    }
                                                                    if (targetDate != null && targetDate != entry.date) {
                                                                        onMoveWorkout(entry.id, targetDate)
                                                                    }
                                                                }
                                                                draggingWorkout = null
                                                            },
                                                            onDragCancel = {
                                                                draggingWorkout = null
                                                            }
                                                        )
                                                    }
                                                } else it
                                            }
                                            .padding(horizontal = 2.dp, vertical = 1.dp),
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
