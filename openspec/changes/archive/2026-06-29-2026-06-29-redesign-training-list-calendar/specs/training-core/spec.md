## ADDED Requirements

### Requirement: Calendar-first training home with monthly grid
App SHALL 以月曆為首頁，呈現 Sunday-first 月格與每日彩色 workout 標記，並支援上/下月導覽。

#### Scenario: Sunday-first 月格
- **WHEN** 使用者開啟訓練首頁
- **THEN** 以月份為單位呈現 7×N 週格（週日為第一欄），當月每日可見

#### Scenario: 每日彩色 workout 標記
- **WHEN** 某日有 ≥1 個 workout（已排程 `scheduledDate` 或已進行 `startedAt` 歸此日）
- **THEN** 該日格顯示對應 WorkoutColor 的彩色標記（≥1 個 colored bar）

#### Scenario: 月份導覽
- **WHEN** 使用者點上/下月箭頭
- **THEN** 月格切換至前/後月，已有 workout 的日期標記隨之更新

### Requirement: Tap-day day-view with empty-state and create entry
App SHALL 讓使用者點日後進入該日 workout 清單；無 workout 時呈現 empty-state；可由 FAB 新建。

#### Scenario: 點日顯示當日 workouts
- **WHEN** 使用者點月曆某日
- **THEN** 進入 DayView，列出該日所有 workout（subject 或 name + 顏色）

#### Scenario: 空日 empty-state
- **WHEN** 使用者點無 workout 的日期
- **THEN** DayView 顯示空日提示（empty-state）

#### Scenario: FAB 由 DayView 建立新 workout
- **WHEN** 使用者在 DayView 點 ＋ FAB
- **THEN** 帶入當日日期跳轉至 CreateWorkout 表單

### Requirement: Create-on-day form persisting via createWorkout
App SHALL 提供「建立 session」表單：subject 輸入 + 6 色 picker + 日期 + 呼叫 `repo.createWorkout` 寫入後導 SessionDetail。

#### Scenario: 建立 session 帶 subject + color + date
- **WHEN** 使用者於 CreateWorkout 填入 subject、選擇顏色、確認日期後送出
- **THEN** 呼叫 `repo.createWorkout`（含 subject/colorLabel/scheduledDate），成功後導向 SessionDetail

#### Scenario: 6 色 picker
- **WHEN** 使用者於 CreateWorkout 選色
- **THEN** 可由 WorkoutColor 六色（RED/ORANGE/YELLOW/GREEN/BLUE/PURPLE）中擇一，選中色以 `WorkoutColorUi` 色彩呈現

### Requirement: Sunday-first calendar grid pure logic
App SHALL 以 pure-JVM 邏輯建立 Sunday-first 月格（`CalendarMonth.weeks`）、日期→workout 映射（`entriesByDate`）及 workout→CalendarWorkout 轉換（`CalendarMapping.toCalendarWorkouts`）。

#### Scenario: workout 歸日規則
- **WHEN** `CalendarMapping.toCalendarWorkouts` 轉換 workout 清單
- **THEN** 有 `scheduledDate` 者歸 scheduledDate；無則 fallback 至 `startedAt` 日；`subject` 空時 fallback 至 `name`；`color` 由 `colorLabel` 映射至 `WorkoutColor`
