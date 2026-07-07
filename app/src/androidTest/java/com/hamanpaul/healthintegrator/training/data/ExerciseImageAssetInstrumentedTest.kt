package com.hamanpaul.healthintegrator.training.data

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExerciseImageAssetInstrumentedTest {
    @Test fun bundled_thumbnail_decodes_and_fits_256() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val bmp = ctx.assets.open(ExerciseImages.assetPath("Barbell_Squat")).use {
            BitmapFactory.decodeStream(it)
        }
        assertNotNull(bmp)
        assertTrue("縮圖超過 256px: ${bmp.width}x${bmp.height}", bmp.width <= 256 && bmp.height <= 256)
    }
}
