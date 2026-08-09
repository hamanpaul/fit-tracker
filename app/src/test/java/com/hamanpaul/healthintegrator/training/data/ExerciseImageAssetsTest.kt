package com.hamanpaul.healthintegrator.training.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ExerciseImageAssetsTest {
    // Gradle JVM unit test 的 workingDir 通常是 app/ module 目錄；防禦性處理 repo-root 情況。
    private val moduleDir: File = File(requireNotNull(System.getProperty("user.dir"))).let {
        if (File(it, "src/main/assets/exercises.json").exists()) it else File(it, "app")
    }
    private val assetsDir = File(moduleDir, "src/main/assets")
    private val repoDir = moduleDir.parentFile

    @Test fun every_exercise_has_one_manifest_bound_generated_logo() {
        val ids = ExerciseJson.parse(File(assetsDir, "exercises.json").readText(Charsets.UTF_8)).map { it.id }
        assertEquals(873, ids.size)
        assertEquals(873, ids.distinct().size)

        val imageDir = File(assetsDir, "exercise_images")
        val actualIds = imageDir.listFiles()
            .orEmpty()
            .filter { it.isFile && it.extension == "webp" }
            .map { it.nameWithoutExtension }
            .toSet()
        assertEquals(ids.toSet(), actualIds)

        val manifestFile = File(assetsDir, "exercise_logo_manifest.json")
        assertTrue("缺少生成圖示 manifest", manifestFile.isFile)
        val manifest = Json.parseToJsonElement(manifestFile.readText(Charsets.UTF_8)).jsonObject
        assertEquals(
            "project-generated-monochrome-fitness-pictogram",
            manifest.getValue("asset_kind").jsonPrimitive.content,
        )
        val items = manifest.getValue("items").jsonArray.map { it.jsonObject }
        assertEquals(873, items.size)
        assertEquals(ids.toSet(), items.map { it.getValue("id").jsonPrimitive.content }.toSet())

        val shaPattern = Regex("^[0-9a-f]{64}$")
        val logoIdPattern = Regex("^\\d{2}-[a-z0-9]+(?:-[a-z0-9]+)*$")
        val logoIds = items.map { it.getValue("logo_id").jsonPrimitive.content }
        assertEquals(873, logoIds.distinct().size)
        assertTrue("manifest 包含非法 logo ID", logoIds.all(logoIdPattern::matches))

        val seriesFile = File(repoDir, "artwork/fitness-action-logos/series.json")
        assertTrue("缺少全系列 logo mapping", seriesFile.isFile)
        val seriesItems = Json.parseToJsonElement(seriesFile.readText(Charsets.UTF_8))
            .jsonObject.getValue("items").jsonArray.map { it.jsonObject }
        val expectedLogoByExercise = seriesItems.associate {
            it.getValue("source_exercise_id").jsonPrimitive.content to
                it.getValue("id").jsonPrimitive.content
        }
        val actualLogoByExercise = items.associate {
            it.getValue("id").jsonPrimitive.content to
                it.getValue("logo_id").jsonPrimitive.content
        }
        assertEquals(expectedLogoByExercise, actualLogoByExercise)

        items.forEach { item ->
            val id = item.getValue("id").jsonPrimitive.content
            val asset = File(assetsDir, item.getValue("asset").jsonPrimitive.content)
            assertTrue("manifest asset 不存在: $id", asset.isFile)
            assertEquals(item.getValue("asset_sha256").jsonPrimitive.content, asset.sha256())
            listOf("source_png", "spec", "prompt", "audit").forEach { pathKey ->
                val hashKey = "${pathKey}_sha256"
                val expectedHash = item.getValue(hashKey).jsonPrimitive.content
                assertTrue("$id 的 $hashKey 不是 SHA-256", shaPattern.matches(expectedHash))
                val source = File(repoDir, item.getValue(pathKey).jsonPrimitive.content)
                assertTrue("manifest $pathKey 不存在: $id", source.isFile)
                assertEquals("$id 的 $pathKey hash drift", expectedHash, source.sha256())
            }
        }
    }

    private fun File.sha256(): String = MessageDigest.getInstance("SHA-256")
        .digest(readBytes())
        .joinToString("") { "%02x".format(it) }
}
