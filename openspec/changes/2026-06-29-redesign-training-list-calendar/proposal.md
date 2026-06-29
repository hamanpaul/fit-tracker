## Why

MoHot 重訓列表 UI 重設計 — P2 月曆首頁 + 建立 session 流程（calendar UI）。

P1（`2026-06-29-redesign-training-list-data-foundation`）已建立三層資料模型（`Workout → WorkoutExercise → WorkoutSet`）與 Workout 排程欄位（`subject`/`colorLabel`/`scheduledDate`）及 `createWorkout` repository 方法。P2 在此基礎上加入月曆首頁（MoHot 風格日期優先）、點日建立 session 流程，以及 `WorkoutColor` 純邏輯層（6 色 enum + 月曆映射）。

完整設計見 `docs/superpowers/specs/2026-06-29-mohot-training-list-redesign-design.md`。

> P3（加動作 picker + set 記錄 UI 重做、RPE 段強度、KCAL 移除）為後續獨立 change，不在本案範圍。

## What Changes

- **`WorkoutColor` 純邏輯層**：`WorkoutColor` enum（6 色：RED/ORANGE/YELLOW/GREEN/BLUE/PURPLE）；`CalendarWorkout`（日 level 摘要：date、subject、color）；`CalendarMonth`（`weeks`：Sunday-first 7×N 週格、`entriesByDate`：日期→CalendarWorkout 清單）；`CalendarMapping.toCalendarWorkouts`（Workout list → CalendarWorkout list：`scheduledDate` 或 fallback `startedAt` 決定歸日；`subject` fallback to `name`；`color` 由 `colorLabel` 映射）。
- **`Workout` domain model 擴充**：`toWorkoutDomain` mapper 加入 `subject`/`colorLabel`/`scheduledDate` 欄位讀取（接通 P1 已有的 Entity 欄位）。
- **UI — `CalendarHome`**：月曆格（Sunday-first）+ 月份導覽（上/下月箭頭）+ 每日彩色小點（per-day colored bars，對應當日 workout 顏色）。
- **UI — `DayView`**：點日後顯示該日所有 workouts 清單 + 空日 empty-state + ＋ FAB（帶日期跳 CreateWorkout）。
- **UI — `CreateWorkout`**：subject 文字輸入 + 6 色 picker（`WorkoutColorUi` 色彩對應）+ date + 呼叫 `repo.createWorkout` 寫入後導 SessionDetail。
- **`TrainingRoot` 導覽重接**：月曆為起始畫面；路徑 `Calendar → Day(date) → Create(date) → SessionDetail`；舊 `Home`/`New`（地點＋部位）留磁碟但 unreferenced。

## Out of Scope

- P3：加動作 picker（多加 +N）、set 記錄 UI 重做、RPE 段強度（取代疲勞度 chip）、KCAL 計算移除。
- 舊 `Home`/`New` 檔案清理（intentionally left on disk，unreferenced）。
- Garmin 推送契約（`garmin-strength/v1`）或 homeclaw-builder 消費端。
- Health Connect 授權 bug（另案）。

## Capabilities

### Modified Capabilities
- `training-core`：Workout domain model 加入 `subject`/`colorLabel`/`scheduledDate`（mapper 接通 P1 已有的 Entity 欄位）；navigation 由地點＋部位 flat 首頁改為月曆首頁，路徑 `Calendar → Day → Create → SessionDetail`。

### New Capabilities
- `training-core`：**月曆首頁**（MoHot 風格，month grid + 每日彩色標記）；**點日建立 session**（DayView 空日提示 + CreateWorkout 表單：subject/color/date）；**`WorkoutColor` 純邏輯層**（6 色 enum + CalendarMonth Sunday-first 週格 + CalendarMapping workout→日映射）。
