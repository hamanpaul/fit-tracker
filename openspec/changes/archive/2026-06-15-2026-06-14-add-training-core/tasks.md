## 1. 動作庫資料 + 解析（先寫測試）

- [x] 1.1 取得 free-exercise-db JSON 快照存進 `app/src/main/assets/exercises.json`（釘版本，README 標註 Unlicense 出處）
- [x] 1.2 (test) 為 JSON → domain `Exercise` 解析寫 unit test：欄位映射、List 欄位（muscles/instructions）、缺欄位容錯
- [x] 1.3 實作純函式 parser 使測試通過

## 2. 單位換算（先寫測試）

- [x] 2.1 (test) kg↔lb 換算 unit test：`lb=kg×2.2046226218`、往返、顯示四捨五入到 0.1
- [x] 2.2 實作 `WeightUnit` + 純換算函式使測試通過

## 3. 訓練量計算（先寫測試）

- [x] 3.1 (test) tonnage（Σ weightKg×reps）、est-1RM（Epley `w×(1+reps/30)`）、PR（最大 weight/最大 est-1RM）unit test，含邊界（reps=1、空 session）
- [x] 3.2 實作純函式使測試通過

## 4. 休息倒數計算（先寫測試）

- [x] 4.1 (test) 倒數剩餘秒數計算 unit test（起始/經過/結束、暫停可選）
- [x] 4.2 實作純函式使測試通過

## 5. Room 持久化

- [x] 5.1 `ExerciseEntity` / `WorkoutEntity` / `WorkoutSetEntity` + TypeConverter（List 欄位）+ DAO（動作搜尋/篩選、workout+sets 寫讀、聚合）+ `AppDatabase`
- [x] 5.2 `ExerciseSeeder`：首啟/版本升級時解析 assets JSON → 批次 insert（seeded flag/DB 版本控制，僅 seed 一次）
- [x] 5.3 Repository：DAO ↔ domain 轉接

## 6. UI（Compose）

- [x] 6.1 動作庫瀏覽/搜尋（關鍵字 + 部位/器材篩選）
- [x] 6.2 session 記錄：開始 → 加動作 → 逐組記（重量依單位/次數/休息）→ 結束存檔
- [x] 6.3 休息：手動輸入 restSeconds；自動倒數設定（預設關），開啟時記完一組起倒數
- [x] 6.4 趨勢：session tonnage 折線、每動作 volume/est-1RM/PR；座標標示目前單位

## 7. instrumented（模擬器）

- [x] 7.1 Room DAO + seeder instrumented：seed 筆數、搜尋/篩選、workout+sets 寫讀、聚合查詢正確
- [ ] 7.2 （可選，M2 未做）記錄流程關鍵 instrumented

## 8. Docs & changelog

- [x] 8.1 README / module 文件反映 M2 功能與 build/run
- [x] 8.2 `CHANGELOG.md [Unreleased]` entry
