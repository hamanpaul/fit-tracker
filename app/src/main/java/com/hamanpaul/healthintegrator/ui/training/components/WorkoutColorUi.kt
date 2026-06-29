package com.hamanpaul.healthintegrator.ui.training.components

import androidx.compose.ui.graphics.Color
import com.hamanpaul.healthintegrator.training.model.WorkoutColor

object WorkoutColorUi {
    fun color(c: WorkoutColor): Color = when (c) {
        WorkoutColor.YELLOW -> Color(0xFFFFC107)
        WorkoutColor.PINK   -> Color(0xFFEC407A)
        WorkoutColor.RED    -> Color(0xFFE53935)
        WorkoutColor.GREEN  -> Color(0xFF66BB6A)
        WorkoutColor.TEAL   -> Color(0xFF26A69A)
        WorkoutColor.INDIGO -> Color(0xFF3F51B5)
    }
}
