package com.hamanpaul.healthintegrator.training.session

/** 地點清單純函式（增/改/刪/去重/trim）。持久化交給 TrainingPrefs。 */
object Locations {
    val DEFAULTS = listOf("稻妻", "新竹家", "基隆家", "基隆公設", "健身房")

    fun add(list: List<String>, name: String): List<String> {
        val n = name.trim()
        return if (n.isEmpty() || n in list) list else list + n
    }
    fun rename(list: List<String>, old: String, new: String): List<String> {
        val n = new.trim()
        if (old !in list || n.isEmpty() || n in list) return list
        return list.map { if (it == old) n else it }
    }
    fun remove(list: List<String>, name: String): List<String> = list.filterNot { it == name }
}
