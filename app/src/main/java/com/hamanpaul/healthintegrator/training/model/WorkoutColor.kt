package com.hamanpaul.healthintegrator.training.model

enum class WorkoutColor(val key: String) {
    RED("RED"),
    ORANGE("ORANGE"),
    AMBER("AMBER"),
    YELLOW("YELLOW"),
    GREEN("GREEN"),
    TEAL("TEAL"),
    BLUE("BLUE"),
    INDIGO("INDIGO"),
    PURPLE("PURPLE"),
    PINK("PINK");

    companion object {
        val DEFAULT = YELLOW
        fun fromKey(key: String?): WorkoutColor = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
