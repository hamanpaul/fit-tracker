# 重訓 UX 重做（MOHOT 忠實復刻）Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把 M2 重訓重做成 MOHOT 風格：動作庫保留全部 873 動作並全繁中化（規則翻譯 + §6 精修）+ 歸 7 系；session 以「明細卡片 + 可展開 set 表（reps/kg/休息/疲勞度）」呈現；`{地點}-{部位}-{日期}` 選擇式命名；手填體重/MET 估 KCAL；單一動作參數回顧。

**Architecture:** clean-core / adapter。純核心（歸系、疲勞度↔RIR、KCAL、命名、地點清單、MOHOT 摘要字串、參數回顧聚合）以 JVM 單元 TDD 先行；繁中庫由 build-time Python 腳本（glossary 翻譯器 + §6 override）產生並 commit；adapter（Room 新 schema + DataStore + Compose UI）compile / 模擬器驗。契約 `garmin-strength/v1`、`health-bodycomp/v1` 不變，疲勞度只存本地。

**Tech Stack:** Kotlin、Jetpack Compose（Material3）、Room（KSP）、DataStore、kotlinx.serialization、JUnit4（JVM）、AndroidJUnit4（instrumented）、Python3（build tool）。

**設計來源：** `docs/superpowers/specs/2026-06-16-training-ux-mohot-redesign-design.md`、openspec `2026-06-16-redesign-training-ux`。

**環境：** 每次測試前 `source ~/android-dev/env.sh`。指令：`./gradlew :app:testDebugUnitTest`（JVM 單元）、`:app:assembleDebug`、`:app:connectedDebugAndroidTest`（模擬器）。

---

## 檔案結構（先鎖定分解）

**純核心（新增，JVM 可測）**
- `training/library/FamilyClassifier.kt` — `primaryMuscles → 7 系`（有序規則）+ `Family` 常數
- `training/model/Fatigue.kt` — 疲勞度 enum（label + rir）
- `training/calc/Calories.kt` — KCAL 公式
- `training/calc/SetSummary.kt` — MOHOT 摘要字串 `N sets/ X~Y kg/ A~B reps/r W~V sec`
- `training/session/SessionNaming.kt` — `{地點}-{部位}-{日期}` 組名
- `training/session/Locations.kt` — 地點清單 CRUD（純函式）
- `training/history/ExerciseHistoryAgg.kt` — 參數回顧（按日期聚合）+ `DayHistory`

**模型/解析改動**
- `training/model/WorkoutSet.kt` — `+ fatigue: Fatigue?`
- `training/model/Exercise.kt` — `+ nameZh: String`、`+ family: String`
- `training/model/Workout.kt` — `+ name: String?`
- `training/data/ExerciseJson.kt` — DTO `+ nameZh`；parse 時以 `FamilyClassifier` 算 `family`

**Room / 持久化**
- `data/db/ExerciseEntity.kt` — `+ nameZh`、`+ family`
- `data/db/WorkoutSetEntity.kt` — `+ fatigue: String?`（存 enum name）
- `data/db/WorkoutEntity.kt` — `+ name: String?`
- `data/db/ExerciseDao.kt` — `+ byFamily`、`+ allOrdered`
- `data/db/WorkoutDao.kt` — `+ workoutById`
- `data/db/AppDatabase.kt` — version 1→2 + `fallbackToDestructiveMigration`
- `data/TrainingRepository.kt` — 轉接新欄位 + family 查詢 + 參數回顧
- `data/ExerciseSeeder.kt` — 讀繁中庫（含 nameZh），family 由 classifier 算
- `settings/TrainingPrefs.kt` — `+ 體重/MET/地點清單`

**繁中庫產生（build tool，新增）**
- `tools/exercises.src.json` — 原始 873 英文快照（備份，產生來源）
- `tools/build_exercise_library.py` — glossary 翻譯器 + §6 override + 歸系自檢 → 寫 `app/src/main/assets/exercises.json`（加 `nameZh`）
- `tools/README.md` — 重建說明

**UI（重做，取代 `ui/training/TrainingUi.kt`，拆檔）**
- `ui/training/TrainingRoot.kt` — 導覽 + 共享狀態
- `ui/training/HomeScreen.kt` — session 列表 + `+`
- `ui/training/NewSessionScreen.kt` — 地點/部位/日期 選擇 → 組名
- `ui/training/SessionDetailScreen.kt` — 統計列 + 動作卡 + set 表
- `ui/training/ExercisePicker.kt` — 按 7 系分組 + 搜尋
- `ui/training/ExerciseHistoryScreen.kt` — 參數回顧
- `ui/training/SettingsScreen.kt` — 體重/MET/地點/單位/自動倒數
- `ui/training/components/ExerciseCard.kt`、`SetTableRow.kt`、`FatigueChips.kt`

---

## Task 1: FamilyClassifier（歸系規則，純核心 TDD）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/library/FamilyClassifier.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/library/FamilyClassifierTest.kt`

- [ ] **Step 1: 寫失敗測試**

```kotlin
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
        // 腿 在 臂 之前：含 quadriceps + biceps → 腿
        assertEquals("腿", FamilyClassifier.classify(listOf("biceps", "quadriceps")))
        // 胸 在 背 之前：含 chest + lats → 胸
        assertEquals("胸", FamilyClassifier.classify(listOf("lats", "chest")))
    }

    @Test fun families_are_the_seven() {
        assertEquals(listOf("腿", "胸", "背", "肩", "臂", "核心", "其他"), FamilyClassifier.ALL)
    }
}
```

- [ ] **Step 2: 跑測試確認失敗**

Run: `./gradlew :app:testDebugUnitTest --tests '*FamilyClassifierTest*'`
Expected: 編譯失敗 / `FamilyClassifier` 未定義。

- [ ] **Step 3: 實作**

```kotlin
package com.hamanpaul.healthintegrator.training.library

/** 依 primaryMuscles 將動作歸入 7 大系。有序：腿→胸→背→肩→臂→核心，皆未命中→其他。 */
object FamilyClassifier {
    const val OTHER = "其他"
    val ALL = listOf("腿", "胸", "背", "肩", "臂", "核心", OTHER)

    // 有序（priority）— 第一個命中的系獲勝
    private val ORDERED: List<Pair<String, Set<String>>> = listOf(
        "腿" to setOf("quadriceps", "hamstrings", "glutes", "calves", "adductors", "abductors"),
        "胸" to setOf("chest"),
        "背" to setOf("lats", "middle back", "lower back", "traps", "neck"),
        "肩" to setOf("shoulders"),
        "臂" to setOf("biceps", "triceps", "forearms"),
        "核心" to setOf("abdominals"),
    )

    fun classify(primaryMuscles: List<String>): String {
        val muscles = primaryMuscles.map { it.lowercase() }.toSet()
        for ((family, set) in ORDERED) if (muscles.any { it in set }) return family
        return OTHER
    }
}
```

- [ ] **Step 4: 跑測試確認通過**

Run: `./gradlew :app:testDebugUnitTest --tests '*FamilyClassifierTest*'`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/training/library/FamilyClassifier.kt \
        app/src/test/java/com/hamanpaul/healthintegrator/training/library/FamilyClassifierTest.kt
git commit -m "feat(training): add FamilyClassifier (muscle -> 7 系)"
```

---

## Task 2: Fatigue enum（疲勞度 ↔ RIR，純核心 TDD）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/model/Fatigue.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/model/FatigueTest.kt`

- [ ] **Step 1: 寫失敗測試**

