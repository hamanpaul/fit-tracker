package com.hamanpaul.healthintegrator.ui.training.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.compose.rememberAsyncImagePainter
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.training.data.ExerciseImages
import com.hamanpaul.healthintegrator.training.model.Exercise

private val Orange = Color(0xFFFF9800)

/** 打包縮圖（assets 內 256px WebP）；缺圖 fallback 為占位圖示。 */
@Composable
fun ExerciseThumb(exerciseId: String, size: Dp, modifier: Modifier = Modifier) {
    SubcomposeAsyncImage(
        model = ExerciseImages.assetUri(exerciseId),
        contentDescription = "動作示範圖",
        contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(RoundedCornerShape(6.dp)),
        error = {
            Box(
                Modifier.fillMaxSize().background(Color(0x1F888888)),
                contentAlignment = Alignment.Center,
            ) { Text("🏋") }
        },
    )
}

/**
 * 全螢幕示範圖 dialog。預設（線上示範圖關閉）只顯示打包縮圖，不對外連線；
 * 使用者於設定開啟「線上高解析示範圖」後，才以 Coil 載全尺寸 0.jpg / 1.jpg
 * （URL 釘選 ExerciseImages.DATASET_REV，placeholder / 離線 error fallback 皆為打包縮圖）。
 * 下方列 instructions 步驟。
 */
@Composable
fun ExerciseImageDialog(exercise: Exercise, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val online by produceState(initialValue = false, ctx) { value = TrainingPrefs(ctx).onlineFullImages() }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            ) {
                Text(exercise.nameZh, style = MaterialTheme.typography.titleLarge)
                Text(exercise.name, color = Orange)
                if (online) {
                    listOf(0, 1).forEach { idx ->
                        val thumb = rememberAsyncImagePainter(ExerciseImages.assetUri(exercise.id))
                        AsyncImage(
                            model = ExerciseImages.remoteUrl(exercise.id, idx),
                            contentDescription = "示範圖 ${idx + 1}",
                            contentScale = ContentScale.Fit,
                            placeholder = thumb,
                            error = thumb, // 離線時 fallback 打包縮圖
                            modifier = Modifier.fillMaxWidth().height(240.dp).padding(vertical = 4.dp),
                        )
                    }
                } else {
                    AsyncImage(
                        model = ExerciseImages.assetUri(exercise.id),
                        contentDescription = "示範圖（內建縮圖）",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(240.dp).padding(vertical = 4.dp),
                    )
                    Text(
                        "目前僅顯示內建縮圖。要看高解析示範圖（將連線 GitHub 載入），請至設定開啟「線上高解析示範圖」。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                exercise.instructions.forEachIndexed { i, line ->
                    Text("${i + 1}. $line", Modifier.padding(vertical = 2.dp))
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("關閉") }
            }
        }
    }
}
