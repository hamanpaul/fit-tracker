# Picker History Browse + Added-Count Badge Implementation Plan

> **For agentic workers:** 依 task 順序逐一執行，每個 checkbox step 完成後勾選。TDD：紅燈先行。

**Goal:** 解 issue #15——ExercisePicker 新增「歷史」瀏覽維度（已完課 workout 用過的動作，最近優先＋上次摘要），並讓 `+N` 計數器進場時以當前 workout 既有 action 卡數 seed（跨 picker 開關持久）。

**Architecture:** Android App（`health-integrator`）採 clean-core / adapter 分層：pure-JVM 聚合邏輯（`training/history/`）可直接單元測試；Room DAO（`data/db/`）→ Repository（`data/`）→ Compose UI（`ui/training/`）。本 change 全 additive：一條新 DAO join 查詢、一個新 pure 聚合檔、picker UI 加一個瀏覽分頁與兩個參數。無 DB schema/版本變更、無 migration。

**Tech Stack:** Kotlin 2.0.20 / Jetpack Compose（BOM 2024.09.02）/ Room 2.6.1 / JUnit4（JVM + AndroidJUnit4 instrumented）/ Gradle 8.11.1 / AGP 8.9.1 / compileSdk 36。

## Global Constraints

- 工作目錄：git worktree，指令：`git -C /home/paul_chen/prj_pri/health-integrator fetch origin && git -C /home/paul_chen/prj_pri/health-integrator worktree add <WT> -b feature/<slug> origin/main`（本 plan 指定值：`<WT>` = `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history`，`<slug>` = `picker-history-badge`）。所有後續指令在 `<WT>` 內執行。
- 本 plan 檔在 `/home/paul_chen/prj_pri/health-integrator/docs/superpowers/plans/`（main 工作樹、尚未 commit）。第一個 task 的第一步：`cp` 本 plan 檔到 `<WT>/docs/superpowers/plans/` 並 `git add` + commit（`docs(plan): ...`）。
- Gradle 前先 `source ~/android-dev/env.sh`；驗證指令 `./gradlew :app:testDebugUnitTest` 與 `:app:assembleDebug`（instrumented 測試寫好並確保 `:app:assembleDebugAndroidTest` 可編譯即可，不需啟模擬器——orchestrator 會在 review 時跑）。
- `CHANGELOG.md [Unreleased]` 必須有對應 entry（R-09；`**/*.md` 也算 code path）。
- PR：title 走 `^(feat|fix|docs|refactor|test|build|ci|chore)(\(scope小寫\))?: subject`；body 用 `.github/pull_request_template.md` 七個 checkbox 全勾（附勾選理由）；提及 issue 一律用 `Closes #N`（R-17）；結尾加「🤖 Generated with GitHub Copilot CLI」。開 PR 後停手，不 merge（orchestrator 負責 review 與 merge）。
- 政策紅線：不得動 `policy_version`、`.paul-project.yml`、`AGENTS.md`/`GEMINI.md`/`.github/copilot-instructions.md` 的政策段、`CLAUDE.md` 政策段；不得直接 commit main；`python3 -m policy_check --repo .` 必須 fail: 0。
- openspec CLI 可用（1.4.1）。需要 openspec change 的 plan：建 `openspec/changes/<change-id>/`（proposal.md、tasks.md、specs/<capability>/spec.md delta），`openspec validate <change-id> --strict` 必須過；實作完成後在同一 branch 執行 `openspec archive <change-id> --yes`（P4 慣例：archive 併在同一 PR）。參考結構：`openspec/changes/archive/2026-06-29-2026-06-30-training-list-polish/`。
- 每個 task 結束時 `./gradlew :app:testDebugUnitTest :app:assembleDebug` 都必須綠（前輪教訓：只跑 assembleDebug 曾漏掉 unit-test break）。
- 本 change 明確 OUT（不做）：Apply-historical 組數預填（redesign 設計文件列 OUT）、HISTORY 分頁內搜尋框、DB schema/版本變更、含 0-set action 的歷史（只有實際記過組的動作才算「用過」）。

---

### Task 1: Worktree 建立 + plan 檔入庫 + baseline 驗證

**Files:**
- Create（copy 進 worktree）: `docs/superpowers/plans/2026-07-07-picker-history-badge.md`

**Interfaces:** 無程式介面。產出：worktree `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history`（branch `feature/picker-history-badge`，基於 `origin/main`），供後續所有 task 使用。

- [ ] **Step 1：建 worktree。**
```bash
git -C /home/paul_chen/prj_pri/health-integrator fetch origin
git -C /home/paul_chen/prj_pri/health-integrator worktree add /home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history -b feature/picker-history-badge origin/main
```
預期輸出含 `Preparing worktree (new branch 'feature/picker-history-badge')`。
- [ ] **Step 2：複製本 plan 檔進 worktree 並 commit。**
```bash
cp /home/paul_chen/prj_pri/health-integrator/docs/superpowers/plans/2026-07-07-picker-history-badge.md /home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history/docs/superpowers/plans/
cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history
git add docs/superpowers/plans/2026-07-07-picker-history-badge.md
git commit -m "docs(plan): picker history browse + added-count badge implementation plan (issue #15)"
```
- [ ] **Step 3：baseline build 綠燈確認（起點健康檢查）。**
```bash
cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history && source ~/android-dev/env.sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
預期 `BUILD SUCCESSFUL`。若紅，停手回報，不要繼續。

---

### Task 2: OpenSpec change scaffold + validate

**Files:**
- Create: `openspec/changes/2026-07-07-picker-history-badge/proposal.md`
- Create: `openspec/changes/2026-07-07-picker-history-badge/tasks.md`
- Create: `openspec/changes/2026-07-07-picker-history-badge/specs/training-core/spec.md`

**Interfaces:** 無程式介面。delta 對象：`openspec/specs/training-core/spec.md:180-193` 的既有 requirement「Multi-add exercise picker with movement-pattern browse」（MODIFIED，requirement 名稱必須逐字一致，archive 時才對得上 baseline）。

- [ ] **Step 1：建目錄並寫 `proposal.md`**（完整內容如下）：
```bash
mkdir -p /home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history/openspec/changes/2026-07-07-picker-history-badge/specs/training-core
```
`openspec/changes/2026-07-07-picker-history-badge/proposal.md`：
```markdown
## Why