```kotlin
package com.hamanpaul.healthintegrator.training.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FatigueTest {
    @Test fun five_levels_in_order_with_labels() {
        assertEquals(
            listOf("暖身", "普通", "保留次數", "疲累", "嫑嫑"),
            Fatigue.entries.map { it.label },
        )
    }

    @Test fun maps_to_rir_4_down_to_0() {
        assertEquals(4, Fatigue.WARMUP.rir)
        assertEquals(3, Fatigue.NORMAL.rir)
        assertEquals(2, Fatigue.RESERVE.rir)
        assertEquals(1, Fatigue.TIRED.rir)
        assertEquals(0, Fatigue.SPENT.rir)
    }
}
```

- [ ] **Step 2: 跑測試確認失敗**

Run: `./gradlew :app:testDebugUnitTest --tests '*FatigueTest*'`
Expected: `Fatigue` 未定義。

- [ ] **Step 3: 實作**

```kotlin
package com.hamanpaul.healthintegrator.training.model

/** 疲勞度（MOHOT 五級），各級對應 RIR（reps in reserve）。只存本地，不進 garmin-strength。 */
enum class Fatigue(val label: String, val rir: Int) {
    WARMUP("暖身", 4),
    NORMAL("普通", 3),
    RESERVE("保留次數", 2),
    TIRED("疲累", 1),
    SPENT("嫑嫑", 0),
}
```

- [ ] **Step 4: 跑測試確認通過** — Run 同上，Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/training/model/Fatigue.kt \
        app/src/test/java/com/hamanpaul/healthintegrator/training/model/FatigueTest.kt
git commit -m "feat(training): add Fatigue enum (MOHOT 5-level -> RIR)"
```

---

## Task 3: Calories（KCAL 估算，純核心 TDD）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/calc/Calories.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/calc/CaloriesTest.kt`

- [ ] **Step 1: 寫失敗測試**

```kotlin
package com.hamanpaul.healthintegrator.training.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class CaloriesTest {
    private val H = 3_600_000L // 一小時 ms

    @Test fun met_times_weight_times_hours() {
        // MET 5 × 80kg × 1h = 400
        assertEquals(400.0, Calories.estimate(5.0, 80.0, 0L, H), 0.0001)
        // 半小時 = 200
        assertEquals(200.0, Calories.estimate(5.0, 80.0, 0L, H / 2), 0.0001)
    }

    @Test fun zero_or_negative_duration_is_zero() {
        assertEquals(0.0, Calories.estimate(5.0, 80.0, 1000L, 1000L), 0.0)
        assertEquals(0.0, Calories.estimate(5.0, 80.0, 2000L, 1000L), 0.0)
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — Run: `./gradlew :app:testDebugUnitTest --tests '*CaloriesTest*'`，Expected: 未定義。

- [ ] **Step 3: 實作**

```kotlin
package com.hamanpaul.healthintegrator.training.calc

/** KCAL = MET × 體重kg × 時長小時（時長由 started/finished 求得；非正時長回 0）。 */
object Calories {
    fun estimate(met: Double, bodyweightKg: Double, startedAt: Long, finishedAt: Long): Double {
        val hours = (finishedAt - startedAt).coerceAtLeast(0L) / 3_600_000.0
        return met * bodyweightKg * hours
    }
}
```

- [ ] **Step 4: 跑測試確認通過** — Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/training/calc/Calories.kt \
        app/src/test/java/com/hamanpaul/healthintegrator/training/calc/CaloriesTest.kt
git commit -m "feat(training): add Calories estimate (MET x bw x hours)"
```

---

## Task 4: SessionNaming（組名，純核心 TDD）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/session/SessionNaming.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/session/SessionNamingTest.kt`

- [ ] **Step 1: 寫失敗測試**

```kotlin
package com.hamanpaul.healthintegrator.training.session

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionNamingTest {
    @Test fun composes_location_parts_date() {
        assertEquals("稻妻-腿胸背-2026-06-16",
            SessionNaming.compose("稻妻", listOf("腿", "胸", "背"), "2026-06-16"))
        assertEquals("健身房-肩臂-2026-06-16",
            SessionNaming.compose("健身房", listOf("肩", "臂"), "2026-06-16"))
        assertEquals("稻妻-腿-2026-06-16",
            SessionNaming.compose("稻妻", listOf("腿"), "2026-06-16"))
    }

    @Test fun no_parts_omits_middle_segment() {
        assertEquals("稻妻-2026-06-16", SessionNaming.compose("稻妻", emptyList(), "2026-06-16"))
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — Run: `./gradlew :app:testDebugUnitTest --tests '*SessionNamingTest*'`

- [ ] **Step 3: 實作**

```kotlin
package com.hamanpaul.healthintegrator.training.session

/** session 名 = {地點}-{部位串接}-{日期}；無部位則略過中段。 */
object SessionNaming {
    fun compose(location: String, parts: List<String>, date: String): String =
        if (parts.isEmpty()) "$location-$date"
        else "$location-${parts.joinToString("")}-$date"
}
```

- [ ] **Step 4: 跑測試確認通過** — Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/training/session/SessionNaming.kt \
        app/src/test/java/com/hamanpaul/healthintegrator/training/session/SessionNamingTest.kt
git commit -m "feat(training): add SessionNaming (location-parts-date)"
```

---

## Task 5: Locations（地點清單 CRUD，純核心 TDD）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/session/Locations.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/session/LocationsTest.kt`

- [ ] **Step 1: 寫失敗測試**

```kotlin
package com.hamanpaul.healthintegrator.training.session

import org.junit.Assert.assertEquals
import org.junit.Test

class LocationsTest {
    @Test fun defaults_are_the_five() {
        assertEquals(listOf("稻妻", "新竹家", "基隆家", "基隆公設", "健身房"), Locations.DEFAULTS)
    }

    @Test fun add_appends_trimmed_and_dedupes() {
        assertEquals(listOf("稻妻", "公園"), Locations.add(listOf("稻妻"), " 公園 "))
        assertEquals(listOf("稻妻"), Locations.add(listOf("稻妻"), "稻妻"))   // 重複不加
        assertEquals(listOf("稻妻"), Locations.add(listOf("稻妻"), "  "))     // 空白不加
    }

    @Test fun rename_replaces_matching() {
        assertEquals(listOf("健身房A", "稻妻"),
            Locations.rename(listOf("健身房", "稻妻"), "健身房", "健身房A"))
        // 改成已存在的名稱 → 不變
        assertEquals(listOf("健身房", "稻妻"),
            Locations.rename(listOf("健身房", "稻妻"), "健身房", "稻妻"))
    }

    @Test fun remove_drops_matching() {
        assertEquals(listOf("稻妻"), Locations.remove(listOf("健身房", "稻妻"), "健身房"))
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — Run: `./gradlew :app:testDebugUnitTest --tests '*LocationsTest*'`

- [ ] **Step 3: 實作**

```kotlin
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
        return if (n.isEmpty() || n in list) list else list.map { if (it == old) n else it }
    }

    fun remove(list: List<String>, name: String): List<String> = list.filterNot { it == name }
}
```

- [ ] **Step 4: 跑測試確認通過** — Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/training/session/Locations.kt \
        app/src/test/java/com/hamanpaul/healthintegrator/training/session/LocationsTest.kt
git commit -m "feat(training): add Locations CRUD (pure)"
```

---

## Task 6: SetSummary（MOHOT 摘要字串，純核心 TDD）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/calc/SetSummary.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/calc/SetSummaryTest.kt`

