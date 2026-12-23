# training-core delta

## MODIFIED Requirements

### Requirement: Calendar-first training home with monthly grid
App SHALL 以月曆為首頁，呈現 Sunday-first 月格與每日彩色 workout 標記，並支援上/下月導覽；啟動 App 後的第一個畫面 MUST 就是月曆。

#### Scenario: Sunday-first 月格
- **WHEN** 使用者開啟訓練首頁
- **THEN** 以月份為單位呈現 7×N 週格（週日為第一欄），當月每日可見

#### Scenario: 每日彩色 workout 標記
- **WHEN** 某日有 ≥1 個 workout（已排程 `scheduledDate` 或已進行 `startedAt` 歸此日）
- **THEN** 該日格顯示對應 WorkoutColor 的彩色標記（≥1 個 colored bar）

#### Scenario: 月份導覽
- **WHEN** 使用者點上/下月箭頭
- **THEN** 月格切換至前/後月，已有 workout 的日期標記隨之更新

#### Scenario: 啟動直接進入重訓
- **WHEN** 使用者從桌面開啟 App
- **THEN** 第一個畫面是重訓月曆，不需先選擇分頁

#### Scenario: 拖曳改期
- **WHEN** 使用者開啟拖曳後長按某個 workout 標籤並拖到另一天放開
- **THEN** workout 的 `scheduledDate` 改為放開時手指所在的日期；放在原日期或月格外則不變

#### Scenario: 第一個 frame 就是完整月曆
- **WHEN** App 冷啟動
- **THEN** 第一個繪製的 frame 即包含當月所有 workout 標記，不先顯示空月曆再補上