實機使用回饋（issue #15）：加動作 picker 缺「歷史」瀏覽維度，無法快速找回用過的動作；且 `+N` 計數是 picker-local state，每次重開 picker 歸零，看不出當前 workout 已加入哪些動作。MoHot 的搜尋清單有「停留、可累加的 +N」標記（`docs/superpowers/specs/2026-06-29-mohot-training-list-analysis.md` S5），本 change 補齊這兩個缺口。

## What Changes

- `WorkoutDao` 新增 `setsFromFinishedWorkouts()`：join `workouts`、`finishedAt IS NOT NULL`、`ORDER BY completedAt DESC`，單一 SQL 無 N+1；`TrainingRepository` 新增 `finishedSets(): List<WorkoutSet>`。
- 新 pure-JVM `training/history/ExerciseUsageAgg`：`recentFirst(sets, unit, zone)` 產出 `UsedExercise(exerciseId, lastUsedDate, lastSummary)`（每動作最近使用日 + 該日 `SetSummary.line` 摘要，新到舊）；`actionCountsByExercise(actions)` 供 `+N` seed。
- `ExercisePicker`：`BrowseMode` 加 `HISTORY`（「歷史」chip）；歷史列以 `ExercisePickRow` 第三行顯示「最近使用日 · 上次摘要」；新增 `workoutId`/`unit` 參數，進場以 `repo.actionsForWorkout` 經 `actionCountsByExercise` seed `addedCount`（本地累加邏輯不變）。
- `TrainingRoot`：`Screen.Picker` 分支傳入 `workoutId`（null-guard 仿 `Screen.Detail`）與 `unit`。
- 無 DB schema/版本變更、無 migration。

## Out of Scope

- Apply-historical 組數預填（redesign 設計文件明列 OUT；`UsedExercise` 的 last-day 結構已留好未來擴充點）。
- HISTORY 分頁內搜尋框（SEARCH 分頁已涵蓋全庫搜尋）。
- 含 0-set action 的歷史（只有實際記過組的動作才算「用過」）。
- Known limitation：歷史日期以 `completedAt` 為準；補記舊日 workout 時（CreateWorkout 選過去日期）`completedAt` 是輸入當下時間，歷史日期會偏新。

## Capabilities

### Modified Capabilities
- `training-core`：Multi-add exercise picker 增加「歷史」瀏覽維度（已完課 workout 用過的動作），且 `+N` 計數器以當前 workout 既有 action 卡數 seed（跨 picker 開關持久）。
```
- [ ] **Step 2：寫 `tasks.md`**（完整內容）：
```markdown
## 1. 資料層

- [ ] 1.1 `WorkoutDao.setsFromFinishedWorkouts()`（join workouts、finished-only、completedAt DESC，單一 SQL）
- [ ] 1.2 `TrainingRepository.finishedSets(): List<WorkoutSet>`
- [ ] 1.3 instrumented `WorkoutDaoFinishedSetsTest`（finished-only join + DESC 排序）

## 2. Pure-JVM 聚合

- [ ] 2.1 `ExerciseUsageAgg.recentFirst` + `UsedExercise`（JVM TDD 5 案：空、最近優先、摘要只含最後一天、tie-break 決定性、跨 zone 日界）
- [ ] 2.2 `ExerciseUsageAgg.actionCountsByExercise`（JVM TDD 2 案：空、重複動作卡計數）

## 3. UI

- [ ] 3.1 `ExercisePicker`：`BrowseMode.HISTORY` +「歷史」chip + 歷史列第三行摘要
- [ ] 3.2 `ExercisePicker` 新增 `workoutId`/`unit` 參數 + `addedCount` seed；`TrainingRoot.Screen.Picker` 接線

## 4. 驗證

- [ ] 4.1 `./gradlew :app:testDebugUnitTest` 全綠
- [ ] 4.2 `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest` 綠（instrumented 由 orchestrator review 時跑）
- [ ] 4.3 `openspec validate 2026-07-07-picker-history-badge --strict` 通過
- [ ] 4.4 `CHANGELOG.md [Unreleased]` entry + `python3 -m policy_check --repo .` fail: 0 + PR template 全勾
```
- [ ] **Step 3：寫 spec delta `specs/training-core/spec.md`**（完整內容；requirement 名稱與 baseline `openspec/specs/training-core/spec.md:180` 逐字一致）：
```markdown
## MODIFIED Requirements

### Requirement: Multi-add exercise picker with movement-pattern browse
App SHALL 提供多加動作 picker：可用 `+N` 計數器重複選同一動作（允許重複，停留清單），按「完成」才返回；提供「動作型態」movement-pattern（推/拉/下肢/核心/其他）瀏覽分頁，與搜尋 + 系-family 並列；並 SHALL 提供「歷史」瀏覽分頁，列出已完課（`finishedAt` 非 null）workout 中實際記過組的動作（每列含最近使用日與該日組數摘要，依最近使用新到舊排序）；`+N` 計數器進場時 SHALL 以當前 workout 既有 action 卡數 seed，使其跨 picker 開關持久。

#### Scenario: 多加 +N 計數器
- **WHEN** 使用者在 ExercisePicker 連續點同一動作
- **THEN** 該動作 `+N` 計數器累加（N ≥ 1），picker 停留清單不自動返回

