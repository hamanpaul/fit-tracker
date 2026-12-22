package com.hamanpaul.healthintegrator.training.session

/** 地點清單純函式；無效輸入（空白、重複、不存在）回原清單。 */
object Locations {
    val DEFAULTS = listOf("稻妻", "新竹家", "基隆家", "基隆公設", "健身房")

    fun add(list: List<String>, name: String): List<String> =
        name.trim().let { if (it.isEmpty() || it in list) list else list + it }

    fun rename(list: List<String>, old: String, new: String): List<String> {
        val n = new.trim()
        return if (old !in list || n.isEmpty() || n in list) list else list.map { if (it == old) n else it }
    }

    fun remove(list: List<String>, name: String): List<String> = list.filterNot { it == name }
}
