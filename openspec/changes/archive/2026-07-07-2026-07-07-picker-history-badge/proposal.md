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
