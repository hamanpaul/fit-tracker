# training-core delta

## ADDED Requirements

### Requirement: In-place upgrade keeps existing records
App 改名後 MUST 沿用原本的 applicationId `com.hamanpaul.healthintegrator`、資料庫檔名 `health-integrator.db` 與 Room schema，使既有安裝直接覆蓋升級後仍讀得到全部訓練紀錄。

#### Scenario: 由 health-integrator 升級
- **WHEN** 使用者在已有訓練紀錄的 health-integrator 上，覆蓋安裝同一金鑰簽署的 fit-tracker
- **THEN** 所有 workouts、actions、sets 與重訓偏好保持不變
- **AND** Room identity hash 與升級前相同，不觸發 destructive migration

### Requirement: Cached reads never serve stale data
月曆、動作庫、訓練詳情、參數回顧與「歷史」清單 MAY 快取於記憶體，但任何成功寫入後的下一次讀取 MUST 反映資料庫最新內容。

#### Scenario: 寫入後讀取
- **WHEN** 任何 workout、動作或組數的寫入成功後，再次讀取月曆、訓練詳情、參數回顧或歷史清單
- **THEN** 結果與直接查詢資料庫一致

#### Scenario: 記憶體搜尋與 SQL 搜尋一致
- **WHEN** 使用者以中文或英文關鍵字搜尋動作
- **THEN** 結果與順序同原本的 `searchZh` 查詢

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
- **THEN** workout 的 `scheduledDate` 改為放開時標籤中心所在的日期；放在原日期或月格外則不變

### Requirement: Per-set fatigue rating mapped to RIR
App SHALL 讓每組可選記強度，採 MoHot 6 段 RPE 量表（取代原 RIR 五級）；強度只存本地。

#### Scenario: 記錄 RPE 段
- **WHEN** 使用者於一組選擇強度
- **THEN** 以 MoHot 6 段之一存入該組 `fatigue`：Warm-Up / 1–3 Easy / 4–6 Moderate / 7–8 Hard / 9 Very Hard / 10 Maximal

#### Scenario: 強度可不填
- **WHEN** 使用者未選強度
- **THEN** 該組 `fatigue` 為空，不影響存檔

### Requirement: Resettable local user preferences
App SHALL 提供已確認的 user preferences reset，清除使用者可調整的重訓偏好並恢復既有 defaults，但 MUST 原子保留 `exercise_library_version`。

#### Scenario: reset training preferences
- **WHEN** 使用者確認 reset
- **THEN** weight unit、bodyweight、MET 與 locations 的 stored values 被移除並讀回既有 defaults
- **AND** 當前 `exercise_library_version` 保持原值，不觸發不必要的 exercise reseed

#### Scenario: 取消 training preferences reset
- **WHEN** 使用者取消或 dismiss reset confirmation
- **THEN** DataStore 與目前 UI values 均不改變

### Requirement: Evidence-backed CRUD scope matrix
App release evidence MUST 列出 user-owned resources 的 CRUD 結果與 intentionally N/A resources，不得以未測試推論宣稱 CRUD complete。

#### Scenario: user-owned matrix complete
- **WHEN** issues #26/#30 準備關閉
- **THEN** evidence matrix 覆蓋 Workout create/read/update/delete、Action create/read/delete、Set create/read/update/delete、Locations create/read/update/delete、training prefs reset
- **AND** 每列連結自動測試或 manual smoke 結果

#### Scenario: system-owned resources 標示 N/A
- **WHEN** matrix 列出 exercise catalog
- **THEN** user CRUD 標示 intentionally N/A 並說明其 system/external ownership

## REMOVED Requirements

### Requirement: Resettable SMB configuration and scheduling
**Reason**: SMB 匯出功能已移除。
**Migration**: 無；App 不再有任何網路存取。
