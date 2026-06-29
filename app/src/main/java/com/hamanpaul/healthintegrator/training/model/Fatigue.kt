package com.hamanpaul.healthintegrator.training.model

/** MoHot RPE 強度量表（6 段）。只存本地，不進 garmin-strength。rir 為粗略對應（未匯出）。 */
enum class Fatigue(val label: String, val rir: Int) {
    WARM_UP("Warm-Up", 5),
    EASY("1–3 Easy", 4),
    MODERATE("4–6 Moderate", 3),
    HARD("7–8 Hard", 2),
    VERY_HARD("9 Very Hard", 1),
    MAXIMAL("10 Maximal", 0),
}
