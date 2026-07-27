package com.hamanpaul.healthintegrator.ui.training.components

import androidx.compose.ui.graphics.Color
import com.hamanpaul.healthintegrator.training.model.WorkoutColor

object WorkoutColorUi {
    fun color(c: WorkoutColor): Color = when (c) {
        WorkoutColor.RED    -> Color(0xFFE53935)
        WorkoutColor.ORANGE -> Color(0xFFF57C00)
        WorkoutColor.AMBER  -> Color(0xFFFFB300)
        WorkoutColor.YELLOW -> Color(0xFFFDD835)
        WorkoutColor.GREEN  -> Color(0xFF4CAF50)
        WorkoutColor.TEAL   -> Color(0xFF009688)
        WorkoutColor.BLUE   -> Color(0xFF1E88E5)
        WorkoutColor.INDIGO -> Color(0xFF3F51B5)
        WorkoutColor.PURPLE -> Color(0xFF8E24AA)
        WorkoutColor.PINK   -> Color(0xFFEC407A)
    }
}