說明：格式對齊 MOHOT — 單值不顯示範圍、多值顯示 `min ~ max`；重量依顯示單位換算、去掉整數的 `.0`；休息忽略 null，若全無休息則略過 `/r ... sec` 段。

- [ ] **Step 1: 寫失敗測試**

```kotlin
package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test

class SetSummaryTest {
    private fun set(w: Double, reps: Int, rest: Int?) =
        WorkoutSet(exerciseId = "x", setIndex = 1, weightKg = w, reps = reps, restSeconds = rest)

    @Test fun single_values_no_range_kg() {
        val sets = List(4) { set(30.0, 15, 120) }
        assertEquals("4 sets/ 30 kg/ 15 reps/r 120 sec",
            SetSummary.line(sets, WeightUnit.KG))
    }

    @Test fun ranges_when_values_differ() {
        val sets = listOf(set(60.0, 8, 120), set(80.0, 10, 180), set(100.0, 15, 300))
        assertEquals("3 sets/ 60 ~ 100 kg/ 8 ~ 15 reps/r 120 ~ 300 sec",
            SetSummary.line(sets, WeightUnit.KG))
    }

    @Test fun rest_segment_omitted_when_all_null() {
        val sets = listOf(set(50.0, 10, null), set(50.0, 10, null))
        assertEquals("2 sets/ 50 kg/ 10 reps", SetSummary.line(sets, WeightUnit.KG))
    }

    @Test fun empty_is_zero_sets() {
        assertEquals("0 sets", SetSummary.line(emptyList(), WeightUnit.KG))
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — Run: `./gradlew :app:testDebugUnitTest --tests '*SetSummaryTest*'`

- [ ] **Step 3: 實作**

```kotlin
package com.hamanpaul.healthintegrator.training.calc

import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet

/** MOHOT 動作卡摘要：`N sets/ X~Y kg/ A~B reps/r W~V sec`。 */
object SetSummary {
    fun line(sets: List<WorkoutSet>, unit: WeightUnit): String {
        if (sets.isEmpty()) return "0 sets"
        val weights = sets.map { unit.displayFromKg(it.weightKg) }
        val reps = sets.map { it.reps }
        val rests = sets.mapNotNull { it.restSeconds }
        val sb = StringBuilder("${sets.size} sets")
        sb.append("/ ${rangeD(weights)} ${unit.label}")
        sb.append("/ ${rangeI(reps)} reps")
        if (rests.isNotEmpty()) sb.append("/r ${rangeI(rests)} sec")
        return sb.toString()
    }

    private fun rangeI(v: List<Int>): String {
        val lo = v.min(); val hi = v.max()
        return if (lo == hi) "$lo" else "$lo ~ $hi"
    }

    private fun rangeD(v: List<Double>): String {
        val lo = v.min(); val hi = v.max()
        return if (lo == hi) fmt(lo) else "${fmt(lo)} ~ ${fmt(hi)}"
    }

    /** 去掉整數的 .0（30.0 → "30"；22.5 → "22.5"）。 */
    private fun fmt(d: Double): String =
        if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()
}
```

- [ ] **Step 4: 跑測試確認通過** — Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/training/calc/SetSummary.kt \
        app/src/test/java/com/hamanpaul/healthintegrator/training/calc/SetSummaryTest.kt
git commit -m "feat(training): add SetSummary (MOHOT summary line)"
```

---

## Task 7: ExerciseHistoryAgg（參數回顧聚合，純核心 TDD）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/history/ExerciseHistoryAgg.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/history/ExerciseHistoryAggTest.kt`

說明：把某動作的所有 set 依「完成日期」分組，每組用 `SetSummary.line` 算摘要，日期新到舊。`java.time` 在本專案已用（desugaring 已開），測試用 UTC 求定值。

- [ ] **Step 1: 寫失敗測試**

```kotlin
package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ExerciseHistoryAggTest {
    // 2026-06-11T00:00Z 與 2026-06-12T00:00Z 的 epoch millis
    private val d11 = LocalDate.of(2026, 6, 11).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private val d12 = LocalDate.of(2026, 6, 12).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun set(w: Double, reps: Int, at: Long) =
        WorkoutSet("dl", 1, w, reps, restSeconds = 120, completedAt = at)

    @Test fun groups_by_date_newest_first() {
        val sets = listOf(
            set(60.0, 8, d11), set(60.0, 8, d11),
            set(100.0, 5, d12),
        )
        val out = ExerciseHistoryAgg.byDate(sets, WeightUnit.KG, ZoneOffset.UTC)
        assertEquals(2, out.size)
        assertEquals(LocalDate.of(2026, 6, 12), out[0].date)
        assertEquals("1 sets/ 100 kg/ 5 reps/r 120 sec", out[0].summary)
        assertEquals(LocalDate.of(2026, 6, 11), out[1].date)
        assertEquals("2 sets/ 60 kg/ 8 reps/r 120 sec", out[1].summary)
    }

    @Test fun empty_in_empty_out() {
        assertEquals(emptyList<DayHistory>(), ExerciseHistoryAgg.byDate(emptyList(), WeightUnit.KG, ZoneOffset.UTC))
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — Run: `./gradlew :app:testDebugUnitTest --tests '*ExerciseHistoryAggTest*'`

- [ ] **Step 3: 實作**

```kotlin
package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.calc.SetSummary
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayHistory(val date: LocalDate, val summary: String)

/** 參數回顧：某動作的歷次 set 依日期分組，新到舊，每日一條 MOHOT 摘要。 */
object ExerciseHistoryAgg {
    fun byDate(sets: List<WorkoutSet>, unit: WeightUnit, zone: ZoneId): List<DayHistory> =
        sets.groupBy { Instant.ofEpochMilli(it.completedAt).atZone(zone).toLocalDate() }
            .toSortedMap(compareByDescending { it })
            .map { (date, daySets) -> DayHistory(date, SetSummary.line(daySets, unit)) }
}
```

- [ ] **Step 4: 跑測試確認通過** — Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/training/history/ExerciseHistoryAgg.kt \
        app/src/test/java/com/hamanpaul/healthintegrator/training/history/ExerciseHistoryAggTest.kt
git commit -m "feat(training): add ExerciseHistoryAgg (參數回顧 by date)"
```

---

## Task 8: 模型/解析新欄位（WorkoutSet.fatigue / Exercise.nameZh+family / Workout.name / ExerciseJson）

**Files:**
- Modify: `training/model/WorkoutSet.kt`、`training/model/Exercise.kt`、`training/model/Workout.kt`、`training/data/ExerciseJson.kt`
- Modify test: `app/src/test/java/com/hamanpaul/healthintegrator/training/data/ExerciseJsonTest.kt`

- [ ] **Step 1: 更新/新增失敗測試（ExerciseJsonTest）**

在 `ExerciseJsonTest.kt` 補測試：parse 後 `nameZh` 被讀入、`family` 由 classifier 算出。用 inline JSON fixture（含 `id`/`name`/`nameZh`/`primaryMuscles`）：

```kotlin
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
    assertEquals("Foo Bar", ex.nameZh) // 缺中譯時以英文名兜底
    assertEquals("胸", ex.family)
}
```

- [ ] **Step 2: 跑測試確認失敗** — Run: `./gradlew :app:testDebugUnitTest --tests '*ExerciseJsonTest*'`，Expected: 編譯失敗（`Exercise` 無 `nameZh`/`family`）。

- [ ] **Step 3: 改模型 + 解析**

`WorkoutSet.kt` 加欄位：

