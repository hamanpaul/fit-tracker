package com.hamanpaul.healthintegrator.training.library

import org.junit.Assert.assertEquals
import org.junit.Test

class FamilyClassifierTest {
    @Test fun maps_each_muscle_to_its_family() {
        assertEquals("腿", FamilyClassifier.classify(listOf("quadriceps")))
        assertEquals("腿", FamilyClassifier.classify(listOf("hamstrings")))
        assertEquals("腿", FamilyClassifier.classify(listOf("glutes")))
        assertEquals("腿", FamilyClassifier.classify(listOf("calves")))
        assertEquals("腿", FamilyClassifier.classify(listOf("adductors")))
        assertEquals("腿", FamilyClassifier.classify(listOf("abductors")))
        assertEquals("胸", FamilyClassifier.classify(listOf("chest")))
        assertEquals("背", FamilyClassifier.classify(listOf("lats")))
        assertEquals("背", FamilyClassifier.classify(listOf("middle back")))
        assertEquals("背", FamilyClassifier.classify(listOf("lower back")))
        assertEquals("背", FamilyClassifier.classify(listOf("traps")))
        assertEquals("背", FamilyClassifier.classify(listOf("neck")))
        assertEquals("肩", FamilyClassifier.classify(listOf("shoulders")))
        assertEquals("臂", FamilyClassifier.classify(listOf("biceps")))
        assertEquals("臂", FamilyClassifier.classify(listOf("triceps")))
        assertEquals("臂", FamilyClassifier.classify(listOf("forearms")))
        assertEquals("核心", FamilyClassifier.classify(listOf("abdominals")))
    }
    @Test fun unknown_or_empty_falls_back_to_other() {
        assertEquals("其他", FamilyClassifier.classify(emptyList()))
        assertEquals("其他", FamilyClassifier.classify(listOf("cardiovascular")))
    }
    @Test fun multi_muscle_uses_priority_order_leg_first() {
        assertEquals("腿", FamilyClassifier.classify(listOf("biceps", "quadriceps")))
        assertEquals("胸", FamilyClassifier.classify(listOf("lats", "chest")))
    }
    @Test fun families_are_the_seven() {
        assertEquals(listOf("腿", "胸", "背", "肩", "臂", "核心", "其他"), FamilyClassifier.ALL)
    }
}