#### Scenario: +N 以當前 workout 既有動作 seed
- **WHEN** 使用者已在本 workout 加入某動作 2 張卡，關閉 picker 後再重新開啟
- **THEN** 該動作顯示 `+2`（由 `repo.actionsForWorkout` 經 `ExerciseUsageAgg.actionCountsByExercise` seed），再點一下顯示 `+3`

#### Scenario: 完成才返回
- **WHEN** 使用者按「完成」
- **THEN** 所有選中動作（含重複數量）一次傳回呼叫方，picker 關閉

#### Scenario: movement-pattern 瀏覽
- **WHEN** 使用者切換至「動作型態」分頁
- **THEN** 依 MovementPattern（推/拉/下肢/核心/其他）分組呈現動作清單，可搭配搜尋

#### Scenario: 歷史瀏覽維度
- **WHEN** 使用者切換至「歷史」分頁
- **THEN** 列出已完課 workout 中實際記過組的動作，每列含 nameZh、英文名、第三行「最近使用日 · 該日摘要」（`SetSummary.line` MoHot 格式），依最近使用新到舊排序；進行中 workout 與 0-set action 不列入
```
- [ ] **Step 4：validate。**
```bash
cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history
openspec validate 2026-07-07-picker-history-badge --strict
```
預期輸出含 `valid`、無 error。若報 requirement 對不上，逐字比對 baseline `openspec/specs/training-core/spec.md:180` 的 requirement 標題。
- [ ] **Step 5：commit。**
```bash
git add openspec/changes/2026-07-07-picker-history-badge
git commit -m "docs(openspec): add picker-history-badge change proposal + training-core delta (issue #15)"
```

---

### Task 3: Pure-JVM `ExerciseUsageAgg.recentFirst`（歷史聚合，TDD）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/history/ExerciseUsageAgg.kt`
- Test（Create）: `app/src/test/java/com/hamanpaul/healthintegrator/training/history/ExerciseUsageAggTest.kt`

**Interfaces:**
- Consumes：`SetSummary.line(sets: List<WorkoutSet>, unit: WeightUnit): String`（`training/calc/SetSummary.kt:8`，格式 `N sets/ X~Y kg/ A~B reps/r W~V sec`）；`WorkoutSet(exerciseId: String, setIndex: Int, weightKg: Double, reps: Int, restSeconds: Int? = null, fatigue: Fatigue? = null, completedAt: Long = 0L, id: Long = 0L)`（`training/model/WorkoutSet.kt`）；`WeightUnit`（`training/model/WeightUnit.kt`）。
- Produces（後續 Task 5/6 依賴）：
```kotlin
package com.hamanpaul.healthintegrator.training.history

data class UsedExercise(val exerciseId: String, val lastUsedDate: LocalDate, val lastSummary: String)

object ExerciseUsageAgg {
    fun recentFirst(sets: List<WorkoutSet>, unit: WeightUnit, zone: ZoneId): List<UsedExercise>
}
```

