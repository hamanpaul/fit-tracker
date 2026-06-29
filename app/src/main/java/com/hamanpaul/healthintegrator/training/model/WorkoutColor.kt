package com.hamanpaul.healthintegrator.training.model

enum class WorkoutColor(val key: String) {
    YELLOW("YELLOW"), PINK("PINK"), RED("RED"), GREEN("GREEN"), TEAL("TEAL"), INDIGO("INDIGO");

    companion object {
        val DEFAULT = YELLOW
        fun fromKey(key: String?): WorkoutColor = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