```kotlin
data class WorkoutSet(
    val exerciseId: String,
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val restSeconds: Int? = null,
    val fatigue: Fatigue? = null,
    val completedAt: Long = 0L,
)
```

`Exercise.kt` 加欄位（放在 `name` 之後）：

```kotlin
data class Exercise(
    val id: String,
    val name: String,
    val nameZh: String,
    val family: String,
    val category: String?,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: String?,
    val mechanic: String?,
    val level: String?,
    val force: String?,
    val instructions: List<String>,
)
```

`Workout.kt` 加 `name`：

```kotlin
data class Workout(
    val id: Long = 0L,
    val name: String? = null,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val note: String? = null,
    val sets: List<WorkoutSet> = emptyList(),
)
```

`ExerciseJson.kt`：DTO 加 `nameZh`，map 時兜底 + 算 family：

```kotlin
import com.hamanpaul.healthintegrator.training.library.FamilyClassifier
// ... DTO 內加：
    val nameZh: String? = null,
// ... map 內：
    Exercise(
        id = it.id,
        name = it.name,
        nameZh = it.nameZh?.takeIf { z -> z.isNotBlank() } ?: it.name,
        family = FamilyClassifier.classify(it.primaryMuscles),
        category = it.category,
        primaryMuscles = it.primaryMuscles,
        secondaryMuscles = it.secondaryMuscles,
        equipment = it.equipment,
        mechanic = it.mechanic,
        level = it.level,
        force = it.force,
        instructions = it.instructions,
    )
```

- [ ] **Step 4: 跑測試確認通過**

Run: `./gradlew :app:testDebugUnitTest --tests '*ExerciseJsonTest*'`
Expected: PASS（其他既有 JVM 測試此時可能因 `WorkoutSet`/`Exercise` 新欄位仍可編譯，因新欄位皆有預設值或為 named。若 GarminStrengthExport 等以 positional 建 WorkoutSet，無受影響，因新增的是具預設值的 `fatigue`。）

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/training/model/WorkoutSet.kt \
        app/src/main/java/com/hamanpaul/healthintegrator/training/model/Exercise.kt \
        app/src/main/java/com/hamanpaul/healthintegrator/training/model/Workout.kt \
        app/src/main/java/com/hamanpaul/healthintegrator/training/data/ExerciseJson.kt \
        app/src/test/java/com/hamanpaul/healthintegrator/training/data/ExerciseJsonTest.kt
git commit -m "feat(training): add nameZh/family/fatigue/workout-name to domain + parse"
```

---

## Task 9: 繁中庫產生（build tool：glossary 翻譯器 + §6 override）

**Files:**
- Create: `tools/exercises.src.json`（原始 873 備份）
- Create: `tools/build_exercise_library.py`
- Create: `tools/README.md`
- Regenerate: `app/src/main/assets/exercises.json`（加 `nameZh`）

策略：build-time Python 規則翻譯（glossary 最長詞優先 + 修飾詞 + `器材-動作(變體)` 組裝），常用（§6）以 override 精修；英文原名仍保留於 entry（UI 當副標）。**不**在 JSON bake `family`（runtime 由 `FamilyClassifier` 算，單一規則來源）。

- [ ] **Step 1: 備份原始庫**

```bash
cp app/src/main/assets/exercises.json tools/exercises.src.json
```

- [ ] **Step 2: 寫 build 腳本**

`tools/build_exercise_library.py`：

```python
#!/usr/bin/env python3
"""讀 tools/exercises.src.json，為每筆加 nameZh（glossary 規則翻譯 + §6 override），
寫回 app/src/main/assets/exercises.json。family 不 bake（runtime 由 Kotlin 算）。"""
import json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "tools", "exercises.src.json")
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "exercises.json")

EQUIP = {  # 器材
    "barbell": "槓鈴", "dumbbell": "啞鈴", "cable": "纜繩", "machine": "機械",
    "kettlebells": "壺鈴", "kettlebell": "壺鈴", "e-z curl bar": "EZ槓", "ez bar": "EZ槓",
    "body only": "徒手", "bands": "彈力帶", "exercise ball": "抗力球", "medicine ball": "藥球",
    "smith machine": "史密斯機", "other": "", "foam roll": "滾筒", None: "",
}
# 動作詞（最長詞優先；用於 name 內比對）
MOVE = [
    ("incline bench press", "上斜臥推"), ("decline bench press", "下斜臥推"),
    ("bench press", "臥推"), ("shoulder press", "肩推"), ("overhead press", "過頭推"),
    ("leg press", "腿推"), ("leg extension", "腿屈伸"), ("leg curl", "腿彎舉"),
    ("romanian deadlift", "羅馬尼亞硬舉"), ("deadlift", "硬舉"),
    ("front squat", "頸前蹲"), ("split squat", "分腿蹲"), ("squat", "深蹲"),
    ("lat pulldown", "高位下拉"), ("pulldown", "下拉"), ("pushdown", "下壓"),
    ("pull-up", "引體向上"), ("pullup", "引體向上"), ("chin-up", "反握引體向上"),
    ("push-up", "伏地挺身"), ("pushup", "伏地挺身"),
    ("lateral raise", "側平舉"), ("front raise", "前平舉"), ("rear delt", "後三角"),
    ("face pull", "面拉"), ("upright row", "直立划船"), ("row", "划船"),
    ("preacher curl", "牧師椅彎舉"), ("hammer curl", "錘式彎舉"), ("curl", "彎舉"),
    ("triceps extension", "三頭伸展"), ("triceps", "三頭"), ("extension", "伸展"),
    ("fly", "飛鳥"), ("flyes", "飛鳥"), ("flye", "飛鳥"), ("crunch", "捲腹"),
    ("sit-up", "仰臥起坐"), ("situp", "仰臥起坐"), ("lunge", "弓步蹲"), ("dip", "雙槓臂屈伸"),
    ("shrug", "聳肩"), ("calf raise", "提踵"), ("plank", "棒式"), ("good morning", "早安式"),
]
MOD = [  # 修飾詞 → (變體)
    ("seated", "坐姿"), ("standing", "站姿"), ("lying", "臥姿"), ("incline", "上斜"),
    ("decline", "下斜"), ("one-arm", "單手"), ("single-leg", "單腿"), ("single", "單邊"),
    ("close-grip", "窄握"), ("wide-grip", "寬握"), ("reverse", "反向"), ("alternating", "交替"),
    ("bent over", "俯身"), ("bent-over", "俯身"), ("rope", "繩索"), ("smith machine", "史密斯機"),
]

# §6 常用精修 override（id → nameZh）；其餘 closest id 由實作者續補
OVERRIDE = {
    "Barbell_Squat": "槓鈴-深蹲", "Barbell_Full_Squat": "槓鈴-全深蹲",
    "Front_Barbell_Squat": "槓鈴-頸前蹲", "Barbell_Lunge": "槓鈴-弓步蹲",
    "Dumbbell_Lunges": "啞鈴-弓步蹲", "Leg_Press": "機械-腿推",
    "Leg_Extensions": "機械-腿屈伸", "Seated_Leg_Curl": "機械-坐姿腿彎舉",
    "Lying_Leg_Curls": "機械-臥姿腿彎舉", "Barbell_Deadlift": "槓鈴-硬舉",
    "Romanian_Deadlift": "槓鈴-羅馬尼亞硬舉(RDL)", "Bent_Over_Barbell_Row": "槓鈴-俯身划船",
    "One-Arm_Dumbbell_Row": "啞鈴-單手划船", "Chin-Up": "反握引體向上",
    "Barbell_Bench_Press_-_Medium_Grip": "槓鈴-臥推(中握)",
    "Barbell_Incline_Bench_Press_-_Medium_Grip": "槓鈴-上斜臥推(中握)",
    "Butterfly": "機械-飛鳥(蝴蝶機)", "Dumbbell_Flyes": "啞鈴-飛鳥",
    "Barbell_Shoulder_Press": "槓鈴-肩推", "Dumbbell_Shoulder_Press": "啞鈴-肩推",
    "Dumbbell_One-Arm_Shoulder_Press": "啞鈴-單手肩推", "Face_Pull": "纜繩-面拉",
    "Barbell_Curl": "槓鈴-二頭彎舉", "Triceps_Pushdown": "纜繩-三頭下壓",
    "Preacher_Curl": "牧師椅-彎舉",
}

