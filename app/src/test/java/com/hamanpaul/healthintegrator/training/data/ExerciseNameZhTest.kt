package com.hamanpaul.healthintegrator.training.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 防回歸：直接驗證 app/src/main/assets/exercises.json 的 nameZh 翻譯完整性（issue #16）。
 * JVM unit test 的工作目錄是 app module 目錄，故可用相對路徑讀 assets。
 */
class ExerciseNameZhTest {
    /** 允許殘留的英文縮寫（品牌/器材縮寫），與 tools/build_exercise_library.py 的 WHITELIST 同步。 */
    private val whitelist = setOf("EZ", "TRX", "BOSU", "RDL", "JM")
    private val latinToken = Regex("[A-Za-z][A-Za-z']+")
    private val cjk = Regex("[\\u4e00-\\u9fff]")

    private fun load() = ExerciseJson.parse(File("src/main/assets/exercises.json").readText())

    @Test fun has_873_entries_and_every_nameZh_contains_chinese() {
        val list = load()
        assertEquals(873, list.size)
        val noCjk = list.filter { !cjk.containsMatchIn(it.nameZh) }
        assertEquals("這些 nameZh 完全沒有中文: ${noCjk.map { it.id }}", 0, noCjk.size)
    }

    @Test fun no_english_tokens_outside_whitelist() {
        val offenders = load().filter { ex ->
            latinToken.findAll(ex.nameZh).any { it.value.uppercase() !in whitelist }
        }
        assertEquals(
            "這些 nameZh 殘留非白名單英文: ${offenders.map { "${it.id}=${it.nameZh}" }}",
            0, offenders.size,
        )
    }

    @Test fun whitelisted_latin_entries_stay_bounded() {
        val wlEntries = load().filter { ex ->
            val tokens = latinToken.findAll(ex.nameZh).toList()
            tokens.isNotEmpty() && tokens.all { it.value.uppercase() in whitelist }
        }
        assertTrue("白名單縮寫筆數異常增加: ${wlEntries.size}", wlEntries.size <= 20)
    }
}
