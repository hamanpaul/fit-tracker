# Set Carry Fallback (issue 14) Implementation Plan

> **For agentic workers:** 依 task 順序逐一執行，每個 checkbox step 完成後勾選。TDD：紅燈先行。

**Goal:** 修 GitHub issue #14——空動作卡按「＋ 加組」時，首組改為三層 fallback carry（同 workout 同動作前卡 → 跨 workout 歷史 → 固定預設 10/0/30/WARM_UP），本卡已有組時的 carry-previous 行為完全不變。

**Architecture:** 這是一個 Android 健身記錄 App（Kotlin + Jetpack Compose，clean-core / adapter 分層）：純決策邏輯放 `training/calc/`（可 JVM 單元測試），Room DAO 轉接放 `data/TrainingRepository`，Compose UI 在 `ui/training/`。本修正分三層：`NewSetDefaults` 加 `(existing, fallback)` overload（純邏輯）→ `TrainingRepository.draftForNextSet`（suspend、Dispatchers.IO，組裝 fallback 資料）→ `SessionDetailScreen` onAddSet 改呼叫新 repo API。無 DB schema 變更、無 migration。

**Tech Stack:** Kotlin 2.0.20 / AGP 8.9.1 / Gradle 8.11.1 / Room（既有 DAO，無新查詢）/ kotlinx-coroutines 1.8.1 / JUnit4（JVM unit + AndroidJUnit4 instrumented）/ openspec CLI 1.4.1 / gh CLI。

## Global Constraints

- 工作目錄：git worktree，指令：`git -C /home/paul_chen/prj_pri/health-integrator fetch origin && git -C /home/paul_chen/prj_pri/health-integrator worktree add /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback -b feature/set-carry-fallback origin/main`。所有後續指令在 `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback` 內執行（每條指令前 `cd` 進去，路徑一律用絕對路徑）。
- 本 plan 檔在 `/home/paul_chen/prj_pri/health-integrator/docs/superpowers/plans/`（main 工作樹、尚未 commit）。第一個 task 的第一步：cp 本 plan 檔到 `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/docs/superpowers/plans/` 並 git add + commit（`docs(plan): ...`）。
- Gradle 前先 `source ~/android-dev/env.sh`；驗證指令 `./gradlew :app:testDebugUnitTest` 與 `:app:assembleDebug`（instrumented 測試寫好並確保 `:app:assembleDebugAndroidTest` 可編譯即可，不需啟模擬器——orchestrator 會在 review 時跑）。
- `CHANGELOG.md [Unreleased]` 必須有對應 entry（R-09；`**/*.md` 也算 code path）。
- PR：title 走 `^(feat|fix|docs|refactor|test|build|ci|chore)(\(scope小寫\))?: subject`；body 用 `.github/pull_request_template.md` 七個 checkbox 全勾（附勾選理由）；提及 issue 一律用 `Closes #N`（R-17）；結尾加「🤖 Generated with GitHub Copilot CLI」。開 PR 後停手，不 merge（orchestrator 負責 review 與 merge）。
- 政策紅線：不得動 `policy_version`、`.paul-project.yml`、`AGENTS.md`/`GEMINI.md`/`.github/copilot-instructions.md` 的政策段、`CLAUDE.md` 政策段；不得直接 commit main；`python3 -m policy_check --repo .` 必須 fail: 0。
- openspec CLI 可用（1.4.1）。需要 openspec change 的 plan：建 `openspec/changes/<change-id>/`（proposal.md、tasks.md、specs/<capability>/spec.md delta），`openspec validate <change-id> --strict` 必須過；實作完成後在同一 branch 執行 `openspec archive <change-id> --yes`（P4 慣例：archive 併在同一 PR）。參考結構：`openspec/changes/archive/2026-06-29-2026-06-30-training-list-polish/`。
- TDD：每個程式變更先寫失敗測試、確認紅燈，再寫最小實作、確認綠燈，才 commit。
- 語言：文件與 commit 說明用 zh-tw，code/identifier 保持英文。
- PR body 中提及 issue 只能出現一次且必須是 `Closes #14` 形式；body 其他段落不要出現裸 `#14`（避免 R-17 誤判），改寫成「issue 14」。
- 不建立任何 GitHub label、不動 `VERSION`（維持 `0.0.0`，本 PR 非 release）。

---

### Task 1: 建 worktree + commit plan 檔

**Files:**
- Create: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/`（git worktree，分支 `feature/set-carry-fallback`）
- Create: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/docs/superpowers/plans/2026-07-07-set-carry-fallback.md`（從 main 工作樹複製）

**Interfaces:** 無（環境準備）。後續所有 task 的工作目錄 = `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback`。

- [ ] 建 worktree：
  ```bash
  git -C /home/paul_chen/prj_pri/health-integrator fetch origin && git -C /home/paul_chen/prj_pri/health-integrator worktree add /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback -b feature/set-carry-fallback origin/main
  ```
  預期輸出含 `Preparing worktree (new branch 'feature/set-carry-fallback')`。
