## Why

MoHot 重訓列表 UI 重設計 — P4 polish/hardening pass（非功能性）。

P1–P3 已落地完整三層資料模型、月曆首頁、add-exercise、set-logging 操作流程。P4 是在 P3 merge 後的清理回合：修正原子性缺陷（Action/Set index race）、消除 N+1 查詢、移除從未真正活躍的死碼，以及三個 UX 小修（展開持久化、null rest、重量格式）。無新 user feature、無 DB schema/版本變更。

完整設計見 `docs/superpowers/specs/2026-06-29-mohot-training-list-redesign-design.md`。

## What Changes

- **原子 index 指派（P4.1）**：`WorkoutDao.insertActionNext` 與 `insertSetNext` 改以 `@Transaction` + `SELECT MAX(...)+1` 原子指派 actionIndex / setIndex，消除多執行緒 race。`actionsForWorkout` 的 N+1 查詢（先取 action list、逐筆再查 sets）改以 `@Relation` 單次載入（`ActionWithSets` data class + `actionsWithSets` DAO 方法）。無 DB schema 或版本變更。
- **死碼清理（P4.2）**：`Calories`（class + unit tests）、`RestCountdown`（class + tests）、`SessionNaming`（class + tests）、`TrainingRepository.startWorkout`、auto-countdown 設定端到端（`TrainingPrefs.autoRestCountdownEnabled`/`defaultRestSeconds` 存取器、`SettingsScreen` 倒數切換開關、`TrainingRoot` 相關狀態）全部移除；程式碼不再保留任何 calories 估算或 auto-countdown 基建。
- **UX 小修（P4.3）**：卡片展開狀態 hoisted 至 `TrainingRoot`（跨導覽持久化）；`EditValue` null-rest 修正（未觸碰步進器時 `onConfirm` 傳回 `null` 而非 `0`）；EditValue 重量顯示去除 trailing `.0`；`TrainingRoot` `now` 計算一次，Day/Create 頂 bar 標題顯示日期字串。

## Out of Scope

- Garmin 推送契約（`garmin-strength/v1`）或 homeclaw-builder 消費端。
- 動作映射表（free-exercise-db → Garmin `exercise_category`/`exercise_name`）。
- 真機 device e2e（需手機）。
- 新 user-facing 功能。

## Capabilities

### Modified Capabilities
- `training-core`：auto-countdown 設定與程式碼基建完全移除（P4.2）；`actionsForWorkout` 以 `@Relation` 單次查詢取代 N+1（P4.1 hardening）。

### Removed Capabilities
- `training-core`：`Per-session estimated calories from bodyweight and MET` — `Calories` class 及其 unit tests 完全移除（P4.2 dead-code removal）；此 capability 不再存在。
