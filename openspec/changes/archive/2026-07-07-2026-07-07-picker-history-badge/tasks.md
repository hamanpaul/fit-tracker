## 1. 資料層

- [x] 1.1 `WorkoutDao.setsFromFinishedWorkouts()`（join workouts、finished-only、completedAt DESC，單一 SQL）
- [x] 1.2 `TrainingRepository.finishedSets(): List<WorkoutSet>`
- [x] 1.3 instrumented `WorkoutDaoFinishedSetsTest`（finished-only join + DESC 排序）

## 2. Pure-JVM 聚合

- [x] 2.1 `ExerciseUsageAgg.recentFirst` + `UsedExercise`（JVM TDD 5 案：空、最近優先、摘要只含最後一天、tie-break 決定性、跨 zone 日界）
- [x] 2.2 `ExerciseUsageAgg.actionCountsByExercise`（JVM TDD 2 案：空、重複動作卡計數）

## 3. UI

- [x] 3.1 `ExercisePicker`：`BrowseMode.HISTORY` +「歷史」chip + 歷史列第三行摘要
- [x] 3.2 `ExercisePicker` 新增 `workoutId`/`unit` 參數 + `addedCount` seed；`TrainingRoot.Screen.Picker` 接線

## 4. 驗證

- [x] 4.1 `./gradlew :app:testDebugUnitTest` 全綠
- [x] 4.2 `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest` 綠（instrumented 由 orchestrator review 時跑）
- [x] 4.3 `openspec validate 2026-07-07-picker-history-badge --strict` 通過
- [x] 4.4 `CHANGELOG.md [Unreleased]` entry + `python3 -m policy_check --repo .` fail: 0 + PR template 全勾