- [ ] 複製本 plan 檔進 worktree：
  ```bash
  cp /home/paul_chen/prj_pri/health-integrator/docs/superpowers/plans/2026-07-07-set-carry-fallback.md /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/docs/superpowers/plans/2026-07-07-set-carry-fallback.md
  ```
- [ ] commit plan 檔：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && git add docs/superpowers/plans/2026-07-07-set-carry-fallback.md && git commit -m "docs(plan): add set-carry-fallback implementation plan"
  ```
- [ ] 確認狀態乾淨、分支正確：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && git status --short && git branch --show-current
  ```
  預期：`git status --short` 無輸出；分支為 `feature/set-carry-fallback`。

---

### Task 2: openspec change `2026-07-07-set-carry-fallback`

**Files:**
- Create: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/openspec/changes/2026-07-07-set-carry-fallback/proposal.md`
- Create: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/openspec/changes/2026-07-07-set-carry-fallback/tasks.md`
- Create: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/openspec/changes/2026-07-07-set-carry-fallback/specs/training-core/spec.md`

**Interfaces:** Consumes：baseline `openspec/specs/training-core/spec.md` 的 Requirement「Workout session logging persisted locally」（含 scenario「加組帶入上一組值（carry-previous）」與「新動作卡第一組預設」，位於 baseline 約 30–60 行）。Produces：MODIFIED requirement delta（carry-previous 不變；「新動作卡第一組預設」拆為「空卡首組 fallback carry」+「全新動作無任何歷史時的標準預設」兩個 scenario）。

- [ ] 建目錄：
  ```bash
  mkdir -p /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/openspec/changes/2026-07-07-set-carry-fallback/specs/training-core
  ```
- [ ] 寫 `proposal.md`（完整內容如下）：
  ```markdown
  ## Why

  GitHub issue 14：「新組數不會帶上一組的數值」。root cause 非 regression：carry-previous 的範圍自 P1 起即限定在單一動作卡（`SessionDetailScreen` 只餵 `action.sets` 給 `NewSetDefaults.forNextSet`）。picker「+N」語意是每按一下 addAction 一次＝一張獨立空卡，因此對同動作多按幾下產生的第二張（含以後）空卡，其首組永遠拿固定預設 10 reps / 0 kg / 30 sec / Warm-Up——即使上方同名卡已有 8/3/35 的組數就在旁邊。模擬器以實機同一顆 APK 重現確認。

  ## What Changes

  - `NewSetDefaults.forNextSet` 新增 `(existing, fallback)` overload：本卡（existing）非空維持現行 carry（`maxByOrNull { setIndex }`）；本卡空且 fallback 非空 → carry fallback 中 `completedAt` 最大的一組（tie-break：`setIndex` 較大者）；兩者皆空 → 現行固定預設。既有單參數簽名保留並委派。
  - `TrainingRepository.draftForNextSet(actionId, workoutId, exerciseId)`（suspend，Dispatchers.IO）：讀 `actionsForWorkout(workoutId)` 取本卡 sets 為 existing；fallback 依序＝同 workout 其他同 exerciseId 卡的全部 sets → 既有 `exerciseHistory(exerciseId)` 跨 workout 歷史 → 空；委派 `forNextSet(existing, fallback)`。
  - `SessionDetailScreen` 的「＋ 加組」改呼叫 `repo.draftForNextSet(...)`（原 `NewSetDefaults.forNextSet(action.sets)` 呼叫移除）。
  - 無 DB schema 變更、無 migration、無新 DAO 查詢。

  ## Out of Scope

  - picker「+N＝多張獨立空卡」語意的重新設計（issue 15 picker 歷史記錄另案）。
  - MoHot「Apply historical actions」套用式預填（redesign 設計文件明確列 OUT）。
  - Garmin 契約（`garmin-strength/v1`）與 consumer 端。

  ## Capabilities

  ### Modified Capabilities
  - `training-core`：「新動作卡第一組預設」擴充為三層 fallback（同 workout 同動作前卡 → 跨 workout 歷史 → 固定預設）；同卡 carry-previous 行為不變。
  ```
- [ ] 寫 `tasks.md`（完整內容如下）：
  ```markdown
  ## 1. 純邏輯 fallback carry

  - [ ] 1.1 `NewSetDefaultsTest` 擴充紅燈：空卡+fallback carry、空卡+空 fallback 預設、非空卡忽略 fallback、completedAt 同值 tie-break setIndex
  - [ ] 1.2 `NewSetDefaults.forNextSet(existing, fallback)` overload 實作，單參數簽名委派保留

  ## 2. Repository 組裝層

  - [ ] 2.1 instrumented 紅燈 `DraftForNextSetTest`：同 workout 第二張空卡 carry 前卡末組、跨 workout 歷史 fallback、全新動作預設
  - [ ] 2.2 `TrainingRepository.draftForNextSet(actionId, workoutId, exerciseId)`（suspend、Dispatchers.IO）實作

  ## 3. UI 接線

  - [ ] 3.1 `SessionDetailScreen` onAddSet 改呼叫 `repo.draftForNextSet`，移除 `NewSetDefaults` 直呼

  ## 4. 驗證

  - [ ] 4.1 `./gradlew :app:testDebugUnitTest` 全綠
  - [ ] 4.2 `./gradlew :app:assembleDebug` 與 `:app:assembleDebugAndroidTest` 綠
  - [ ] 4.3 `openspec validate 2026-07-07-set-carry-fallback --strict` 通過
  - [ ] 4.4 `CHANGELOG.md [Unreleased]` entry + `python3 -m policy_check --repo .` fail: 0
  ```
- [ ] 寫 `specs/training-core/spec.md` delta（完整內容如下；MODIFIED requirement 必須含完整 requirement 全文與所有 scenario）：
  ```markdown
  ## MODIFIED Requirements

  ### Requirement: Workout session logging persisted locally
  App SHALL 讓使用者記錄訓練 session：session 具 nullable 排程欄位（subject/colorLabel/scheduledDate），session 下多個 Action 卡（WorkoutExercise），每卡對應一動作（同動作可多卡），每卡下多組（含重量/次數/休息/疲勞度），所有資料持久化於本地。

  #### Scenario: 三層資料模型存檔
  - **WHEN** 使用者開始 workout、為 session 加入 Action 卡（WorkoutExercise）、為每卡逐組記錄
  - **THEN** Workout（含 nullable subject/colorLabel/scheduledDate）與其下 WorkoutExercise 清單（含 exerciseId、actionIndex）與每卡 WorkoutSet 清單（含 workoutExerciseId FK、weightKg、reps、restSeconds、fatigue、completedAt）被寫入本地 DB
  - **AND** 重新開啟 App 後可由 `actionsForWorkout` 讀回動作卡清單及各卡的 set 清單

  #### Scenario: 同動作多卡
  - **WHEN** 使用者於同一 session 兩次加入相同 exerciseId 的動作
  - **THEN** 產生兩個獨立的 WorkoutExercise（各有不同 actionIndex），每卡各自記錄 sets，互不干擾

  #### Scenario: 動作卡排序
  - **WHEN** session 內有多個 Action 卡
  - **THEN** 依 actionIndex（1 起算）排序；actionIndex 由加入順序決定，穩定不重排

  #### Scenario: Workout 排程欄位
  - **WHEN** Workout 建立或更新時帶有 subject、colorLabel 或 scheduledDate
  - **THEN** 對應欄位寫入 WorkoutEntity；未提供時欄位保持 null，不影響既有 Workout 資料

  #### Scenario: 重量一律以 kg 儲存
  - **WHEN** 任一組被寫入
  - **THEN** `weightKg` 以公斤儲存，與目前顯示單位無關

  #### Scenario: 加組帶入上一組值（carry-previous）
  - **WHEN** 使用者於同一動作卡按「加組」，且該卡已有至少一組
  - **THEN** 新組預設帶入該卡最後一組的 weightKg/reps/restSeconds/fatigue（可改）

  #### Scenario: 空卡首組 fallback carry（同 workout 同動作前卡 → 跨 workout 歷史）
  - **WHEN** 使用者為尚無任何 set 的 Action 卡按「加組」
  - **THEN** 新組預設依序 fallback：(a) 同 workout 內其他同 exerciseId 卡的全部 sets 中 `completedAt` 最大的一組（tie-break：`setIndex` 較大者）；(b) 若 (a) 為空，該 exerciseId 跨 workout 歷史 sets 中 `completedAt` 最大的一組
  - **AND** 帶入欄位為 weightKg/reps/restSeconds/fatigue（可改）

  #### Scenario: 全新動作無任何歷史時的標準預設
  - **WHEN** 使用者為尚無任何 set 的 Action 卡按「加組」，且同 workout 無其他同 exerciseId 的 sets、該 exerciseId 亦無任何跨 workout 歷史 sets
  - **THEN** 新組帶入標準預設：10 reps / 0 kg / 30 sec / WARMUP 疲勞度（可改）
  ```
- [ ] 驗證 change：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && openspec validate 2026-07-07-set-carry-fallback --strict
  ```
  預期輸出含 `valid`（無 error）。若報格式錯誤，逐字比對上方 delta 的 `## MODIFIED Requirements` / `### Requirement:` / `#### Scenario:` 標頭層級後重跑。