- [ ] **Step 1：寫失敗測試** `app/src/test/java/com/hamanpaul/healthintegrator/training/history/ExerciseUsageAggTest.kt`（完整檔案）：
```kotlin
package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ExerciseUsageAggTest {
    private val jul1 = LocalDate.of(2026, 7, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private val jul2 = LocalDate.of(2026, 7, 2).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun set(ex: String, w: Double, reps: Int, at: Long) =
        WorkoutSet(ex, 1, w, reps, restSeconds = 90, completedAt = at)

    @Test fun empty_in_empty_out() {
        assertEquals(
            emptyList<UsedExercise>(),
            ExerciseUsageAgg.recentFirst(emptyList(), WeightUnit.KG, ZoneOffset.UTC),
        )
    }

    @Test fun most_recently_used_exercise_first() {
        val sets = listOf(set("squat", 60.0, 8, jul1), set("bench", 40.0, 10, jul2))
        val out = ExerciseUsageAgg.recentFirst(sets, WeightUnit.KG, ZoneOffset.UTC)
        assertEquals(listOf("bench", "squat"), out.map { it.exerciseId })
        assertEquals(LocalDate.of(2026, 7, 2), out[0].lastUsedDate)
        assertEquals(LocalDate.of(2026, 7, 1), out[1].lastUsedDate)
    }

    @Test fun summary_covers_only_the_last_day() {
        val sets = listOf(
            set("squat", 60.0, 8, jul1),
            set("squat", 60.0, 8, jul1 + 1000),
            set("squat", 100.0, 5, jul2),
        )
        val out = ExerciseUsageAgg.recentFirst(sets, WeightUnit.KG, ZoneOffset.UTC)
        assertEquals(1, out.size)
        assertEquals(LocalDate.of(2026, 7, 2), out[0].lastUsedDate)
        assertEquals("1 sets/ 100 kg/ 5 reps/r 90 sec", out[0].lastSummary) // 不混 jul1 的 2 組
    }

    @Test fun equal_timestamp_tie_break_is_deterministic_by_exercise_id() {
        val sets = listOf(set("b-bench", 40.0, 10, jul1), set("a-squat", 60.0, 8, jul1))
        val out = ExerciseUsageAgg.recentFirst(sets, WeightUnit.KG, ZoneOffset.UTC)
        assertEquals(listOf("a-squat", "b-bench"), out.map { it.exerciseId })
    }

    @Test fun zone_shifts_day_boundary() {
        // 2026-07-01 23:00 UTC == 2026-07-02 07:00 Asia/Taipei (UTC+8)
        val at = LocalDate.of(2026, 7, 1).atStartOfDay(ZoneOffset.UTC).plusHours(23).toInstant().toEpochMilli()
        val one = listOf(set("squat", 60.0, 8, at))
        val outUtc = ExerciseUsageAgg.recentFirst(one, WeightUnit.KG, ZoneOffset.UTC)
        val outTpe = ExerciseUsageAgg.recentFirst(one, WeightUnit.KG, ZoneId.of("Asia/Taipei"))
        assertEquals(LocalDate.of(2026, 7, 1), outUtc[0].lastUsedDate)
        assertEquals(LocalDate.of(2026, 7, 2), outTpe[0].lastUsedDate)
    }
}
```
- [ ] **Step 2：跑測試確認紅燈。**
```bash
cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history && source ~/android-dev/env.sh
./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.history.ExerciseUsageAggTest"
```
預期：`compileDebugUnitTestKotlin` 失敗、`Unresolved reference 'ExerciseUsageAgg'` / `'UsedExercise'`，`BUILD FAILED`（＝紅燈）。
- [ ] **Step 3：最小實作** `app/src/main/java/com/hamanpaul/healthintegrator/training/history/ExerciseUsageAgg.kt`（完整檔案；`actionCountsByExercise` 於 Task 4 才加入）：
```kotlin
package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.calc.SetSummary
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** picker「歷史」維度的一列：動作 × 最近使用日 × 該日 MoHot 摘要。 */
data class UsedExercise(
    val exerciseId: String,
    val lastUsedDate: LocalDate,
    val lastSummary: String,
)

object ExerciseUsageAgg {
    /**
     * 已完課 sets → 每動作一列（最近使用日 + 該日 SetSummary.line 摘要），新到舊。
     * 排序：max completedAt DESC，tie-break exerciseId ASC（決定性）。
     */
    fun recentFirst(sets: List<WorkoutSet>, unit: WeightUnit, zone: ZoneId): List<UsedExercise> =
        sets.groupBy { it.exerciseId }
            .map { (exerciseId, exSets) ->
                val lastAt = exSets.maxOf { it.completedAt }
                val lastDate = toDate(lastAt, zone)
                val lastDaySets = exSets.filter { toDate(it.completedAt, zone) == lastDate }
                Entry(UsedExercise(exerciseId, lastDate, SetSummary.line(lastDaySets, unit)), lastAt)
            }
            .sortedWith(compareByDescending<Entry> { it.lastAt }.thenBy { it.used.exerciseId })
            .map { it.used }

    private data class Entry(val used: UsedExercise, val lastAt: Long)

    private fun toDate(epochMilli: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMilli).atZone(zone).toLocalDate()
}
```
- [ ] **Step 4：綠燈。**
```bash
./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.history.ExerciseUsageAggTest"
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
預期兩次皆 `BUILD SUCCESSFUL`（5 案全過 + 全量回歸綠）。
- [ ] **Step 5：commit。**
```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/training/history/ExerciseUsageAgg.kt app/src/test/java/com/hamanpaul/healthintegrator/training/history/ExerciseUsageAggTest.kt
git commit -m "feat(training): ExerciseUsageAgg.recentFirst pure aggregation for picker history (issue #15)"
```

---

### Task 4: Pure-JVM `actionCountsByExercise`（+N seed，TDD）

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/training/history/ExerciseUsageAgg.kt`（Task 3 產物；在 `recentFirst` 之後、`private data class Entry` 之前插入新函式）
- Test（Create）: `app/src/test/java/com/hamanpaul/healthintegrator/training/history/ActionCountsByExerciseTest.kt`

**Interfaces:**
- Consumes：`WorkoutExercise(id: Long = 0L, workoutId: Long, exerciseId: String, actionIndex: Int, sets: List<WorkoutSet> = emptyList())`（`training/model/WorkoutExercise.kt`）。
- Produces（Task 6 依賴）：
```kotlin
// object ExerciseUsageAgg 內
fun actionCountsByExercise(actions: List<WorkoutExercise>): Map<String, Int>
```

- [ ] **Step 1：寫失敗測試** `app/src/test/java/com/hamanpaul/healthintegrator/training/history/ActionCountsByExerciseTest.kt`（完整檔案）：
```kotlin
package com.hamanpaul.healthintegrator.training.history

import com.hamanpaul.healthintegrator.training.model.WorkoutExercise
import org.junit.Assert.assertEquals
import org.junit.Test

class ActionCountsByExerciseTest {
    private fun action(id: Long, ex: String) =
        WorkoutExercise(id = id, workoutId = 1L, exerciseId = ex, actionIndex = id.toInt())

    @Test fun empty_in_empty_out() {
        assertEquals(emptyMap<String, Int>(), ExerciseUsageAgg.actionCountsByExercise(emptyList()))
    }

    @Test fun counts_duplicate_action_cards_per_exercise() {
        val actions = listOf(action(1, "squat"), action(2, "squat"), action(3, "bench"))
        assertEquals(
            mapOf("squat" to 2, "bench" to 1),
            ExerciseUsageAgg.actionCountsByExercise(actions),
        )
    }
}
```
- [ ] **Step 2：跑測試確認紅燈。**
```bash
cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history && source ~/android-dev/env.sh
./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.history.ActionCountsByExerciseTest"
```
預期：compile 失敗、`Unresolved reference 'actionCountsByExercise'`，`BUILD FAILED`（＝紅燈）。
- [ ] **Step 3：最小實作。** 在 `ExerciseUsageAgg.kt` 的 `object ExerciseUsageAgg` 內、`private data class Entry` 之前，插入：
```kotlin
    /** 當前 workout 既有 action 卡 → exerciseId → 卡數（picker +N badge seed）。 */
    fun actionCountsByExercise(actions: List<WorkoutExercise>): Map<String, Int> =
        actions.groupingBy { it.exerciseId }.eachCount()
```
並在檔頭 import 區加上：
```kotlin
import com.hamanpaul.healthintegrator.training.model.WorkoutExercise
```
- [ ] **Step 4：綠燈。**
```bash
./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.history.ActionCountsByExerciseTest"
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
預期兩次皆 `BUILD SUCCESSFUL`。
- [ ] **Step 5：commit。**
```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/training/history/ExerciseUsageAgg.kt app/src/test/java/com/hamanpaul/healthintegrator/training/history/ActionCountsByExerciseTest.kt
git commit -m "feat(training): actionCountsByExercise pure seed for picker +N badge (issue #15)"
```

---

### Task 5: `WorkoutDao.setsFromFinishedWorkouts` + `repo.finishedSets`（instrumented 紅燈先行）

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutDao.kt`（現檔 57 行；在 `historyFor`（:18-19）之後插入新查詢）
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/TrainingRepository.kt`（現檔 126 行；在 `exerciseHistory`/`exercisePr`（:61-65）之後插入新方法）
- Test（Create）: `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/WorkoutDaoFinishedSetsTest.kt`

**Interfaces:**
- Consumes：`WorkoutEntity(id, startedAt, finishedAt: Long?, note, name?, subject?, colorLabel?, scheduledDate?)`（`data/db/WorkoutEntity.kt`）；`WorkoutSetEntity(id, workoutId, exerciseId, setIndex, weightKg, reps, restSeconds, fatigue, completedAt, workoutExerciseId)`（`data/db/WorkoutSetEntity.kt`）；既有 private mapper `WorkoutSetEntity.toDomain()`（`TrainingRepository.kt:115-120`）。
- Produces（Task 6 依賴）：
```kotlin
// WorkoutDao
fun setsFromFinishedWorkouts(): List<WorkoutSetEntity>

