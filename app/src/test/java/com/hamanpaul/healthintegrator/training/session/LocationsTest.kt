package com.hamanpaul.healthintegrator.training.session

import org.junit.Assert.assertEquals
import org.junit.Test

class LocationsTest {
    @Test fun defaults_are_the_five() {
        assertEquals(listOf("稻妻", "新竹家", "基隆家", "基隆公設", "健身房"), Locations.DEFAULTS)
    }
    @Test fun add_appends_trimmed_and_dedupes() {
        assertEquals(listOf("稻妻", "公園"), Locations.add(listOf("稻妻"), " 公園 "))
        assertEquals(listOf("稻妻"), Locations.add(listOf("稻妻"), "稻妻"))
        assertEquals(listOf("稻妻"), Locations.add(listOf("稻妻"), "  "))
    }
    @Test fun rename_replaces_matching() {
        assertEquals(listOf("健身房A", "稻妻"),
            Locations.rename(listOf("健身房", "稻妻"), "健身房", "健身房A"))
        assertEquals(listOf("健身房A", "稻妻"),
            Locations.rename(listOf("健身房", "稻妻"), "健身房", "  健身房A  "))
        assertEquals(listOf("健身房", "稻妻"),
            Locations.rename(listOf("健身房", "稻妻"), "健身房", "稻妻"))
    }
    @Test fun rename_invalid_or_missing_source_is_noop() {
        val original = listOf("健身房", "稻妻")
        assertEquals(original, Locations.rename(original, "健身房", "  "))
        assertEquals(original, Locations.rename(original, "不存在", "公司"))
        assertEquals(original, Locations.rename(original, "健身房", "健身房"))
    }
    @Test fun remove_drops_matching() {
        assertEquals(listOf("稻妻"), Locations.remove(listOf("健身房", "稻妻"), "健身房"))
    }
}