def translate(name: str, equipment) -> str:
    low = name.lower()
    move = next((zh for en, zh in MOVE if en in low), None)
    mods = [zh for en, zh in MOD if en in low]
    equip = EQUIP.get((equipment or "").lower(), "")
    body = move or name  # 動作未命中 → 留英文（UI 仍有中文器材前綴 + 英文副標）
    variant = f"({''.join(dict.fromkeys(mods))})" if mods else ""
    return f"{equip}-{body}{variant}" if equip else f"{body}{variant}"

def main():
    data = json.load(open(SRC, encoding="utf-8"))
    for x in data:
        x["nameZh"] = OVERRIDE.get(x["id"]) or translate(x["name"], x.get("equipment"))
    # 自檢：全部有 nameZh、數量不變
    assert all(x.get("nameZh") for x in data), "有 entry 缺 nameZh"
    assert len(data) == 873, f"數量異常: {len(data)}"
    # 抽檢精修
    by_id = {x["id"]: x for x in data}
    assert by_id["Barbell_Squat"]["nameZh"] == "槓鈴-深蹲"
    assert by_id["Barbell_Deadlift"]["nameZh"] == "槓鈴-硬舉"
    json.dump(data, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"OK: wrote {len(data)} exercises with nameZh -> {OUT}")

if __name__ == "__main__":
    main()
```

- [ ] **Step 3: 跑腳本產生庫**

Run: `python3 tools/build_exercise_library.py`
Expected: `OK: wrote 873 exercises with nameZh -> .../exercises.json`（assertions 全過）

- [ ] **Step 4: 寫 tools/README.md**

```markdown
# tools

`build_exercise_library.py`：由 `exercises.src.json`（free-exercise-db 873 英文快照，Unlicense）
產生 `app/src/main/assets/exercises.json`（加 `nameZh`）。

重建：`python3 tools/build_exercise_library.py`

- 翻譯 = glossary 規則（器材+動作+修飾），常用以 OVERRIDE 精修；英文原名保留為副標。
- `family` 不在 JSON，由 app 端 `FamilyClassifier`（runtime，可單測）依 `primaryMuscles` 算。
```

- [ ] **Step 5: Commit**

```bash
git add tools/ app/src/main/assets/exercises.json
git commit -m "build(training): generate zh-tw exercise library (glossary + §6 override)"
```

---

## Task 10: Room 新 schema + DAO + Repository（含模擬器 instrumented）

**Files:**
- Modify: `data/db/ExerciseEntity.kt`、`WorkoutSetEntity.kt`、`WorkoutEntity.kt`、`ExerciseDao.kt`、`WorkoutDao.kt`、`AppDatabase.kt`、`data/TrainingRepository.kt`、`data/ExerciseSeeder.kt`
- Modify test: `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/TrainingDaoTest.kt`

- [ ] **Step 1: 改 entities + DAO + DB 版本**

`ExerciseEntity.kt` 加 `val nameZh: String`、`val family: String`（放 `name` 後）。
`WorkoutSetEntity.kt` 加 `val fatigue: String? = null`（存 `Fatigue.name`）。
`WorkoutEntity.kt` 加 `val name: String? = null`（放 `startedAt` 前）。
`ExerciseDao.kt` 加：

```kotlin
@Query("SELECT * FROM exercises WHERE family = :family ORDER BY nameZh")
fun byFamily(family: String): List<ExerciseEntity>

@Query("SELECT * FROM exercises WHERE nameZh LIKE '%' || :q || '%' OR name LIKE '%' || :q || '%' ORDER BY nameZh LIMIT 200")
fun searchZh(q: String): List<ExerciseEntity>
```

`WorkoutDao.kt` 加：

```kotlin
@Query("SELECT * FROM workouts WHERE id = :id")
fun workoutById(id: Long): WorkoutEntity?
```

`AppDatabase.kt`：`version = 2`。`DatabaseProvider`（builder 處）加 `.fallbackToDestructiveMigration()`。

- [ ] **Step 2: 改 Repository 轉接（家族查詢 / 參數回顧 / fatigue / name）**

`TrainingRepository.kt`：

```kotlin
fun exercisesByFamily(family: String): List<Exercise> = exerciseDao.byFamily(family).map { it.toDomain() }
fun searchExercises(query: String): List<Exercise> = exerciseDao.searchZh(query).map { it.toDomain() }

fun startWorkout(startedAt: Long, name: String?): Long =
    workoutDao.insertWorkout(WorkoutEntity(name = name, startedAt = startedAt, finishedAt = null, note = null))

fun addSet(workoutId: Long, set: WorkoutSet): Long =
    workoutDao.insertSet(
        WorkoutSetEntity(
            workoutId = workoutId, exerciseId = set.exerciseId, setIndex = set.setIndex,
            weightKg = set.weightKg, reps = set.reps, restSeconds = set.restSeconds,
            fatigue = set.fatigue?.name, completedAt = set.completedAt,
        ),
    )
```

`toDomain()`：`ExerciseEntity` → 加 `nameZh`、`family`；`WorkoutSetEntity` → `fatigue = fatigue?.let { runCatching { Fatigue.valueOf(it) }.getOrNull() }`。
`finishWorkout` 簽名加 `name` 透傳（更新時保留 name）：`workoutDao.workoutById(id)?.let { workoutDao.updateWorkout(it.copy(finishedAt = finishedAt)) }`（避免覆寫 name/startedAt）。

`ExerciseSeeder.kt`：建 `ExerciseEntity` 時帶 `nameZh = it.nameZh`、`family = it.family`。

- [ ] **Step 3: 更新 instrumented 測試**

`TrainingDaoTest.kt` 補：

```kotlin
@Test fun seed_has_zh_and_family_for_all() {
    ExerciseSeeder(ctx, db.exerciseDao()).seedIfEmpty()
    assertEquals(873, db.exerciseDao().count())
    val leg = db.exerciseDao().byFamily("腿")
    assertTrue("腿系應有動作", leg.isNotEmpty())
    assertTrue("腿系動作應有中文名", leg.all { it.nameZh.isNotBlank() })
}

