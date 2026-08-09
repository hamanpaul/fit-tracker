package com.hamanpaul.healthintegrator.training.data

/** 專案生成的 873 張離線動作圖示路徑；不提供第三方照片 URL。 */
object ExerciseImages {
    /** 打包圖示（256×256 lossless WebP）在 APK assets 內的相對路徑。 */
    fun assetPath(id: String): String = "exercise_images/$id.webp"

    /** Coil / Compose 可直接載入的 android_asset URI。 */
    fun assetUri(id: String): String = "file:///android_asset/${assetPath(id)}"
}
