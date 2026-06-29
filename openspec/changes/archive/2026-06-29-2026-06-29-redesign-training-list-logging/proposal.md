## Why

MoHot 重訓列表 UI 重設計 — P3 加動作 + set-logging 操作邏輯（logging UI）。

P1（`2026-06-29-redesign-training-list-data-foundation`）已建立三層資料模型（`Workout → WorkoutExercise(Action) → WorkoutSet`）與 `addAction`/`addSetToAction`/`actionsForWorkout` repository 方法。P2（`2026-06-29-redesign-training-list-calendar`）已完成月曆首頁 + 建立 session 流程，`SessionDetail` 路由已就位。P3 在此基礎上落地完整的 add-exercise + set-logging 操作流程。

完整設計見 `docs/superpowers/specs/2026-06-29-mohot-training-list-redesign-design.md`。

## What Changes

- **`Fatigue` enum 改版（RPE 段）**：原 RIR 五級（暖身/普通/保留次數/疲累/嫑嫑）改為 6 個 MoHot RPE 段（Warm-Up / 1–3 Easy / 4–6 Moderate / 7–8 Hard / 9 Very Hard / 10 Maximal）；本地存檔，`garmin-strength/v1` payload 不受影響。
- **`MovementPattern` classifier**：推/拉/下肢/核心/其他，作為動作 picker 瀏覽維度（補充既有 7 系-family 與搜尋）。
- **`repo.updateSet` + DAO**：per-set 編輯寫回 DB；`WorkoutSet.id` 欄位新增以支援定位更新。
- **`EditValue` 步進器畫面**：per-set reps / weight（kg↔lb）/ rest / RPE 各自可步進編輯，由 SessionDetail 點組開啟。
- **`ExercisePicker` 全面翻新**：多加 `+N` 計數器（重複動作允許、停留清單、按「完成」才返回）；新增「動作型態」movement-pattern 瀏覽分頁，與搜尋 + 系-family 並列；`repo.allExercises()` 新增。
- **`SessionDetail` 重接 Action 模型**：每個 `WorkoutExercise` 渲染一張卡（重複動作產生獨立卡依 actionIndex 排序）、「＋ 加組」帶 carry-previous 預設、點組開 EditValue；統計列縮減為 動作數 + 訓練量KG（KCAL 移除）；休息 stopwatch 移除。
- **死碼清理**：`HomeScreen.kt` + `NewSessionScreen.kt` 刪除（自 P2 起 unreferenced）。

## Out of Scope

- Garmin 推送契約（`garmin-strength/v1`）或 homeclaw-builder 消費端。
- 動作映射表（free-exercise-db → Garmin `exercise_category`/`exercise_name`）。
- Health Connect 授權 bug（另案）。
- 真機 device e2e（需手機）。

## Capabilities

### Modified Capabilities
- `training-core`：`Fatigue` effort scale 由 RIR 五級改為 MoHot RPE 6 段；`SessionDetail` 統計欄移除 KCAL；休息 stopwatch 移除；`ExercisePicker` 加入 multi-add `+N` 模式與 movement-pattern 瀏覽。

### New Capabilities
- `training-core`：**per-set EditValue 步進器**（reps/weight/rest/RPE）；**`MovementPattern` 分類維度**（推/拉/下肢/核心/其他）；**multi-add 動作 picker**（`+N` 計數器、完成才返回、重複動作允許）；**`repo.updateSet`**（per-set 編輯持久化）。