- [ ] commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && git add openspec/changes/2026-07-07-set-carry-fallback && git commit -m "docs(openspec): add 2026-07-07-set-carry-fallback change (training-core delta)"
  ```

---

### Task 3: 純邏輯——`NewSetDefaults.forNextSet(existing, fallback)` overload（JVM TDD）

**Files:**
- Test: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/app/src/test/java/com/hamanpaul/healthintegrator/training/calc/NewSetDefaultsTest.kt`（現有 28 行，全檔重寫）
- Modify: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/app/src/main/java/com/hamanpaul/healthintegrator/training/calc/NewSetDefaults.kt`（現有 23 行，全檔重寫）

**Interfaces:**
- Consumes：`WorkoutSet`（`training/model/WorkoutSet.kt`，data class 位置參數順序 `(exerciseId: String, setIndex: Int, weightKg: Double, reps: Int, restSeconds: Int? = null, fatigue: Fatigue? = null, completedAt: Long = 0L, id: Long = 0L)`）、`Fatigue` enum（`WARM_UP/EASY/MODERATE/HARD/VERY_HARD/MAXIMAL`）、`SetDraft(reps: Int, weightKg: Double, restSeconds: Int?, fatigue: Fatigue?)`（同檔已存在，不變）。
- Produces（後續 task 依賴）：
  - `fun NewSetDefaults.forNextSet(existing: List<WorkoutSet>): SetDraft`（保留，委派給雙參數版）
  - `fun NewSetDefaults.forNextSet(existing: List<WorkoutSet>, fallback: List<WorkoutSet>): SetDraft`（新增）

- [ ] 寫失敗測試——用以下完整內容覆寫 `NewSetDefaultsTest.kt`（保留既有 2 案、新增 4 案）：
  ```kotlin
  package com.hamanpaul.healthintegrator.training.calc

  import com.hamanpaul.healthintegrator.training.model.Fatigue
  import com.hamanpaul.healthintegrator.training.model.WorkoutSet
  import org.junit.Assert.assertEquals
  import org.junit.Test

  class NewSetDefaultsTest {
      @Test fun first_set_uses_fixed_defaults() {
          val d = NewSetDefaults.forNextSet(emptyList())
          assertEquals(10, d.reps)
          assertEquals(0.0, d.weightKg, 0.0)
          assertEquals(30, d.restSeconds)
          assertEquals(Fatigue.WARM_UP, d.fatigue)
      }

      @Test fun later_set_carries_previous() {
          val prev = listOf(
              WorkoutSet("squat", 1, 60.0, 8, restSeconds = 90, fatigue = Fatigue.MODERATE),
              WorkoutSet("squat", 2, 65.0, 6, restSeconds = 120, fatigue = Fatigue.VERY_HARD),
          )
          val d = NewSetDefaults.forNextSet(prev)
          assertEquals(6, d.reps)
          assertEquals(65.0, d.weightKg, 0.0)
          assertEquals(120, d.restSeconds)
          assertEquals(Fatigue.VERY_HARD, d.fatigue)
      }

      @Test fun empty_card_carries_from_fallback_latest_completedAt() {
          val fallback = listOf(
              WorkoutSet("squat", 1, 2.5, 12, restSeconds = 60, fatigue = Fatigue.EASY, completedAt = 1100),
              WorkoutSet("squat", 2, 3.0, 8, restSeconds = 35, fatigue = Fatigue.HARD, completedAt = 1300),
          )
          val d = NewSetDefaults.forNextSet(emptyList(), fallback)
          assertEquals(8, d.reps)
          assertEquals(3.0, d.weightKg, 0.0)
          assertEquals(35, d.restSeconds)
          assertEquals(Fatigue.HARD, d.fatigue)
      }

      @Test fun empty_card_and_empty_fallback_uses_fixed_defaults() {
          val d = NewSetDefaults.forNextSet(emptyList(), emptyList())
          assertEquals(10, d.reps)
          assertEquals(0.0, d.weightKg, 0.0)
          assertEquals(30, d.restSeconds)
          assertEquals(Fatigue.WARM_UP, d.fatigue)
      }

      @Test fun non_empty_card_ignores_fallback() {
          val card = listOf(
              WorkoutSet("squat", 1, 60.0, 5, restSeconds = 120, fatigue = Fatigue.VERY_HARD, completedAt = 900),
          )
          val fallback = listOf(
              WorkoutSet("squat", 3, 3.0, 8, restSeconds = 35, fatigue = Fatigue.HARD, completedAt = 9999),
          )
          val d = NewSetDefaults.forNextSet(card, fallback)
          assertEquals(5, d.reps)
          assertEquals(60.0, d.weightKg, 0.0)
          assertEquals(120, d.restSeconds)
          assertEquals(Fatigue.VERY_HARD, d.fatigue)
      }

      @Test fun fallback_tie_on_completedAt_breaks_by_setIndex() {
          val fallback = listOf(
              WorkoutSet("squat", 2, 3.0, 8, restSeconds = 35, fatigue = Fatigue.HARD, completedAt = 1000),
              WorkoutSet("squat", 1, 2.0, 10, restSeconds = 30, fatigue = Fatigue.EASY, completedAt = 1000),
          )
          val d = NewSetDefaults.forNextSet(emptyList(), fallback)
          assertEquals(8, d.reps)
          assertEquals(3.0, d.weightKg, 0.0)
      }
  }
  ```
- [ ] 跑測試確認紅燈：
  ```bash
  source ~/android-dev/env.sh && cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.calc.NewSetDefaultsTest"
  ```
  預期：`> Task :app:compileDebugUnitTestKotlin FAILED`，錯誤訊息指向 `NewSetDefaultsTest.kt` 的雙參數呼叫（`Too many arguments` 或 `None of the following candidates is applicable`）——雙參數 overload 尚不存在，紅燈成立。
- [ ] 最小實作——用以下完整內容覆寫 `NewSetDefaults.kt`：
  ```kotlin
  package com.hamanpaul.healthintegrator.training.calc

  import com.hamanpaul.healthintegrator.training.model.Fatigue
  import com.hamanpaul.healthintegrator.training.model.WorkoutSet

  data class SetDraft(
      val reps: Int,
      val weightKg: Double,
      val restSeconds: Int?,
      val fatigue: Fatigue?,
  )

  /**
   * 新組預設：
   * - 本卡（existing）已有組 → carry 本卡 setIndex 最大的一組（carry-previous，行為不變）。
   * - 本卡為空但 fallback 有組（由呼叫端組裝：同 workout 同動作前卡 → 跨 workout 歷史）
   *   → carry fallback 中 completedAt 最大的一組（tie-break：setIndex 較大者）。
   * - 兩者皆空 → 固定預設 10 reps / 0 kg / 30 sec / WARM_UP。
   */
  object NewSetDefaults {
      fun forNextSet(existing: List<WorkoutSet>): SetDraft = forNextSet(existing, emptyList())

      fun forNextSet(existing: List<WorkoutSet>, fallback: List<WorkoutSet>): SetDraft {
          val last = existing.maxByOrNull { it.setIndex }
              ?: fallback.maxWithOrNull(compareBy({ it.completedAt }, { it.setIndex }))
          return if (last == null) {
              SetDraft(reps = 10, weightKg = 0.0, restSeconds = 30, fatigue = Fatigue.WARM_UP)
          } else {
              SetDraft(last.reps, last.weightKg, last.restSeconds, last.fatigue)
          }
      }
  }
  ```
- [ ] 跑測試確認綠燈：
  ```bash
  source ~/android-dev/env.sh && cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && ./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.calc.NewSetDefaultsTest"
  ```
  預期：`BUILD SUCCESSFUL`（6 案全過）。
- [ ] 跑全量 JVM 回歸：
  ```bash
  source ~/android-dev/env.sh && cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && ./gradlew :app:testDebugUnitTest
  ```
  預期：`BUILD SUCCESSFUL`。
- [ ] commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && git add app/src/main/java/com/hamanpaul/healthintegrator/training/calc/NewSetDefaults.kt app/src/test/java/com/hamanpaul/healthintegrator/training/calc/NewSetDefaultsTest.kt && git commit -m "fix(training): NewSetDefaults fallback overload for empty-card first set"
  ```

