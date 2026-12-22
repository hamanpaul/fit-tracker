package com.hamanpaul.healthintegrator.ui.training.components

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.training.calc.SetSummary
import com.hamanpaul.healthintegrator.training.data.ExerciseImages
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.Fatigue
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext

val Orange = Color(0xFFFF9800)

object WorkoutColorUi {
    fun color(c: WorkoutColor): Color = when (c) {
        WorkoutColor.RED -> Color(0xFFE53935)
        WorkoutColor.ORANGE -> Color(0xFFF57C00)
        WorkoutColor.AMBER -> Color(0xFFFFB300)
        WorkoutColor.YELLOW -> Color(0xFFFDD835)
        WorkoutColor.GREEN -> Color(0xFF4CAF50)
        WorkoutColor.TEAL -> Color(0xFF009688)
        WorkoutColor.BLUE -> Color(0xFF1E88E5)
        WorkoutColor.INDIGO -> Color(0xFF3F51B5)
        WorkoutColor.PURPLE -> Color(0xFF8E24AA)
        WorkoutColor.PINK -> Color(0xFFEC407A)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FatigueChips(selected: Fatigue?, onSelect: (Fatigue?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Fatigue.entries.forEach { f ->
            FilterChip(selected == f, { onSelect(if (selected == f) null else f) }, { Text(f.label) })
        }
    }
}

@Composable
private fun TagButton(label: String, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick, Modifier.testTag(tag), enabled) { Text(label) }
}

/** MOHOT 動作卡：中文名 + 英文副標 + 摘要，可展開顯示 set 表；長按下移一位。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExerciseCard(
    exercise: Exercise,
    sets: List<WorkoutSet>,
    unit: WeightUnit,
    expanded: Boolean,
    onToggle: () -> Unit,
    editable: Boolean,
    onAddSet: () -> Unit,
    onDeleteAction: () -> Unit,
    onHistory: () -> Unit,
    actionId: Long = 0L,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    setRows: @Composable () -> Unit,
) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(onLongClick = if (editable) ({ onMoveDown?.invoke() }) else null, onClick = onToggle)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(exercise.nameZh)
                Text(exercise.name, color = Orange)
                Text(SetSummary.line(sets, unit), color = Orange)
            }
            if (editable) {
                TagButton("▲", "action-move-up-$actionId", onMoveUp != null) { onMoveUp?.invoke() }
                TagButton("▼", "action-move-down-$actionId", onMoveDown != null) { onMoveDown?.invoke() }
                TagButton("刪除", "action-delete-header", onClick = onDeleteAction)
            }
        }
        if (expanded) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                SetColumns("#", "reps", unit.label, "休息", "疲勞度")
                setRows()
                ExerciseActionControls(editable, onAddSet, onDeleteAction, onHistory)
            }
        }
    }
}

/** set 表的一列：第一欄（組序）半寬，其餘等寬。 */
@Composable
fun SetColumns(vararg cells: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        cells.forEachIndexed { i, cell -> Text(cell, Modifier.weight(if (i == 0) 0.5f else 1f)) }
    }
}

@Composable
fun ExerciseActionControls(
    editable: Boolean,
    onAddSet: () -> Unit,
    onDeleteAction: () -> Unit,
    onHistory: () -> Unit,
) {
    Row {
        if (editable) {
            TagButton("＋ 加組", "training-action-add-set", onClick = onAddSet)
            TagButton("刪除動作", "training-action-delete", onClick = onDeleteAction)
        }
        TextButton(onHistory) { Text("參數回顧") }
    }
}

private const val SOURCE_PX = 256
private val thumbnails = LruCache<Pair<String, Int>, ImageBitmap>(32)

/** 一次最多解兩張：快速捲動時，排隊中的圖會隨畫面離開而取消，不會全部解碼。 */
@OptIn(ExperimentalCoroutinesApi::class)
private val decoder = Dispatchers.IO.limitedParallelism(2)

/** 直接解碼成顯示尺寸（圖示是單色，每像素 2 bytes 就夠），再移到 GPU，不留 CPU 端副本。 */
private fun decode(assets: AssetManager, id: String, px: Int): ImageBitmap? = runCatching {
    val options = BitmapFactory.Options().apply {
        inDensity = SOURCE_PX
        inTargetDensity = px
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    val decoded = assets.open(ExerciseImages.assetPath(id)).use { BitmapFactory.decodeStream(it, null, options) }!!
    val onGpu = decoded.copy(Bitmap.Config.HARDWARE, false)?.also { decoded.recycle() }
    (onGpu ?: decoded).asImageBitmap()
}.getOrNull()

/** 專案生成的離線動作圖示；缺圖時顯示占位圖示。 */
@Composable
fun ExerciseThumb(exerciseId: String, size: Dp, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val key = exerciseId to with(LocalDensity.current) { size.roundToPx() }
    var image by remember(key) { mutableStateOf(thumbnails.get(key)) }
    var missing by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) {
        if (image == null) {
            image = withContext(decoder) { decode(assets, key.first, key.second) }
                ?.also { thumbnails.put(key, it) }
            missing = image == null
        }
    }
    Box(modifier.size(size).clip(RoundedCornerShape(6.dp))) {
        image?.let { Image(it, "動作圖示", Modifier.fillMaxSize()) }
        if (missing) Box(Modifier.fillMaxSize().background(Color(0x1F888888)), Alignment.Center) { Text("🏋") }
    }
}
