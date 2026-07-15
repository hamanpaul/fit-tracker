# Issues #28/#29 Exercise Discovery Implementation Plan

> Change: `improve-exercise-picker-discovery`
> Branch: `feature/issues-28-29-exercise-discovery`
> Worktree: `/home/paul_chen/prj_pri/health-integrator-wt/issues-28-29-exercise-discovery`

## Goal and boundaries

讓新增動作 picker 在任何 browse mode 都能直接打字做全庫中英文搜尋；空 query 時以 7 family 呈現固定 ordered sections。保留 pattern/history、縮圖、`+N`、重複加動作與 Done 行為。

不改 DB schema、assets dataset、Workout/Action/Set、ViewModel、VERSION；不 push/PR/merge。

## Task 1 — Pure catalog RED

**Files**

- Add `app/src/test/java/com/hamanpaul/healthintegrator/training/library/ExercisePickerCatalogTest.kt`
- Add `app/src/test/java/com/hamanpaul/healthintegrator/training/library/SuggestedExercisesTest.kt`

測試必須涵蓋：

- section kind exact order：RECENT/SUGGESTED/BARBELL/DUMBBELL/CABLE/MACHINE/BODY_ONLY/OTHER。
- recent 依輸入順序取 family 內前 5 distinct。
- first-match 去重：recent 優先 suggested，suggested 優先 equipment。
- equipment exact bucket + unknown/null OTHER。
- output ID 集合等於 input family ID 集合且無重複。
- M3 §6 curated stable IDs 全存在於 `assets/exercises.json`，且 runtime family 與 map key 一致。

RED command：

```bash
source ~/android-dev/env.sh
./gradlew :app:testDebugUnitTest --tests '*ExercisePickerCatalogTest' --tests '*SuggestedExercisesTest'
```

Expected RED：production symbols unresolved。

## Task 2 — Pure catalog GREEN

**Files**

- Add `app/src/main/java/com/hamanpaul/healthintegrator/training/library/ExercisePickerCatalog.kt`
- Add `app/src/main/java/com/hamanpaul/healthintegrator/training/library/SuggestedExercises.kt`

`sectionsForFamily(family, exercises, recentIds, suggestedIds)` 依 design 做 ordered partition；recent limit 固定 5。Curated IDs 按 M3 §6 概念順序列出，核心/其他允許空 list。

重跑 Task 1 tests，確認 GREEN。

## Task 3 — DAO search RED/GREEN

**File**

- Modify `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/TrainingDaoTest.kt`
- Modify `app/src/main/java/com/hamanpaul/healthintegrator/data/db/ExerciseDao.kt`

先新增 test：seed 後以 `searchZh(" 深蹲 ")` 找到 `Barbell_Squat`，以 `searchZh(" Bench Press ")` 找到英文名稱。先跑 targeted test，預期前後空白導致 RED；再將 SQL query 使用 `TRIM(:q)` 轉綠。

```bash
./gradlew :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.hamanpaul.healthintegrator.data.TrainingDaoTest
```

## Task 4 — Compose search RED

**Files**

- Modify `gradle/libs.versions.toml`
- Modify `app/build.gradle.kts`
- Add `app/src/androidTest/java/com/hamanpaul/healthintegrator/ui/training/ExercisePickerSearchTest.kt`

加入 BOM-aligned `ui-test-junit4` 與 debug `ui-test-manifest`。以 in-memory Room + real `TrainingRepository`：

1. 載入 squat/bench 測試資料。
2. 開 picker、切至「型態」、選「下肢」。
3. 搜尋 `Bench` 應顯示 bench（global override）。
4. 清空後應恢復 selected 下肢內容，顯示 squat、不顯示 bench。

在 production 修改前執行，Expected RED：切換型態後找不到「搜尋動作」field。

## Task 5 — Picker GREEN

**File**

- Modify `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/ExercisePicker.kt`

實作：

- `BrowseMode` 移除 SEARCH，default FAMILY。
- 搜尋框移到 mode row 下方，永遠可見。
- query nonblank 時 `LazyColumn` 顯示 searchItems；blank 才依 browseMode。
- search effect 呼叫 trimmed query。
- FAMILY 展開時由 `ExercisePickerCatalog.sectionsForFamily` render section header + rows。
- 不變更 `ExercisePickRow` 的縮圖、subtitle、count/onAdd。

重跑 Compose targeted test 與 pure tests。

## Task 6 — Review and full verification

1. 檢查 `git diff --check`、scope diff、DB version/assets/VERSION 未變。
2. 對抗檢查：873 可達、curated drift、async history 晚到、query clear restore、`+N` local seed race、empty section。
3. 執行：

```bash
source ~/android-dev/env.sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.hamanpaul.healthintegrator.data.TrainingDaoTest,com.hamanpaul.healthintegrator.ui.training.ExercisePickerSearchTest
openspec validate --all
```

## Task 7 — Archive, changelog, commit

1. 將 OpenSpec tasks 全勾。
2. 官方 archive：`openspec archive improve-exercise-picker-discovery --yes`。
3. `CHANGELOG.md [Unreleased]` 加 Changed entry，明列 closes issues #28/#29 的實作與驗證。
4. `python3 -m policy_check --repo .`；master 另負責 CI-parity preflight/PR。
5. inspect staged diff，提交 zh-TW conventional commit，例如：

```text
feat(training): 改善動作搜尋與分類探索
```