// TrainingRepository
fun finishedSets(): List<WorkoutSet>
```

- [ ] **Step 1：寫失敗測試** `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/WorkoutDaoFinishedSetsTest.kt`（完整檔案，模式比照既有 `WorkoutExerciseDaoTest.kt`）：
```kotlin
package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.data.db.WorkoutEntity
import com.hamanpaul.healthintegrator.data.db.WorkoutSetEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutDaoFinishedSetsTest {
    private lateinit var db: AppDatabase
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    @Test fun returns_only_sets_from_finished_workouts_newest_first() {
        val dao = db.workoutDao()
        val finished = dao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = 2000, note = null))
        val ongoing = dao.insertWorkout(WorkoutEntity(startedAt = 3000, finishedAt = null, note = null))
        dao.insertSet(WorkoutSetEntity(workoutId = finished, exerciseId = "squat", setIndex = 1, weightKg = 60.0, reps = 8, restSeconds = 90, completedAt = 1100))
        dao.insertSet(WorkoutSetEntity(workoutId = finished, exerciseId = "bench", setIndex = 1, weightKg = 40.0, reps = 10, restSeconds = 60, completedAt = 1500))
        dao.insertSet(WorkoutSetEntity(workoutId = ongoing, exerciseId = "deadlift", setIndex = 1, weightKg = 100.0, reps = 5, restSeconds = 120, completedAt = 3100))
        val out = dao.setsFromFinishedWorkouts()
        // 進行中 workout 的 deadlift 不得出現；completedAt DESC → bench(1500) 在 squat(1100) 前
        assertEquals(listOf("bench", "squat"), out.map { it.exerciseId })
    }

    @Test fun empty_when_no_finished_workouts() {
        val dao = db.workoutDao()
        val ongoing = dao.insertWorkout(WorkoutEntity(startedAt = 1000, finishedAt = null, note = null))
        dao.insertSet(WorkoutSetEntity(workoutId = ongoing, exerciseId = "squat", setIndex = 1, weightKg = 60.0, reps = 8, restSeconds = 90, completedAt = 1100))
        assertEquals(0, dao.setsFromFinishedWorkouts().size)
    }
}
```
- [ ] **Step 2：確認紅燈（compile 失敗即紅——instrumented 不啟模擬器）。**
```bash
cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history && source ~/android-dev/env.sh
./gradlew :app:assembleDebugAndroidTest
```
預期：`compileDebugAndroidTestKotlin` 失敗、`Unresolved reference 'setsFromFinishedWorkouts'`，`BUILD FAILED`（＝紅燈）。
- [ ] **Step 3：實作 DAO。** 在 `WorkoutDao.kt` 的 `historyFor`（:18-19）之後插入：
```kotlin
    /** 已完課（finishedAt 非 null）workout 的全部 sets，completedAt 新到舊——picker「歷史」維度資料源；單一 SQL 無 N+1。 */
    @Query("SELECT ws.* FROM workout_sets ws INNER JOIN workouts w ON w.id = ws.workoutId WHERE w.finishedAt IS NOT NULL ORDER BY ws.completedAt DESC")
    fun setsFromFinishedWorkouts(): List<WorkoutSetEntity>
```
- [ ] **Step 4：實作 Repository。** 在 `TrainingRepository.kt` 的 `exercisePr`（:64-65）之後插入：
```kotlin
    /** 已完課 workout 的全部 sets（picker「歷史」維度），completedAt 新到舊。 */
    fun finishedSets(): List<WorkoutSet> = workoutDao.setsFromFinishedWorkouts().map { it.toDomain() }
