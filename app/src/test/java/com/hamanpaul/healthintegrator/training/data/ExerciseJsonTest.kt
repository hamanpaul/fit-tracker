package com.hamanpaul.healthintegrator.training.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseJsonTest {
    private val sample = """
      [{"id":"Bench_Press","name":"Bench Press","force":"push","level":"beginner",
        "mechanic":"compound","equipment":"barbell","primaryMuscles":["chest"],
        "secondaryMuscles":["triceps","shoulders"],"instructions":["lie down","press"],
        "category":"strength","images":["a.jpg"]},
       {"id":"X","name":"X","primaryMuscles":[],"secondaryMuscles":[],"instructions":[],"category":"strength"}]
    """.trimIndent()

    @Test fun parses_array_maps_to_domain_drops_images() {
        val list = ExerciseJson.parse(sample)
        assertEquals(2, list.size)
        val b = list[0]
        assertEquals("Bench_Press", b.id)
        assertEquals(listOf("chest"), b.primaryMuscles)
        assertEquals(listOf("triceps", "shoulders"), b.secondaryMuscles)
        assertEquals("barbell", b.equipment)
        assertEquals(2, b.instructions.size)
        assertEquals(null, list[1].equipment) // 缺欄位容錯
    }

    @Test fun parses_nameZh_and_classifies_family() {
        val json = """
          [{"id":"Barbell_Squat","name":"Barbell Squat","nameZh":"槓鈴-深蹲",
            "primaryMuscles":["quadriceps"]}]
        """.trimIndent()
        val ex = ExerciseJson.parse(json).single()
        assertEquals("Barbell_Squat", ex.id)
        assertEquals("槓鈴-深蹲", ex.nameZh)
        assertEquals("腿", ex.family)
    }

    @Test fun missing_nameZh_falls_back_to_english_name() {
        val json = """[{"id":"X","name":"Foo Bar","primaryMuscles":["chest"]}]"""
        val ex = ExerciseJson.parse(json).single()
        assertEquals("Foo Bar", ex.nameZh)
        assertEquals("胸", ex.family)
    }
}
