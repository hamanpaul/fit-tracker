package com.hamanpaul.healthintegrator.training.library

/** 動作庫（assets/exercises.json）內容版本。每次改內容（如補翻 nameZh）就 +1。 */
object ExerciseLibrary {
    /** 1 = training-core v2 原始動作庫；2 = issue #16 nameZh 補翻。 */
    const val VERSION = 2

    /** stored（已 seed 進 Room 的版本，prefs 未設定時為 0）落後 current 即需 re-seed（upsert）。 */
    fun shouldReseed(current: Int, stored: Int): Boolean = stored < current
}