```
- [ ] **Step 5：綠燈（編譯層）。**
```bash
./gradlew :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:assembleDebug
```
預期 `BUILD SUCCESSFUL`（Room 註解處理器驗證 SQL；instrumented 測試執行由 orchestrator 於 review 時在模擬器跑）。
- [ ] **Step 6：commit。**
```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutDao.kt app/src/main/java/com/hamanpaul/healthintegrator/data/TrainingRepository.kt app/src/androidTest/java/com/hamanpaul/healthintegrator/data/WorkoutDaoFinishedSetsTest.kt
git commit -m "feat(training): WorkoutDao.setsFromFinishedWorkouts + repo.finishedSets finished-only join (issue #15)"
```

---

### Task 6: UI 接線——picker HISTORY 分頁 + `+N` seed + TrainingRoot 傳參

**Files:**
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/ExercisePicker.kt`（全檔重寫，現檔 :1-171）
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/TrainingRoot.kt`（:172-182 `Screen.Picker` 分支）

**Interfaces:**
- Consumes：Task 3 `ExerciseUsageAgg.recentFirst(sets, unit, zone): List<UsedExercise>`；Task 4 `ExerciseUsageAgg.actionCountsByExercise(actions): Map<String, Int>`；Task 5 `repo.finishedSets(): List<WorkoutSet>`；既有 `repo.actionsForWorkout(workoutId: Long): List<WorkoutExercise>`（`TrainingRepository.kt:99-106`）與 `repo.exercisesByIds(ids: List<String>): List<Exercise>`（`TrainingRepository.kt:29-30`）。
- Produces（呼叫端 TrainingRoot 依賴的新簽名）：
```kotlin
@Composable
fun ExercisePicker(
    repo: TrainingRepository,
    workoutId: Long,
    unit: WeightUnit,
    onAdd: (Exercise) -> Unit,
    onDone: () -> Unit,
)
```
（設計註記：`unit: WeightUnit` 為必要新參數——歷史摘要 `SetSummary.line` 需以使用者目前單位顯示，比照 `ExerciseHistoryScreen(repo, unit, exercise)` 慣例。）

- [ ] **Step 1：全檔重寫 `ExercisePicker.kt`**（完整內容）：
```kotlin
package com.hamanpaul.healthintegrator.ui.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.training.history.ExerciseUsageAgg
import com.hamanpaul.healthintegrator.training.history.UsedExercise
import com.hamanpaul.healthintegrator.training.library.FamilyClassifier
import com.hamanpaul.healthintegrator.training.library.MovementPattern
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

private enum class BrowseMode { SEARCH, FAMILY, PATTERN, HISTORY }