@Test fun set_round_trip_keeps_fatigue_and_name() {
    val wDao = db.workoutDao()
    val wid = wDao.insertWorkout(WorkoutEntity(name = "稻妻-腿-2026-06-16", startedAt = 1000, finishedAt = null, note = null))
    wDao.insertSet(WorkoutSetEntity(workoutId = wid, exerciseId = "Barbell_Squat", setIndex = 1,
        weightKg = 100.0, reps = 5, restSeconds = 120, fatigue = "SPENT", completedAt = 1100))
    assertEquals("SPENT", wDao.setsFor(wid).single().fatigue)
    assertEquals("稻妻-腿-2026-06-16", wDao.workoutById(wid)!!.name)
}
```

- [ ] **Step 4: 跑驗證**

Run（需模擬器）: `./gradlew :app:connectedDebugAndroidTest --tests '*TrainingDaoTest*'`
Expected: PASS（既有 `seed_from_asset_then_search`、`workout_sets_round_trip` 因 `WorkoutEntity`/`WorkoutSetEntity` 新欄位皆有預設值仍綠）。
另跑 `./gradlew :app:testDebugUnitTest` 確認既有 JVM 全綠。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/data \
        app/src/androidTest/java/com/hamanpaul/healthintegrator/data/TrainingDaoTest.kt
git commit -m "feat(training): Room v2 (nameZh/family/fatigue/workout-name) + family/zh queries"
```

---

## Task 11: 持久化設定（體重 / MET / 地點清單）

**Files:**
- Modify: `settings/TrainingPrefs.kt`
- Test: `app/src/androidTest/java/com/hamanpaul/healthintegrator/settings/TrainingPrefsTest.kt`（新增 instrumented，DataStore 需 context）

- [ ] **Step 1: 寫 instrumented 測試**

```kotlin
package com.hamanpaul.healthintegrator.settings

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.training.session.Locations
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingPrefsTest {
    private val prefs = TrainingPrefs(ApplicationProvider.getApplicationContext())

    @Test fun bodyweight_and_met_defaults_then_set() = runBlocking {
        assertEquals(5.0, prefs.met(), 0.0)          // 預設 MET 5.0
        prefs.setBodyweightKg(80.0); assertEquals(80.0, prefs.bodyweightKg(), 0.0)
        prefs.setMet(6.0); assertEquals(6.0, prefs.met(), 0.0)
    }

    @Test fun locations_default_then_add() = runBlocking {
        assertEquals(Locations.DEFAULTS, prefs.locations())
        prefs.setLocations(Locations.add(prefs.locations(), "公園"))
        assertEquals(true, prefs.locations().contains("公園"))
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — Run（模擬器）: `./gradlew :app:connectedDebugAndroidTest --tests '*TrainingPrefsTest*'`

- [ ] **Step 3: 擴充 TrainingPrefs**

```kotlin
// keys
private val kBodyweight = doublePreferencesKey("bodyweight_kg")
private val kMet = doublePreferencesKey("met")
private val kLocations = stringPreferencesKey("locations") // JSON list

suspend fun bodyweightKg(): Double = context.trainingPrefs.data.first()[kBodyweight] ?: 0.0
suspend fun setBodyweightKg(v: Double) { context.trainingPrefs.edit { it[kBodyweight] = v } }
suspend fun met(): Double = context.trainingPrefs.data.first()[kMet] ?: 5.0
suspend fun setMet(v: Double) { context.trainingPrefs.edit { it[kMet] = v } }

suspend fun locations(): List<String> =
    context.trainingPrefs.data.first()[kLocations]
        ?.let { runCatching { Json.decodeFromString(ListSerializer(String.serializer()), it) }.getOrNull() }
        ?: com.hamanpaul.healthintegrator.training.session.Locations.DEFAULTS

suspend fun setLocations(list: List<String>) {
    context.trainingPrefs.edit { it[kLocations] = Json.encodeToString(ListSerializer(String.serializer()), list) }
}
```

加 imports：`doublePreferencesKey`、`kotlinx.serialization.json.Json`、`ListSerializer`、`String.serializer()`。

- [ ] **Step 4: 跑測試確認通過** — Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/settings/TrainingPrefs.kt \
        app/src/androidTest/java/com/hamanpaul/healthintegrator/settings/TrainingPrefsTest.kt
git commit -m "feat(training): persist bodyweight/MET/locations in TrainingPrefs"
```

---

## Task 12: UI 元件 — FatigueChips / SetTableRow / ExerciseCard

**Files:**
- Create: `ui/training/components/FatigueChips.kt`、`SetTableRow.kt`、`ExerciseCard.kt`

UI 為 adapter 層，以 compile + 後續真機驗為主（無 JVM 單元）。所有純邏輯已在 Task 1–7 測過，這裡只組裝。

- [ ] **Step 1: FatigueChips（5 顆可選 chip）**

```kotlin
package com.hamanpaul.healthintegrator.ui.training.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.hamanpaul.healthintegrator.training.model.Fatigue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FatigueChips(selected: Fatigue?, onSelect: (Fatigue?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Fatigue.entries.forEach { f ->
            FilterChip(
                selected = selected == f,
                onClick = { onSelect(if (selected == f) null else f) },
                label = { Text(f.label) },
            )
        }
    }
}
```
（補 `import androidx.compose.ui.unit.dp`。）

- [ ] **Step 2: SetTableRow（一列：reps | kg | 休息 | 疲勞度）**

可編輯（進行中）與唯讀（檢視）兩態。進行中用 `OutlinedTextField`（reps/kg/rest）+ `FatigueChips`；唯讀用 `Text`。簽名：

```kotlin
@Composable
fun SetTableRow(
    index: Int,
    reps: String, onReps: (String) -> Unit,
    weight: String, onWeight: (String) -> Unit,
    rest: String, onRest: (String) -> Unit,
    fatigue: Fatigue?, onFatigue: (Fatigue?) -> Unit,
    editable: Boolean,
)
```
版面：`Row` 四欄等寬（`Modifier.weight(1f)`），表頭由 `ExerciseCard` 畫（`reps | kg | 休息時間 | 疲勞度`）。

- [ ] **Step 3: ExerciseCard（中文名 + 英文副標 + 摘要 + 可展開 set 表）**

```kotlin
@Composable
fun ExerciseCard(
    exercise: Exercise,
    sets: List<WorkoutSet>,
    unit: WeightUnit,
    expanded: Boolean,
    onToggle: () -> Unit,
    editable: Boolean,
    onAddSet: () -> Unit,
    onHistory: () -> Unit,
    setRows: @Composable () -> Unit, // 由父層注入各 SetTableRow
)
```
內容：標題 `exercise.nameZh`；副標 `exercise.name`（橘色 `Color(0xFFFF9800)`）；摘要 `SetSummary.line(sets, unit)`；點卡片 `onToggle` 展開；展開顯示表頭 + `setRows()` + （editable）「＋ 加組」鈕 + 「參數回顧」`TextButton(onHistory)`。用 `Card`（Material3）。

- [ ] **Step 4: 編譯確認**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL（元件被後續螢幕引用前，先確保可編譯；若未被引用，Kotlin 仍會編譯這些 public composable）。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/ui/training/components
git commit -m "feat(training-ui): exercise card / set-table row / fatigue chips"
```

---

## Task 13: UI 螢幕 — ExercisePicker（按 7 系分組 + 搜尋）

**Files:**
- Create: `ui/training/ExercisePicker.kt`

- [ ] **Step 1: 實作**

```kotlin
@Composable
fun ExercisePicker(repo: TrainingRepository, onPick: (Exercise) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var expandedFamily by remember { mutableStateOf<String?>(null) }
    var familyItems by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var searchItems by remember { mutableStateOf<List<Exercise>>(emptyList()) }

    LaunchedEffect(query) {
        searchItems = if (query.isBlank()) emptyList()
            else withContext(Dispatchers.IO) { repo.searchExercises(query) }
    }
    LaunchedEffect(expandedFamily) {
        val f = expandedFamily ?: return@LaunchedEffect
        familyItems = withContext(Dispatchers.IO) { repo.exercisesByFamily(f) }
    }

    Column {
        OutlinedTextField(query, { query = it }, label = { Text("搜尋動作") }, modifier = Modifier.fillMaxWidth())
        LazyColumn {
            if (query.isBlank()) {
                FamilyClassifier.ALL.forEach { family ->
                    item {
                        Text(family, modifier = Modifier.fillMaxWidth()
                            .clickable { expandedFamily = if (expandedFamily == family) null else family }
                            .padding(12.dp))
                    }
                    if (expandedFamily == family) items(familyItems) { ex ->
                        ExercisePickRow(ex) { onPick(ex) }
                    }
                }
            } else {
                items(searchItems) { ex -> ExercisePickRow(ex) { onPick(ex) } }
            }
        }
    }
}

