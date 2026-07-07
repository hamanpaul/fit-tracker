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

    /** 2026-07-07 全量品質複審後 pin 住的代表性譯名（曾為語序錯亂/意義錯誤的案例，防止 glossary 重構時回退）。 */
    @Test fun quality_regrade_spot_checks() {
        val byId = load().associateBy { it.id }
        val pinned = mapOf(
            "3_4_Sit-Up" to "徒手-3/4仰臥起坐",
            "Kettlebell_Figure_8" to "壺鈴-8字繞環",
            "Kettlebell_Pass_Between_The_Legs" to "壺鈴-胯下傳遞",
            "Mixed_Grip_Chin" to "引體向上(正反握)",
            "IT_Band_and_Glute_Stretch" to "髂脛束臀部伸展",
            "Trap_Bar_Deadlift" to "六角槓-硬舉",
            "Side_Lateral_Raise" to "啞鈴-側平舉",
            "Calf_Press_On_The_Leg_Press_Machine" to "機械-提踵(腿推機)",
            "Bottoms_Up" to "徒手-舉腿抬臀",
            "Board_Press" to "槓鈴-墊板臥推",
        )
        pinned.forEach { (id, expected) ->
            assertEquals("id=$id", expected, byId.getValue(id).nameZh)
        }
    }
}
