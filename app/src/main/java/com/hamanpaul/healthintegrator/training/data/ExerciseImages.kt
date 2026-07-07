package com.hamanpaul.healthintegrator.training.data

/**
 * 動作示範圖路徑推導。free-exercise-db 873 筆的 images 欄位 100% 為
 * `<id>/0.jpg`、`<id>/1.jpg`，故 asset 路徑與線上 URL 皆可由動作 id 推導，
 * 不需 DB 欄位、不需改 exercises.json。
 */
object ExerciseImages {
    /** 打包縮圖（256px WebP）在 APK assets 內的相對路徑。 */
    fun assetPath(id: String): String = "exercise_images/$id.webp"

    /** Coil / Compose 可直接載入的 android_asset URI。 */
    fun assetUri(id: String): String = "file:///android_asset/${assetPath(id)}"

    /** 上游 dataset 釘選 commit：與打包縮圖同一審核版本；不追 main，避免上游變動悄悄替換圖片。 */
    const val DATASET_REV = "b0eed061e1c832b3ed815fbaa4b45b3cdc14df49"

    /** 線上全尺寸原圖 URL（index 0 = 起始姿勢、1 = 結束姿勢），釘選 DATASET_REV。 */
    fun remoteUrl(id: String, index: Int): String =
        "https://raw.githubusercontent.com/yuhonas/free-exercise-db/$DATASET_REV/exercises/$id/$index.jpg"
}