---

### Task 4: Repository——`draftForNextSet`（instrumented TDD，紅燈＝編譯失敗）

**Files:**
- Test (Create): `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/app/src/androidTest/java/com/hamanpaul/healthintegrator/data/DraftForNextSetTest.kt`
- Modify: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/app/src/main/java/com/hamanpaul/healthintegrator/data/TrainingRepository.kt`（import 區：3–16 行；方法插入點：`actionsForWorkout` 之後，class 結尾 `}` 之前，約 106–107 行）

**Interfaces:**
- Consumes（皆已存在於 `TrainingRepository.kt`）：`actionsForWorkout(workoutId: Long): List<WorkoutExercise>`（99–106 行）、`exerciseHistory(exerciseId: String): List<WorkoutSet>`（61–62 行）、Task 3 的 `NewSetDefaults.forNextSet(existing, fallback)`；測試另用 `createWorkout(startedAt: Long, scheduledDate: String, subject: String?, colorLabel: String? = null): Long`、`addAction(workoutId: Long, exerciseId: String): Long`、`addSetToAction(workoutExerciseId: Long, workoutId: Long, exerciseId: String, set: WorkoutSet): Long`、`finishWorkout(workoutId: Long, startedAt: Long, finishedAt: Long, note: String? = null)`。
- Produces（Task 5 依賴）：
  - `suspend fun TrainingRepository.draftForNextSet(actionId: Long, workoutId: Long, exerciseId: String): SetDraft`（內部 `withContext(Dispatchers.IO)`）

- [ ] 寫失敗測試——新增 `DraftForNextSetTest.kt`（完整內容；模式比照既有 `TrainingRepositoryActionTest.kt`）：
  ```kotlin
  package com.hamanpaul.healthintegrator.data

  import android.content.Context
  import androidx.room.Room
  import androidx.test.core.app.ApplicationProvider
  import androidx.test.ext.junit.runners.AndroidJUnit4
  import com.hamanpaul.healthintegrator.data.db.AppDatabase
  import com.hamanpaul.healthintegrator.training.model.Fatigue
  import com.hamanpaul.healthintegrator.training.model.WorkoutSet
  import kotlinx.coroutines.runBlocking
  import org.junit.After
  import org.junit.Assert.assertEquals
  import org.junit.Before
  import org.junit.Test
  import org.junit.runner.RunWith

  @RunWith(AndroidJUnit4::class)
  class DraftForNextSetTest {
      private lateinit var db: AppDatabase
      private lateinit var repo: TrainingRepository
      private val ctx: Context get() = ApplicationProvider.getApplicationContext()

      @Before fun setup() {
          db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
          repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
      }

      @After fun close() = db.close()

      @Test fun second_empty_card_carries_from_sibling_card() = runBlocking {
          val wid = repo.createWorkout(startedAt = 1000, scheduledDate = "2026-07-07", subject = "腿日")
          val a1 = repo.addAction(wid, "squat")
          repo.addSetToAction(a1, wid, "squat", WorkoutSet("squat", 0, 2.0, 12, restSeconds = 30, fatigue = Fatigue.WARM_UP, completedAt = 1100))
          repo.addSetToAction(a1, wid, "squat", WorkoutSet("squat", 0, 2.5, 10, restSeconds = 30, fatigue = Fatigue.MODERATE, completedAt = 1200))
          repo.addSetToAction(a1, wid, "squat", WorkoutSet("squat", 0, 3.0, 8, restSeconds = 35, fatigue = Fatigue.HARD, completedAt = 1300))
          val a2 = repo.addAction(wid, "squat")
          val d = repo.draftForNextSet(a2, wid, "squat")
          assertEquals(8, d.reps)
          assertEquals(3.0, d.weightKg, 0.0)
          assertEquals(35, d.restSeconds)
          assertEquals(Fatigue.HARD, d.fatigue)
      }

      @Test fun empty_card_falls_back_to_cross_workout_history() = runBlocking {
          val w1 = repo.createWorkout(startedAt = 1000, scheduledDate = "2026-07-01", subject = "腿日")
          val h1 = repo.addAction(w1, "squat")
          repo.addSetToAction(h1, w1, "squat", WorkoutSet("squat", 0, 5.0, 6, restSeconds = 90, fatigue = Fatigue.VERY_HARD, completedAt = 2000))
          repo.finishWorkout(w1, startedAt = 1000, finishedAt = 3000)
          val w2 = repo.createWorkout(startedAt = 5000, scheduledDate = "2026-07-07", subject = "腿日")
          val a = repo.addAction(w2, "squat")
          val d = repo.draftForNextSet(a, w2, "squat")
          assertEquals(6, d.reps)
          assertEquals(5.0, d.weightKg, 0.0)
          assertEquals(90, d.restSeconds)
          assertEquals(Fatigue.VERY_HARD, d.fatigue)
      }

      @Test fun brand_new_exercise_without_history_uses_fixed_defaults() = runBlocking {
          val wid = repo.createWorkout(startedAt = 1000, scheduledDate = "2026-07-07", subject = "推日")
          val a = repo.addAction(wid, "bench-press")
          val d = repo.draftForNextSet(a, wid, "bench-press")
          assertEquals(10, d.reps)
          assertEquals(0.0, d.weightKg, 0.0)
          assertEquals(30, d.restSeconds)
          assertEquals(Fatigue.WARM_UP, d.fatigue)
      }
  }
  ```
- [ ] 跑編譯確認紅燈：
  ```bash
  source ~/android-dev/env.sh && cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && ./gradlew :app:assembleDebugAndroidTest
  ```
  預期：`> Task :app:compileDebugAndroidTestKotlin FAILED`，錯誤含 `Unresolved reference` 指向 `draftForNextSet`——repo 方法尚不存在，紅燈成立。
- [ ] 最小實作——修改 `TrainingRepository.kt`。第一處，把 import 區裡的：
  ```kotlin
  import com.hamanpaul.healthintegrator.training.calc.PersonalRecord
  ```
  改成：
  ```kotlin
  import com.hamanpaul.healthintegrator.training.calc.NewSetDefaults
  import com.hamanpaul.healthintegrator.training.calc.PersonalRecord
  import com.hamanpaul.healthintegrator.training.calc.SetDraft
  ```
  第二處，把：
  ```kotlin
  import com.hamanpaul.healthintegrator.training.model.WorkoutSet
  ```
  改成：
  ```kotlin
  import com.hamanpaul.healthintegrator.training.model.WorkoutSet
  import kotlinx.coroutines.Dispatchers
  import kotlinx.coroutines.withContext
  ```
  第三處，在 class 尾端把：
  ```kotlin
      fun actionsForWorkout(workoutId: Long): List<WorkoutExercise> =
          workoutDao.actionsWithSets(workoutId).map {
              WorkoutExercise(
                  id = it.action.id, workoutId = it.action.workoutId,
                  exerciseId = it.action.exerciseId, actionIndex = it.action.actionIndex,
                  sets = it.sets.sortedBy { s -> s.setIndex }.map { s -> s.toDomain() },
              )
          }
  }
  ```
  改成：
  ```kotlin
      fun actionsForWorkout(workoutId: Long): List<WorkoutExercise> =
          workoutDao.actionsWithSets(workoutId).map {
              WorkoutExercise(
                  id = it.action.id, workoutId = it.action.workoutId,
                  exerciseId = it.action.exerciseId, actionIndex = it.action.actionIndex,
                  sets = it.sets.sortedBy { s -> s.setIndex }.map { s -> s.toDomain() },
              )
          }

      /** 空卡首組的 carry fallback：本卡 sets → 同 workout 其他同動作卡 sets → 跨 workout 歷史 → 固定預設。 */
      suspend fun draftForNextSet(actionId: Long, workoutId: Long, exerciseId: String): SetDraft =
          withContext(Dispatchers.IO) {
              val actions = actionsForWorkout(workoutId)
              val existing = actions.firstOrNull { it.id == actionId }?.sets ?: emptyList()
              val fallback = if (existing.isNotEmpty()) {
                  emptyList()
              } else {
                  actions
                      .filter { it.id != actionId && it.exerciseId == exerciseId }
                      .flatMap { it.sets }
                      .ifEmpty { exerciseHistory(exerciseId) }
              }
              NewSetDefaults.forNextSet(existing, fallback)
          }
  }
  ```
- [ ] 跑編譯確認綠燈（instrumented 只需編譯過，執行由 orchestrator 在 review 時跑）：
  ```bash
  source ~/android-dev/env.sh && cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && ./gradlew :app:assembleDebugAndroidTest
  ```
  預期：`BUILD SUCCESSFUL`。
- [ ] JVM 回歸不受影響：
  ```bash
  source ~/android-dev/env.sh && cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && ./gradlew :app:testDebugUnitTest
  ```
  預期：`BUILD SUCCESSFUL`。
- [ ] commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && git add app/src/main/java/com/hamanpaul/healthintegrator/data/TrainingRepository.kt app/src/androidTest/java/com/hamanpaul/healthintegrator/data/DraftForNextSetTest.kt && git commit -m "fix(training): TrainingRepository.draftForNextSet sibling-card/history fallback"
  ```

