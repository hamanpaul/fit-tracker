# training-core Specification

## Purpose
TBD - created by archiving change 2026-06-14-add-training-core. Update Purpose after archive.
## Requirements
### Requirement: Offline exercise library seeded from bundled dataset
App SHALL 內建 free-exercise-db 動作庫並於首次啟動 seed 進本地 DB，離線可搜尋與篩選。

#### Scenario: 首啟 seed 一次
- **WHEN** App 首次啟動（或 DB 版本升級）
- **THEN** 解析 bundled `assets/exercises.json` 並批次寫入動作庫
- **AND** 後續啟動不重複 seed（以 DB 版本 / seeded flag 控制）

#### Scenario: 離線搜尋與篩選
- **WHEN** 使用者以關鍵字搜尋或依部位/器材篩選動作
- **THEN** 不需網路即可從本地動作庫回傳結果

### Requirement: Workout session logging persisted locally
App SHALL 讓使用者記錄訓練 session：每動作多組、每組記重量與次數，並持久化於本地。

#### Scenario: 記錄並存檔一個 session
- **WHEN** 使用者開始 workout、加入動作、逐組輸入重量與次數、結束
- **THEN** session 與其所有 set（含 `exerciseId`、`setIndex`、`weightKg`、`reps`、`completedAt`）被寫入本地 DB
- **AND** 重新開啟 App 後該 session 與 sets 可被讀回

#### Scenario: 重量一律以 kg 儲存
- **WHEN** 任一組被寫入
- **THEN** `weightKg` 以公斤儲存，與目前顯示單位無關

### Requirement: Manual rest entry with optional auto-countdown default off
App SHALL 允許手動輸入每組休息秒數；自動倒數計時為設定且**預設關閉**。

#### Scenario: 手動輸入休息
- **WHEN** 使用者於一組輸入休息秒數
- **THEN** 該值存入該組 `restSeconds`

#### Scenario: 自動倒數預設關閉
- **WHEN** 自動倒數設定維持預設
- **THEN** 記完一組不自動起算倒數

#### Scenario: 開啟自動倒數
- **WHEN** 使用者開啟自動倒數設定並記完一組
- **THEN** App 以該組休息秒數或設定的預設秒數起算前景倒數

### Requirement: Training-volume trends
App SHALL 由已記錄資料計算訓練量趨勢：session tonnage、每動作 est-1RM 與 PR。

#### Scenario: session tonnage
- **WHEN** 顯示某 session 的訓練量
- **THEN** tonnage = Σ(`weightKg` × `reps`)

#### Scenario: 每動作 est-1RM 與 PR
- **WHEN** 顯示某動作的歷史
- **THEN** 以 Epley（`1RM = w × (1 + reps/30)`）計算每組 est-1RM，並回報最大 weight 與最大 est-1RM 作為 PR

### Requirement: kg/lb unit conversion (storage stays kg)
App SHALL 支援 kg↔lb 的顯示與輸入換算，內部儲存與計算一律 kg，預設單位 kg。

#### Scenario: 依單位顯示與輸入
- **WHEN** 使用者將單位設為 lb 並輸入重量
- **THEN** 輸入值換算回 kg 儲存；顯示時由 kg 換算為 lb（四捨五入到 0.1）
- **AND** 趨勢與既有資料不因切換單位而改變底層 kg 值