@Composable
private fun ExercisePickRow(ex: Exercise, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp)) {
        Text(ex.nameZh)
        Text(ex.name, color = Color(0xFFFF9800))
    }
}
```
（補必要 imports：`clickable`、`Color` 等。）

- [ ] **Step 2: 編譯確認** — Run: `./gradlew :app:assembleDebug`，Expected: SUCCESS

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/ui/training/ExercisePicker.kt
git commit -m "feat(training-ui): exercise picker grouped by 7 系 + search"
```

---

## Task 14: UI 螢幕 — NewSessionScreen（地點/部位/日期 → 組名）

**Files:**
- Create: `ui/training/NewSessionScreen.kt`

- [ ] **Step 1: 實作**

狀態：`locations`（從 `TrainingPrefs.locations()`）、`selectedLocation`、`selectedParts`（`Set<String>`，來源 `FamilyClassifier.ALL`）、`dateStr`（`LocalDate.now()` 格式 `yyyy-MM-dd`）、`nameOverride`。
即時預覽名稱 = `nameOverride ?: SessionNaming.compose(selectedLocation, FamilyClassifier.ALL.filter { it in selectedParts }, dateStr)`（部位依固定 7 系順序，確保 `腿胸背` 而非點選順序）。
版面：
- 地點：`FlowRow` of `FilterChip`（單選）+ 「＋ 新增地點」鈕（彈 `AlertDialog` 輸入 → `Locations.add` → `prefs.setLocations`）。
- 部位：`FlowRow` of `FilterChip`（多選 toggle）。
- 名稱預覽 `OutlinedTextField`（可改 → 設 `nameOverride`）。
- 「開始」鈕 → `onStart(previewName)`。

簽名：`@Composable fun NewSessionScreen(prefs: TrainingPrefs, onStart: (String) -> Unit)`。

- [ ] **Step 2: 編譯確認** — Run: `./gradlew :app:assembleDebug`，Expected: SUCCESS

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/ui/training/NewSessionScreen.kt
git commit -m "feat(training-ui): new-session screen (location/parts/date -> name)"
```

---

## Task 15: UI 螢幕 — SessionDetailScreen（統計列 + 動作卡 + set 表 + 結束匯出）

**Files:**
- Create: `ui/training/SessionDetailScreen.kt`
- 參考保留：原 `TrainingUi.kt` 的 `exportGarminStrength` 與結束自動匯出邏輯（搬入此檔或共用 helper）。

- [ ] **Step 1: 實作**

狀態：`workoutId`、`startedAt`、`name`、各動作的 sets（`Map<String, List<WorkoutSet>>` 或扁平 `List<WorkoutSet>` 依 exerciseId 分組）、目前展開的 exerciseId、加組輸入暫存（per exercise）、`exportStatus`、`pendingExport`、自動倒數狀態（沿用原 `RestCountdown` 邏輯）。
組成：
- 標題列：`name`。
- 統計列（`Row` 三欄）：`總動作數`=distinct exerciseId 數；`總訓練量KG`=`Tonnage.session(allSets)`；`總消耗量KCAL`=`Calories.estimate(prefs.met(), prefs.bodyweightKg(), startedAt, now)`（進行中以 now 估，結束以 finishedAt）。
- 動作卡列表：每 distinct exerciseId 一張 `ExerciseCard`，`setRows` 注入該動作的 `SetTableRow`；「加組」呼叫 `repo.addSet`（`setIndex = 該動作現有筆數+1`，帶入上一組值為輸入預設，`fatigue` 由 chip）；自動倒數開啟時記完一組起算（沿用原邏輯）。
- 浮動 `FloatingActionButton`（橘）→ 開 `ExercisePicker`（`onPick` 加入動作到本 session：以「加一張空卡」表示，實際 set 由加組產生）。
- 「結束」鈕：`repo.finishWorkout(id, finishedAt, name)` → 組 `GarminStrengthExport.build(...)` → `exportGarminStrength`（沿用，疲勞度不進 payload）→ 顯示「已匯出待 Garmin 校正 / 待匯出」+「重新匯出」鈕。

簽名：`@Composable fun SessionDetailScreen(repo, prefs, unit, autoCountdown, defaultRest, workoutId, startedAt, name, onPickExercise: () -> Unit, pickedExercise: Exercise?, onFinish: () -> Unit)`（picker 以導覽切換，pickedExercise 回填）。

- [ ] **Step 2: 編譯確認** — Run: `./gradlew :app:assembleDebug`，Expected: SUCCESS

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/ui/training/SessionDetailScreen.kt
git commit -m "feat(training-ui): session detail (stats + cards + set table + export)"
```

---

## Task 16: UI 螢幕 — ExerciseHistoryScreen（參數回顧）+ SettingsScreen + HomeScreen

**Files:**
- Create: `ui/training/ExerciseHistoryScreen.kt`、`SettingsScreen.kt`、`HomeScreen.kt`

- [ ] **Step 1: ExerciseHistoryScreen**

```kotlin
@Composable
fun ExerciseHistoryScreen(repo: TrainingRepository, unit: WeightUnit, exercise: Exercise) {
    var days by remember { mutableStateOf<List<DayHistory>>(emptyList()) }
    LaunchedEffect(exercise.id) {
        val sets = withContext(Dispatchers.IO) { repo.exerciseHistory(exercise.id) }
        days = ExerciseHistoryAgg.byDate(sets, unit, ZoneId.systemDefault())
    }
    Column {
        Text(exercise.nameZh); Text(exercise.name, color = Color(0xFFFF9800))
        LazyColumn { items(days) { d -> Column(Modifier.padding(8.dp)) {
            Text(d.date.toString()); Text(d.summary, color = Color(0xFFFF9800))
        } } }
    }
}
```

- [ ] **Step 2: SettingsScreen**

欄位：體重（`OutlinedTextField` → `prefs.setBodyweightKg`）、MET（→ `setMet`）、kg/lb 切換鈕（沿用原 `WeightUnit` 切換）、自動倒數 toggle（沿用）、地點清單（列出 + 改名/刪除 + 新增；用 `Locations` 純函式 + `prefs.setLocations`）。簽名：`@Composable fun SettingsScreen(prefs: TrainingPrefs, unit, onUnit, autoCountdown, onAutoCountdown)`。

- [ ] **Step 3: HomeScreen**

