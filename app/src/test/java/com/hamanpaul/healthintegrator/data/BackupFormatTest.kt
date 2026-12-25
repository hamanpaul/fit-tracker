package com.hamanpaul.healthintegrator.data

import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutExerciseEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import com.hamanpaul.healthintegrator.settings.SavedSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream

class BackupFormatTest {
    /** 第 1 版格式的實際檔案。這個字串不可修改：改了程式後讀不進來，代表使用者的舊備份也讀不進來。 */
    private val v1 = """{"app":"fit-tracker","format":1,"settings":{"weightUnit":"LB","bodyweightKg":81.5,"locations":["公園"]},""" +
        """"workouts":[{"id":7,"startedAt":1000,"finishedAt":5000,"name":"腿日","subject":"腿日","colorLabel":"GREEN","scheduledDate":"2026-12-22"},""" +
        """{"id":9,"startedAt":2000,"note":"未完課"}],"actions":[{"id":3,"workoutId":7,"exerciseId":"Barbell_Squat","actionIndex":1}],""" +
        """"sets":[{"id":4,"workoutId":7,"exerciseId":"Barbell_Squat","setIndex":1,"weightKg":45.359237,"reps":5,"restSeconds":90,""" +
        """"fatigue":"HARD","completedAt":3000,"workoutExerciseId":3},""" +
        """{"id":5,"workoutId":7,"exerciseId":"Barbell_Squat","setIndex":2,"weightKg":60.0,"reps":3,"restSeconds":null,"completedAt":4000}]}"""

    private val backup = Backup(
        Backup.APP, 1, SavedSettings("LB", 81.5, null, listOf("公園")),
        listOf(
            WorkoutEntity(7, 1000, 5000, null, "腿日", "腿日", "GREEN", "2026-12-22"),
            WorkoutEntity(9, 2000, note = "未完課"),
        ),
        listOf(WorkoutExerciseEntity(3, 7, "Barbell_Squat", 1)),
        listOf(
            WorkoutSetEntity(4, 7, "Barbell_Squat", 1, 45.359237, 5, 90, "HARD", 3000, 3),
            WorkoutSetEntity(5, 7, "Barbell_Squat", 2, 60.0, 3, null, null, 4000, null),
        ),
    )

    private fun read(text: String) = Backup.read(text.byteInputStream())

    @Test fun version_1_files_stay_readable() = assertEquals(backup, read(v1))

    @Test fun written_file_matches_version_1() {
        val out = ByteArrayOutputStream().also { Backup.write(backup, it) }
        assertEquals(v1, out.toString("UTF-8"))
    }

    @Test fun unknown_fields_are_ignored() = assertEquals(backup, read(v1.replaceFirst("{", """{"exportedBy":"x",""")))

    @Test fun files_that_are_not_a_complete_export_are_rejected() {
        val invalid = mapOf(
            "空檔" to "", "不是 JSON" to "PK\u0003\u0004", "其他 JSON" to "{}", "少了組數" to v1.substringBefore(""","sets"""") + "}",
            "檔案不完整" to v1.dropLast(1), "其他 App" to v1.replace("fit-tracker", "other"),
            "較新的格式" to v1.replace("\"format\":1", "\"format\":2"), "後面多了內容" to "$v1{}",
            "重複的訓練" to v1.replace("\"id\":9", "\"id\":7"), "重複的組數" to v1.replace("\"id\":5", "\"id\":4"),
            "動作找不到訓練" to v1.replace("\"id\":3,\"workoutId\":7", "\"id\":3,\"workoutId\":8"),
            "組數找不到訓練" to v1.replace("\"id\":5,\"workoutId\":7", "\"id\":5,\"workoutId\":8"),
            "組數找不到動作" to v1.replace("\"workoutExerciseId\":3", "\"workoutExerciseId\":2"),
        )
        invalid.forEach { (reason, text) -> assertNotEquals(reason, v1, text) }
        invalid.forEach { (reason, text) -> assertThrows(reason, Exception::class.java) { read(text) } }
    }
}
