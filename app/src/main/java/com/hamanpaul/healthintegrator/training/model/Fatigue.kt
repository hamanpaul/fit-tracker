package com.hamanpaul.healthintegrator.training.model

/** 疲勞度（MOHOT 五級），各級對應 RIR（reps in reserve）。只存本地，不進 garmin-strength。 */
enum class Fatigue(val label: String, val rir: Int) {
    WARMUP("暖身", 4),
    NORMAL("普通", 3),
    RESERVE("保留次數", 2),
    TIRED("疲累", 1),
    SPENT("嫑嫑", 0),
}