@Composable
fun ExercisePicker(
    repo: TrainingRepository,
    workoutId: Long,
    unit: WeightUnit,
    onAdd: (Exercise) -> Unit,
    onDone: () -> Unit,
) {
    var browseMode by remember { mutableStateOf(BrowseMode.SEARCH) }
    var query by remember { mutableStateOf("") }
    var expandedFamily by remember { mutableStateOf<String?>(null) }
    var familyItems by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var searchItems by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var allExercises by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var selectedPattern by remember { mutableStateOf<MovementPattern?>(null) }
    var addedCount by remember { mutableStateOf(mapOf<String, Int>()) }
    var usedItems by remember { mutableStateOf<List<Pair<UsedExercise, Exercise>>>(emptyList()) }

    LaunchedEffect(query) {
        searchItems = if (query.isBlank()) emptyList()
            else withContext(Dispatchers.IO) { repo.searchExercises(query) }
    }
    LaunchedEffect(expandedFamily) {
        val f = expandedFamily ?: return@LaunchedEffect
        familyItems = emptyList() // 切系時先清空，避免閃到上一系的清單
        familyItems = withContext(Dispatchers.IO) { repo.exercisesByFamily(f) }
    }
    LaunchedEffect(Unit) {
        allExercises = withContext(Dispatchers.IO) { repo.allExercises() }
    }
    LaunchedEffect(workoutId) {
        // +N seed：進場以當前 workout 既有 action 卡數初始化（跨 picker 開關持久）；之後本地累加。
        addedCount = withContext(Dispatchers.IO) {
            ExerciseUsageAgg.actionCountsByExercise(repo.actionsForWorkout(workoutId))
        }
        // 歷史維度：已完課 workout 的動作使用紀錄，最近優先。
        usedItems = withContext(Dispatchers.IO) {
            val usages = ExerciseUsageAgg.recentFirst(repo.finishedSets(), unit, ZoneId.systemDefault())
            val byId = repo.exercisesByIds(usages.map { it.exerciseId }).associateBy { it.id }
            usages.mapNotNull { u -> byId[u.exerciseId]?.let { ex -> u to ex } }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        // Top bar: mode chips + 完成 button
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrowseMode.entries.forEach { mode ->
                val label = when (mode) {
                    BrowseMode.SEARCH -> "搜尋"
                    BrowseMode.FAMILY -> "系"
                    BrowseMode.PATTERN -> "型態"
                    BrowseMode.HISTORY -> "歷史"
                }
                FilterChip(
                    selected = browseMode == mode,
                    onClick = { browseMode = mode },
                    label = { Text(label) },
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDone) { Text("完成") }
        }

        // Search field (only in SEARCH mode)
        if (browseMode == BrowseMode.SEARCH) {
            OutlinedTextField(
                query, { query = it },
                label = { Text("搜尋動作") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )
        }

        LazyColumn {
            when (browseMode) {
                BrowseMode.SEARCH -> {
                    items(searchItems) { ex ->
                        ExercisePickRow(ex, addedCount[ex.id] ?: 0) {
                            onAdd(ex)
                            addedCount = addedCount + (ex.id to ((addedCount[ex.id] ?: 0) + 1))
                        }
                    }
                }

                BrowseMode.FAMILY -> {
                    FamilyClassifier.ALL.forEach { family ->
                        item {
                            Text(
                                "$family 系",
                                modifier = Modifier.fillMaxWidth()
                                    .clickable {
                                        expandedFamily = if (expandedFamily == family) null else family
                                    }
                                    .padding(12.dp),
                            )
                        }
                        if (expandedFamily == family) {
                            items(familyItems) { ex ->
                                ExercisePickRow(ex, addedCount[ex.id] ?: 0) {
                                    onAdd(ex)
                                    addedCount = addedCount + (ex.id to ((addedCount[ex.id] ?: 0) + 1))
                                }
                            }
                        }
                    }
                }

                BrowseMode.PATTERN -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MovementPattern.ALL.forEach { pattern ->
                                FilterChip(
                                    selected = selectedPattern == pattern,
                                    onClick = {
                                        selectedPattern = if (selectedPattern == pattern) null else pattern
                                    },
                                    label = { Text(pattern.label) },
                                    modifier = Modifier.padding(end = 4.dp),
                                )
                            }
                        }
                    }
                    val filtered = selectedPattern?.let { p ->
                        allExercises.filter { MovementPattern.classify(it) == p }
                    } ?: emptyList()
                    items(filtered) { ex ->
                        ExercisePickRow(ex, addedCount[ex.id] ?: 0) {
                            onAdd(ex)
                            addedCount = addedCount + (ex.id to ((addedCount[ex.id] ?: 0) + 1))
                        }
                    }
                }

                BrowseMode.HISTORY -> {
                    items(usedItems, key = { it.first.exerciseId }) { (usage, ex) ->
                        ExercisePickRow(
                            ex, addedCount[ex.id] ?: 0,
                            subtitle = "${usage.lastUsedDate} · ${usage.lastSummary}",
                        ) {
                            onAdd(ex)
                            addedCount = addedCount + (ex.id to ((addedCount[ex.id] ?: 0) + 1))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExercisePickRow(ex: Exercise, count: Int, subtitle: String? = null, onAdd: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(ex.nameZh)
            Text(ex.name, color = Color(0xFFFF9800))
            if (subtitle != null) Text(subtitle, color = Color(0xFFFF9800))
        }
        TextButton(onClick = onAdd) {
            Text(if (count == 0) "＋" else "+$count")
        }
    }
}
```
- [ ] **Step 2：跑 build 確認紅燈（呼叫端尚未改，簽名不合）。**
```bash
cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history && source ~/android-dev/env.sh
./gradlew :app:assembleDebug
```
預期：`TrainingRoot.kt` 編譯錯誤（`No value passed for parameter 'workoutId'` / `'unit'`），`BUILD FAILED`（＝紅燈，證明呼叫端已被涵蓋）。
- [ ] **Step 3：改 `TrainingRoot.kt`。** 把 `Screen.Picker` 分支（:172-182）——
```kotlin
                Screen.Picker -> ExercisePicker(
                    repo = repo,
                    onAdd = { ex ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                workoutId?.let { repo.addAction(it, ex.id) }
                            }
                        }
                    },
                    onDone = { screen = Screen.Detail },
                )
```
整段替換為（null-guard 仿 `Screen.Detail` :150-154 的既有模式）：
```kotlin
                Screen.Picker -> {
                    val id = workoutId
                    if (id == null) {
                        screen = Screen.Calendar
                    } else {
                        ExercisePicker(
                            repo = repo,
                            workoutId = id,
                            unit = unit,
                            onAdd = { ex ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { repo.addAction(id, ex.id) }
                                }
                            },
                            onDone = { screen = Screen.Detail },
                        )
                    }
                }
```
- [ ] **Step 4：綠燈（全量）。**
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```
預期 `BUILD SUCCESSFUL`。
- [ ] **Step 5：commit。**
```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/ui/training/ExercisePicker.kt app/src/main/java/com/hamanpaul/healthintegrator/ui/training/TrainingRoot.kt
git commit -m "feat(training): picker HISTORY browse tab + in-workout +N badge seeding (issue #15)"
```

---

### Task 7: 收尾與 PR——tasks 勾選、openspec archive、CHANGELOG、policy check、push、PR

**Files:**
- Modify: `openspec/changes/2026-07-07-picker-history-badge/tasks.md`（全部勾選；archive 後整個 change 目錄移至 `openspec/changes/archive/`）
- Modify: `openspec/specs/training-core/spec.md`（由 `openspec archive` 自動併入 delta，勿手改）
- Modify: `CHANGELOG.md`（:8 `### Added` 之下插入第一條 entry）

**Interfaces:** 無程式介面。產出：PR（開完即停手，不 merge）。

- [ ] **Step 1：勾掉 openspec tasks。** 把 `openspec/changes/2026-07-07-picker-history-badge/tasks.md` 內所有 `- [ ]` 改為 `- [x]`（共 10 個 checkbox；此刻 4.4 的 CHANGELOG/policy 在本 task 內完成，一併預勾，本 task 結束前會全部成立）：
```bash
cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-picker-history
sed -i 's/^- \[ \]/- [x]/' openspec/changes/2026-07-07-picker-history-badge/tasks.md
```
- [ ] **Step 2：archive openspec change（同 branch、併入本 PR，P4 慣例）。**
```bash
openspec archive 2026-07-07-picker-history-badge --yes
git add openspec/
git commit -m "docs(openspec): archive picker-history-badge (delta merged into training-core baseline)"
```
預期：change 目錄移至 `openspec/changes/archive/`（帶日期前綴），`openspec/specs/training-core/spec.md` 的「Multi-add exercise picker with movement-pattern browse」requirement 已含歷史瀏覽與 +N seed 場景。
- [ ] **Step 3：CHANGELOG entry。** 在 `CHANGELOG.md` 的 `## [Unreleased]` → `### Added`（:8）之下、現有第一條之前，插入以下完整 entry（單一 bullet、一行）：
```markdown
- 重訓 picker 歷史瀏覽維度 + 已加動作 +N seed（issue #15）：(1) `ExercisePicker` 新增「歷史」瀏覽分頁——列出已完課（`finishedAt` 非 null）workout 中實際記過組的動作，每列第三行顯示「最近使用日 · 該日組數摘要」（重用 `SetSummary.line` MoHot 格式），依最近使用新到舊排序（tie-break exerciseId 決定性）；資料鏈 `WorkoutDao.setsFromFinishedWorkouts()`（join workouts、單一 SQL 無 N+1）→ `repo.finishedSets()` → pure-JVM `ExerciseUsageAgg.recentFirst`。(2) `+N` 計數器進場時以當前 workout 既有 action 卡數 seed（`repo.actionsForWorkout` → pure `ExerciseUsageAgg.actionCountsByExercise`），跨 picker 開關持久，忠實 MoHot「停留清單 +N」語意；`ExercisePicker` 新增 `workoutId`/`unit` 參數，`TrainingRoot` 於 `Screen.Picker` 分支傳入（null-guard 仿 Detail）。無 DB schema/版本變更；不做 Apply-historical 預填；HISTORY 分頁不加搜尋框。驗證：ExerciseUsageAggTest 5 案 + ActionCountsByExerciseTest 2 案（JVM）+ WorkoutDaoFinishedSetsTest 2 案（instrumented，模擬器執行由 review 跑）；`testDebugUnitTest` + `assembleDebug` + `assembleDebugAndroidTest` 綠。OpenSpec change `2026-07-07-picker-history-badge`（validate --strict 通過，實作完成後同 branch archive）。
```
```bash
git add CHANGELOG.md
git commit -m "docs(changelog): picker history browse + added-count seed entry (issue #15)"
```
- [ ] **Step 4：policy check + 最終全量驗證。**
```bash
python3 -m policy_check --repo .
```
預期輸出 fail: 0（任何 failure 都必須修完再走下一步）。
```bash
source ~/android-dev/env.sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```
預期 `BUILD SUCCESSFUL`。
- [ ] **Step 5：push + 開 PR（開完停手，不 merge）。**
```bash
git push -u origin feature/picker-history-badge
gh pr create --title "feat(training): picker history browse mode + in-workout added-count seeding" --body "$(cat <<'EOF'
## Summary
- [x] Describe the user-facing or operational change. — `ExercisePicker` 新增「歷史」瀏覽分頁：列出已完課 workout 中用過的動作（最近使用日 + 該日組數摘要，新到舊）；`+N` 計數器進場時以當前 workout 既有 action 卡數 seed，跨 picker 開關持久（MoHot「停留清單 +N」語意）。無 DB schema/版本變更。Closes #15
- [x] Note any deployment or rollback considerations. — 純 additive（一條新 DAO join 查詢 + pure-JVM 聚合 + picker UI 分頁/參數）；無 migration、無資料風險，rollback 直接 revert 本 PR 即可。

## Verification
- [x] Build / tests pass (`./gradlew test` once the app scaffold lands; pre-scaffold PRs may be docs-only). — `:app:testDebugUnitTest`（新增 ExerciseUsageAggTest 5 案 + ActionCountsByExerciseTest 2 案）+ `:app:assembleDebug` + `:app:assembleDebugAndroidTest`（WorkoutDaoFinishedSetsTest 2 案已編譯；模擬器執行由 review 階段跑）全綠。
- [x] Policy check passed via the pinned `paulsha-conventions` policy engine (`python3 -m policy_check --repo .`). — fail: 0。

## Policy checklist
- [x] `CHANGELOG.md [Unreleased]` has a matching entry, or this PR has `skip-changelog` with a reason. — `### Added` 已加完整 entry。
- [x] `VERSION` matches the release intent. — 維持 `0.0.0`，非 release PR。
- [x] Required agent convention files are present and aligned. — 未觸碰任何 agent convention / policy 檔。

## OpenSpec
change `2026-07-07-picker-history-badge`：`openspec validate --strict` 通過；實作完成後已於本 branch `openspec archive --yes`（delta 併入 `openspec/specs/training-core/` baseline，P4 慣例 archive 併同一 PR）。

🤖 Generated with GitHub Copilot CLI
EOF
)"
```
預期輸出 PR URL。**到此停手**：不 merge、不動 main，orchestrator 負責 review 與 merge。

---

## Self-check（plan 完成前已核實）

- 設計決策 1（DAO 一條 SQL）→ Task 5；決策 2（`finishedSets`）→ Task 5；決策 3（pure `ExerciseUsageAgg` + 5 案 JVM TDD）→ Task 3；決策 4（HISTORY chip + 第三行）→ Task 6；決策 5（badge seed + pure `actionCountsByExercise` JVM TDD）→ Task 4 + Task 6；決策 6（finished-only / 0-set 不算 / 不預填 / 不加搜尋框）→ Task 2 spec delta + Task 6 實作 + Global Constraints；決策 7（instrumented finished-only join test）→ Task 5；決策 8（openspec change + validate + archive）→ Task 2 + Task 7；決策 9（CHANGELOG ### Added、PR title/body/Closes #15）→ Task 7。
- 簽名一致性：`ExerciseUsageAgg.recentFirst(List<WorkoutSet>, WeightUnit, ZoneId): List<UsedExercise>`（Task 3 定義、Task 6 呼叫）；`actionCountsByExercise(List<WorkoutExercise>): Map<String, Int>`（Task 4 定義、Task 6 呼叫）；`setsFromFinishedWorkouts(): List<WorkoutSetEntity>` / `finishedSets(): List<WorkoutSet>`（Task 5 定義、Task 6 呼叫）；`ExercisePicker(repo, workoutId, unit, onAdd, onDone)`（Task 6 定義 + TrainingRoot 呼叫端同 task 內修正）。
- 既有程式碼行號均對照 2026-07-07 origin/main 工作樹核實：`ExercisePicker.kt:32,43,94-97,158-171`、`TrainingRoot.kt:150-154,172-182`、`TrainingRepository.kt:29-30,61-65,99-106,115-120`、`WorkoutDao.kt:18-19`、`SetSummary.kt:8`、`openspec/specs/training-core/spec.md:180-193`。