---

### Task 5: UI 接線——`SessionDetailScreen` onAddSet 改走 repo API

**Files:**
- Modify: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/app/src/main/java/com/hamanpaul/healthintegrator/ui/training/SessionDetailScreen.kt`（import：29 行；onAddSet：115–143 行內的 120 行）

**Interfaces:** Consumes：Task 4 的 `suspend fun draftForNextSet(actionId: Long, workoutId: Long, exerciseId: String): SetDraft`（onAddSet 的 `scope.launch` 內直接呼叫，suspend 安全）。Produces：無新介面（行為變更：draft 來源由單卡擴為三層 fallback）。

- [ ] 修改呼叫點——把（onAddSet 內，約 118–120 行）：
  ```kotlin
                          scope.launch {
                              try {
                                  val draft = NewSetDefaults.forNextSet(action.sets)
  ```
  改成：
  ```kotlin
                          scope.launch {
                              try {
                                  val draft = repo.draftForNextSet(action.id, workoutId, action.exerciseId)
  ```
- [ ] 移除已無使用的 import——把（28–30 行）：
  ```kotlin
  import com.hamanpaul.healthintegrator.data.TrainingRepository
  import com.hamanpaul.healthintegrator.training.calc.NewSetDefaults
  import com.hamanpaul.healthintegrator.training.calc.Tonnage
  ```
  改成：
  ```kotlin
  import com.hamanpaul.healthintegrator.data.TrainingRepository
  import com.hamanpaul.healthintegrator.training.calc.Tonnage
  ```
- [ ] 編譯驗證（app + androidTest 都要）：
  ```bash
  source ~/android-dev/env.sh && cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && ./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
  ```
  預期：`BUILD SUCCESSFUL`。
- [ ] JVM 全量回歸：
  ```bash
  source ~/android-dev/env.sh && cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && ./gradlew :app:testDebugUnitTest
  ```
  預期：`BUILD SUCCESSFUL`。
- [ ] commit：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && git add app/src/main/java/com/hamanpaul/healthintegrator/ui/training/SessionDetailScreen.kt && git commit -m "fix(training-ui): SessionDetail add-set uses repo.draftForNextSet"
  ```

---

### Task 6: 收尾與 PR（CHANGELOG、openspec archive、policy check、push、gh pr create）

**Files:**
- Modify: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/CHANGELOG.md`（`### Fixed` 標題在 49 行，於其下一行插入 entry）
- Modify: `/home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback/openspec/changes/2026-07-07-set-carry-fallback/tasks.md`（全部勾成 `[x]`）
- Create（由 openspec CLI 產生）: `openspec/changes/archive/` 下的封存目錄；`openspec/specs/training-core/spec.md` baseline 更新

**Interfaces:** Consumes：Task 2–5 的全部產出。Produces：PR（base `main`、head `feature/set-carry-fallback`），開完即停。

- [ ] 把 `openspec/changes/2026-07-07-set-carry-fallback/tasks.md` 內全部 `- [ ]` 改成 `- [x]`（實作與驗證此時已完成）。
- [ ] archive 前最後驗一次、再 archive（同一 branch，P4 慣例併入同一 PR）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && openspec validate 2026-07-07-set-carry-fallback --strict && openspec archive 2026-07-07-set-carry-fallback --yes
  ```
  預期：validate 通過；archive 後 `openspec/changes/2026-07-07-set-carry-fallback/` 移入 `openspec/changes/archive/`（目錄名帶日期前綴），且 `openspec/specs/training-core/spec.md` 的「Workout session logging persisted locally」requirement 被 delta 全文取代（用 `git diff openspec/specs/training-core/spec.md` 確認出現「空卡首組 fallback carry」scenario）。
- [ ] CHANGELOG entry——在 `CHANGELOG.md` 的 `### Fixed`（49 行）下一行插入以下完整 entry（單一 bullet、一行）：
  ```markdown
  - 重訓「＋ 加組」空動作卡首組 carry fallback（issue 14，root cause 非 regression）：carry 範圍原限定單一動作卡（`SessionDetail` 只餵 `action.sets` 給 `NewSetDefaults.forNextSet`），picker「+N」產生的同動作第二張空卡首組永遠拿固定預設 10/0/30/Warm-Up。新增 `NewSetDefaults.forNextSet(existing, fallback)` overload（本卡非空維持現行 carry；空卡 → carry fallback 中 `completedAt` 最大者、tie-break `setIndex`；皆空 → 固定預設）與 `TrainingRepository.draftForNextSet(actionId, workoutId, exerciseId)`（suspend/Dispatchers.IO；fallback 依序＝同 workout 其他同 exerciseId 卡全部 sets → 跨 workout `exerciseHistory` → 空），`SessionDetail`「＋ 加組」改走該 API。無 DB schema 變更、無新 DAO 查詢。驗證：NewSetDefaultsTest 6 JVM（+4）、DraftForNextSetTest 3 instrumented（`assembleDebugAndroidTest` 編譯綠，執行由 review 跑）、`testDebugUnitTest`/`assembleDebug` 全綠。OpenSpec change `2026-07-07-set-carry-fallback`（validate --strict 通過，已同 PR archive 併入 training-core baseline）。
  ```
- [ ] 全量驗證：
  ```bash
  source ~/android-dev/env.sh && cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
  ```
  預期：`BUILD SUCCESSFUL`。
- [ ] policy check：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && python3 -m policy_check --repo .
  ```
  預期：summary 顯示 0 failure（`fail: 0`）。若有 fail，修復後重跑，不得帶 fail 開 PR。
- [ ] commit 收尾變更：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && git add CHANGELOG.md openspec && git commit -m "docs: set-carry-fallback changelog entry + openspec archive"
  ```
- [ ] push：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && git push -u origin feature/set-carry-fallback
  ```
- [ ] 開 PR（title/body 原文如下；body 中 issue 只出現一次且為 `Closes #14`）：
  ```bash
  cd /home/paul_chen/.claude/jobs/f626be19/tmp/wt-set-carry-fallback && gh pr create --base main --head feature/set-carry-fallback \
    --title "fix(training): carry new-set defaults from sibling card or exercise history" \
    --body "$(cat <<'EOF'
  ## Summary
  - [x] Describe the user-facing or operational change. — 空動作卡按「＋ 加組」時，首組改為三層 fallback carry：同 workout 內其他同動作卡的最後一組（completedAt 最大、tie-break setIndex）→ 該動作跨 workout 歷史最後一組 → 固定預設 10/0/30/Warm-Up。本卡已有組時的 carry-previous 行為不變。
  - [x] Note any deployment or rollback considerations. — 無 DB schema/版本變更、無 migration、無新 DAO 查詢；純 app 邏輯，rollback 直接 revert 本 PR 即可。

  ## Verification
  - [x] Build / tests pass (`./gradlew test` once the app scaffold lands; pre-scaffold PRs may be docs-only). — `:app:testDebugUnitTest`（NewSetDefaultsTest 6 案，含新增 4 案）、`:app:assembleDebug`、`:app:assembleDebugAndroidTest`（DraftForNextSetTest 3 案編譯綠；instrumented 執行由 review 時模擬器跑）全綠。
  - [x] Policy check passed via the pinned `paulsha-conventions` policy engine (`python3 -m policy_check --repo .`). — fail: 0。

  ## Policy checklist
  - [x] `CHANGELOG.md [Unreleased]` has a matching entry, or this PR has `skip-changelog` with a reason. — `### Fixed` 已新增本修正 entry。
  - [x] `VERSION` matches the release intent. — 維持 `0.0.0`，本 PR 非 release。
  - [x] Required agent convention files are present and aligned. — 未動任何 agent convention 檔與政策段。

  ## Root cause（非 regression）
  P4 兩個 commit（原子 index、@Relation）皆未改變 carry 行為；以實機同一顆 APK 在模擬器逐步重現確認「同一張卡」的 carry-previous 三種 flow 全部正確。真正觸發「拿到預設值」的是：picker「+N」語意為每按一下 addAction 一次＝一張獨立空卡，對同動作多按幾下會產生第二張（含以後）空卡；carry 範圍自 P1 起即限定在單卡（`SessionDetailScreen` 只餵 `action.sets`），空卡首組依 spec 固定預設——即使上方同名卡已有 8/3/35 的組數緊鄰在旁，即使用者回報的「新組數不會帶上一組的數值」。本 PR 將空卡首組擴為三層 fallback，並以 OpenSpec change `2026-07-07-set-carry-fallback` 更新 training-core baseline（已同 PR archive）。

  Closes #14

  🤖 Generated with GitHub Copilot CLI
  EOF
  )"
  ```
  預期：輸出 PR URL。
- [ ] **停手**：不 merge、不留 comment、不動 labels。orchestrator 負責 review（含跑 instrumented tests）與 merge。
