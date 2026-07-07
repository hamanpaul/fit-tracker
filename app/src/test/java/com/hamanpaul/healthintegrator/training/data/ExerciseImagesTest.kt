package com.hamanpaul.healthintegrator.training.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseImagesTest {
    @Test fun asset_path_is_webp_under_exercise_images() {
        assertEquals("exercise_images/3_4_Sit-Up.webp", ExerciseImages.assetPath("3_4_Sit-Up"))
    }

    @Test fun asset_uri_uses_android_asset_scheme() {
        assertEquals(
            "file:///android_asset/exercise_images/Barbell_Squat.webp",
            ExerciseImages.assetUri("Barbell_Squat"),
        )
    }

    @Test fun remote_url_points_to_free_exercise_db_raw() {
        assertEquals(
            "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/Barbell_Squat/0.jpg",
            ExerciseImages.remoteUrl("Barbell_Squat", 0),
        )
        assertEquals(
            "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/Barbell_Squat/1.jpg",
            ExerciseImages.remoteUrl("Barbell_Squat", 1),
        )
    }
}
