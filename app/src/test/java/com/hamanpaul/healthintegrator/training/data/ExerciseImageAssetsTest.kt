package com.hamanpaul.healthintegrator.training.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExerciseImageAssetsTest {
    // Gradle JVM unit test 的 workingDir 通常是 app/ module 目錄；防禦性處理 repo-root 情況。
    private val moduleDir: File = File(requireNotNull(System.getProperty("user.dir"))).let {
        if (File(it, "src/main/assets/exercises.json").exists()) it else File(it, "app")
    }
    private val assetsDir = File(moduleDir, "src/main/assets")

    @Test fun every_exercise_has_bundled_256px_webp_thumbnail() {
        val ids = ExerciseJson.parse(File(assetsDir, "exercises.json").readText(Charsets.UTF_8)).map { it.id }
        assertEquals(873, ids.size)
        val missing = ids.filterNot { File(assetsDir, ExerciseImages.assetPath(it)).exists() }
        assertTrue("缺縮圖 ${missing.size} 張: ${missing.take(10)}", missing.isEmpty())
    }
}
