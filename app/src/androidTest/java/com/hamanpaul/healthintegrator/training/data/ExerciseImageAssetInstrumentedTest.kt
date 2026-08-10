package com.hamanpaul.healthintegrator.training.data

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.max
import kotlin.math.min

@RunWith(AndroidJUnit4::class)
class ExerciseImageAssetInstrumentedTest {
    @Test fun all_bundled_logos_decode_and_satisfy_monochrome_pixel_contract() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val exercises = ctx.assets.open("exercises.json").bufferedReader().use { JSONArray(it.readText()) }
        assertEquals(873, exercises.length())

        repeat(exercises.length()) { index ->
            val id = exercises.getJSONObject(index).getString("id")
            val bitmap = ctx.assets.open(ExerciseImages.assetPath(id)).use { BitmapFactory.decodeStream(it) }
            assertTrue("$id 無法解碼", bitmap != null)
            requireNotNull(bitmap)
            assertEquals("$id width", 256, bitmap.width)
            assertEquals("$id height", 256, bitmap.height)

            var sampled = 0
            var colored = 0
            var foreground = 0
            var deepBlack = 0
            for (y in 0 until bitmap.height step 4) {
                for (x in 0 until bitmap.width step 4) {
                    val pixel = bitmap.getPixel(x, y)
                    val red = pixel shr 16 and 0xff
                    val green = pixel shr 8 and 0xff
                    val blue = pixel and 0xff
                    val high = max(red, max(green, blue))
                    val low = min(red, min(green, blue))
                    val luminance = (red + green + blue) / 3
                    sampled += 1
                    if (high - low > 12) colored += 1
                    if (luminance < 220) foreground += 1
                    if (luminance < 80) deepBlack += 1
                }
            }
            val coloredRatio = colored.toDouble() / sampled
            val foregroundRatio = foreground.toDouble() / sampled
            assertTrue("$id 非單色: $coloredRatio", coloredRatio <= 0.01)
            assertTrue("$id 前景過少: $foregroundRatio", foregroundRatio >= 0.035)
            assertTrue("$id 前景過多: $foregroundRatio", foregroundRatio <= 0.72)
            assertTrue("$id 黑色主體不足", deepBlack >= foreground * 0.35)

            val corner = 12
            val cornerPoints = listOf(
                0 to 0,
                bitmap.width - corner to 0,
                0 to bitmap.height - corner,
                bitmap.width - corner to bitmap.height - corner,
            )
            cornerPoints.forEach { (left, top) ->
                var total = 0L
                repeat(corner) { dy ->
                    repeat(corner) { dx ->
                        val pixel = bitmap.getPixel(left + dx, top + dy)
                        total += (pixel shr 16 and 0xff) + (pixel shr 8 and 0xff) + (pixel and 0xff)
                    }
                }
                val average = total.toDouble() / (corner * corner * 3)
                assertTrue("$id 角落不乾淨: $average", average >= 245.0)
            }
            bitmap.recycle()
        }
    }
}
