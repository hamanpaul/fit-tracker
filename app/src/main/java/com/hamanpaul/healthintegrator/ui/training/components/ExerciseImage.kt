package com.hamanpaul.healthintegrator.ui.training.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.hamanpaul.healthintegrator.training.data.ExerciseImages

/** 專案生成的離線動作圖示（assets 內 256×256 WebP）；缺圖 fallback 為占位圖示。 */
@Composable
fun ExerciseThumb(exerciseId: String, size: Dp, modifier: Modifier = Modifier) {
    SubcomposeAsyncImage(
        model = ExerciseImages.assetUri(exerciseId),
        contentDescription = "動作圖示",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size).clip(RoundedCornerShape(6.dp)),
        error = {
            Box(
                Modifier.fillMaxSize().background(Color(0x1F888888)),
                contentAlignment = Alignment.Center,
            ) { Text("🏋") }
        },
    )
}