```kotlin
@Composable
fun HomeScreen(repo: TrainingRepository, unit: WeightUnit, onNew: () -> Unit, onOpen: (Long) -> Unit) {
    var rows by remember { mutableStateOf<List<Triple<Long, String, Double>>>(emptyList()) }
    LaunchedEffect(Unit) {
        rows = withContext(Dispatchers.IO) {
            repo.recentWorkouts().map { Triple(it.id, it.name ?: "(未命名)", repo.sessionTonnage(it.id)) }
        }
    }
    Scaffold(floatingActionButton = { FloatingActionButton(onClick = onNew) { Text("＋") } }) { pad ->
        LazyColumn(Modifier.padding(pad)) {
            items(rows) { (id, name, tonnage) ->
                Column(Modifier.fillMaxWidth().clickable { onOpen(id) }.padding(12.dp)) {
                    Text(name); Text("訓練量 ${tonnage} kg", color = Color(0xFFFF9800))
                }
            }
        }
    }
}
```
（`repo.recentWorkouts()` = `workoutDao.allWorkouts().map { it.toDomainShallow() }` 或直接回 `List<WorkoutEntity>`；補一個 repo 方法回 id+name+startedAt。）

- [ ] **Step 4: 編譯確認** — Run: `./gradlew :app:assembleDebug`，Expected: SUCCESS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/ui/training/ExerciseHistoryScreen.kt \
        app/src/main/java/com/hamanpaul/healthintegrator/ui/training/SettingsScreen.kt \
        app/src/main/java/com/hamanpaul/healthintegrator/ui/training/HomeScreen.kt
git commit -m "feat(training-ui): history / settings / home screens"
```

---

## Task 17: 導覽整合（TrainingRoot 重寫）+ 移除舊 TrainingUi 內容

**Files:**
- Rewrite: `ui/training/TrainingRoot.kt`（取代原 `TrainingUi.kt` 的 `TrainingRoot`/`LibraryTab`/`SessionTab`/`TrendsTab`）
- Delete or 清空: `ui/training/TrainingUi.kt`（把仍要用的 `exportGarminStrength` 搬到 SessionDetailScreen 或 `ui/training/Export.kt`）
- Modify: `MainActivity.kt`（沿用「體脂同步 / 重訓」切換，重訓改指向新 `TrainingRoot`）

- [ ] **Step 1: 定義導覽狀態 + 串接螢幕**

```kotlin
private sealed interface Screen {
    data object Home : Screen
    data object New : Screen
    data class Detail(val id: Long, val startedAt: Long, val name: String) : Screen
    data object Picker : Screen
    data class History(val exercise: Exercise) : Screen
    data object Settings : Screen
}
```
`TrainingRoot`：`remember` repo/prefs/unit/autoCountdown/defaultRest（沿用原 seed `LaunchedEffect` + prefs 載入）。以 `var screen by remember { mutableStateOf<Screen>(Screen.Home) }` 切換；`Scaffold` topBar 放返回 + 設定入口。Detail ↔ Picker 間用一個 `var pickedExercise` 回填、`var currentDetail` 暫存進行中的 workout 資訊。

- [ ] **Step 2: 接每個螢幕的 callback**

- Home `onNew` → `New`；`onOpen(id)` → 載入該 workout（`repo.workoutById`）→ `Detail`。
- New `onStart(name)` → `repo.startWorkout(now, name)` → `Detail(id, now, name)`。
- Detail `onPickExercise` → `Picker`；`onFinish` → 匯出後回 `Home`。
- Picker `onPick(ex)` → 設 `pickedExercise` → 回 `Detail`。
- Detail 卡片 `onHistory(ex)` → `History(ex)`。

- [ ] **Step 3: 清掉舊檔**

刪 `TrainingUi.kt` 內的舊 `TrainingRoot`/`LibraryTab`/`SessionTab`/`TrendsTab`（`exportGarminStrength` 搬到 `ui/training/Export.kt`）。確保無重複宣告。

- [ ] **Step 4: 編譯確認** — Run: `./gradlew :app:assembleDebug`，Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/ui/training app/src/main/java/com/hamanpaul/healthintegrator/MainActivity.kt
git commit -m "feat(training-ui): wire navigation (home/new/detail/picker/history/settings)"
```

---

## Task 18: 全量驗證 + 收尾（policy / CHANGELOG）

- [ ] **Step 1: JVM 單元全綠**

Run: `source ~/android-dev/env.sh && ./gradlew :app:testDebugUnitTest`
Expected: 既有 28 + 新增（FamilyClassifier/Fatigue/Calories/SessionNaming/Locations/SetSummary/ExerciseHistoryAgg/ExerciseJson）全綠。

- [ ] **Step 2: assembleDebug 綠**

Run: `./gradlew :app:assembleDebug`，Expected: BUILD SUCCESSFUL

- [ ] **Step 3: 模擬器 instrumented**

Run: `./gradlew :app:connectedDebugAndroidTest`
Expected: `TrainingDaoTest`（seed 873 有 nameZh/family、fatigue/name round-trip）、`TrainingPrefsTest`、既有 instrumented 全綠。

- [ ] **Step 4: CHANGELOG [Unreleased] 補實作條目**

於 `## [Unreleased]` 的 `### Added`/`### Fixed` 加：本案重訓 UX 重做（動作庫繁中化+7 系、session 名稱+疲勞度五級對應 RIR、選擇式命名+地點 CRUD、體重/MET 估 KCAL、參數回顧、MOHOT 式 UI；契約不變、疲勞度只存本地）。

- [ ] **Step 5: policy_check**

Run: `python3 -m policy_check --repo .`
Expected: 無 failure（分支 `feature/training-ux-mohot-redesign`、CHANGELOG 有條目、agent files 未動）。

- [ ] **Step 6: Commit**

```bash
git add CHANGELOG.md
git commit -m "docs(changelog): training UX redesign (training-core v2)"
```

---

## Self-Review（spec 覆蓋對照）

- **動作庫保留全部 + 全繁中 + 7 系** → Task 1（FamilyClassifier）、Task 8（nameZh/family parse）、Task 9（繁中庫產生）、Task 10（seed/查詢）。✓
- **每組疲勞度（五級↔RIR、可空、只存本地）** → Task 2（Fatigue）、Task 8/10（model/Room）、Task 12（chips）、Task 15（不進匯出，沿用 `GarminStrengthExport`）。✓
- **`{地點}-{部位}-{日期}` 選擇式命名 + 地點 CRUD** → Task 4（SessionNaming）、Task 5（Locations）、Task 11（持久化）、Task 14（NewSessionScreen）。✓
- **KCAL 由體重+MET 手填** → Task 3（Calories）、Task 11（prefs）、Task 15（統計列）、Task 16（SettingsScreen）。✓
- **MOHOT session 明細（統計列/動作卡/set 表/摘要）** → Task 6（SetSummary）、Task 12（components）、Task 15（detail）。✓
- **參數回顧** → Task 7（agg）、Task 16（screen）。✓
- **動作 picker 按系** → Task 13。✓
- **契約不變** → Task 15 沿用既有匯出；`exercise_id`=既有 slug（Task 9 不改 id）。✓
- **導覽/首頁** → Task 16（Home）、Task 17（wiring）。✓

**Placeholder scan：** 無 TBD/TODO；純核心步驟皆附完整 test+impl 程式；UI 步驟附簽名+關鍵程式+版面規格（adapter 層，邏輯已於 Task 1–7 測過）。
**型別一致：** `FamilyClassifier.classify/ALL`、`Fatigue.label/rir`、`Calories.estimate`、`SessionNaming.compose`、`Locations.add/rename/remove/DEFAULTS`、`SetSummary.line`、`ExerciseHistoryAgg.byDate/DayHistory`、`repo.exercisesByFamily/searchExercises/exerciseHistory/startWorkout(name)/finishWorkout(name)`、`TrainingPrefs.bodyweightKg/met/locations` 跨 task 一致。
