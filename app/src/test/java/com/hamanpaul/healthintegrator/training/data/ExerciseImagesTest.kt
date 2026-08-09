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

    @Test fun asset_uri_is_local_and_never_addresses_the_network() {
        val uri = ExerciseImages.assetUri("Barbell_Squat")
        org.junit.Assert.assertTrue(uri.startsWith("file:///android_asset/"))
        org.junit.Assert.assertFalse(uri.contains("://raw.githubusercontent.com"))
        org.junit.Assert.assertFalse(uri.startsWith("http://") || uri.startsWith("https://"))
    }
}
