# 設計：health-integrator M2 — MOHOT 重訓核心

- 日期：2026-06-14
- 狀態：Design（待 implementation plan）
- 專案：`health-integrator`（Android-first）
- 里程碑：**M2**（M1 體重體脂 sync 已實作並開 PR #1）

## 1. 背景與目標

M2 復刻 MOHOT 的重訓記錄核心。與 M1 不同，M2 **完全不依賴帳號/權限**（無 Health Connect、SMB、Garmin），是純本地 App 功能，可在開發環境完整 build + 測試。

**目標**
- 內建大型開源動作庫（free-exercise-db，~800 動作，離線 metadata）。
- 訓練 session 記錄：每動作多組，每組記重量 × 次數（+ 可選休息秒數）。
- 組間休息：可手動輸入休息秒數；**可選**的自動倒數計時（預設關閉）。
- 長期訓練量趨勢：session tonnage、每動作 volume / est-1RM / PR。
- 單位換算：內部一律存 kg，顯示/輸入可在 kg↔lb 切換（預設 kg）。

**非目標（M2 不做）**
- 動作示範圖（free-exercise-db 的圖，deferred）。
- 推送 Garmin Connect、體脂校正顯示（M3）。
- 社群 / 課表範本 / 教練功能。
- 雲端同步（M2 純本地）。

關鍵銜接：M2 的 `SetEntity`（exercise / reps / weightKg / 時間）即是 **M3 推 Garmin 的資料來源**；M2 只負責本地記錄與呈現，不推送。

## 2. 架構（沿用 M1 的 clean-core / adapter 分層）

```
training/                      純 Kotlin domain（JVM 單元測試，TDD 核心）
  Exercise, Workout, WorkoutSet           領域模型
  Tonnage / OneRepMax / PersonalRecord    純函式計算
  WeightUnit + 換算                        kg↔lb 純函式
data/                          Room（模擬器 instrumented）
  entities / DAO / AppDatabase
  ExerciseSeeder                          首啟讀 bundled JSON → seed
  repositories                            DAO ↔ domain 轉接
ui/                            Compose（compile-verified + 關鍵 instrumented）
  library / session / rest / trends 畫面
assets/exercises.json          free-exercise-db metadata（bundled）
```

純計算（tonnage / 1RM / PR / 單位換算 / JSON 解析）與 Android framework 隔離，最大化 JVM 可測面。

## 3. 資料模型（Room）

- **`ExerciseEntity`**：`id`(String，沿用 dataset id/slug)、`name`、`category`、`primaryMuscles`(List，存法見 §10)、`secondaryMuscles`、`equipment`、`mechanic`、`level`、`force`、`instructions`(List)。來源 free-exercise-db；無圖。
- **`WorkoutEntity`**：`id`(autogen)、`startedAt`(epoch millis)、`finishedAt`(nullable)、`note`(nullable)。
- **`WorkoutSetEntity`**：`id`、`workoutId`(FK→Workout)、`exerciseId`(FK→Exercise)、`setIndex`、`weightKg`(Double，**一律 kg**)、`reps`(Int)、`restSeconds`(Int?，使用者輸入)、`completedAt`(epoch millis)。
- 索引：`WorkoutSetEntity` 對 `workoutId`、`exerciseId` 建索引（聚合查詢用）。
- DAO：
  - 動作：關鍵字搜尋、依 `primaryMuscle` / `equipment` 篩選。
  - workout：建立 session、加/改/刪 set、讀某 session 的 sets。
  - 聚合：每日/每 session tonnage、每動作歷史（volume / 最大 est-1RM / 最大 weight）。

## 4. 動作庫 seeding

- `assets/exercises.json` = free-exercise-db 的 JSON（public domain / The Unlicense；於 README 標註出處）。
- 首次啟動（或 DB 版本升級）由 `ExerciseSeeder` 解析 JSON → 批次 insert `ExerciseEntity`。以 DB 版本 / `seeded` flag 控制，僅 seed 一次。
- JSON → domain 的解析為純函式（JVM 單元測試：欄位映射、List 欄位、缺欄位容錯）。

## 5. 記錄流程（MOHOT-like）

1. 開始 workout（建立 `WorkoutEntity`，`startedAt`=now）。
2. 從動作庫加動作（搜尋 / 部位 / 器材篩選）。
3. 對每動作逐組記錄：輸入重量（依目前單位，內部換算成 kg）、次數，可填休息秒數。
4. 記完一組：若「自動倒數」設定**開啟**（預設關閉），以該組 `restSeconds`（或預設秒數）起倒數計時；關閉時不自動計時。
5. 繼續加組 / 加動作。
6. 結束 workout（`finishedAt`=now）存檔。

## 6. 休息計時

- `WorkoutSetEntity.restSeconds`：使用者**手動輸入**（可空）。
- **自動倒數**：一個設定開關（DataStore），**預設關閉**。開啟時，記完一組自動以該組休息秒數或設定的預設秒數起倒數；倒數為前景 UI 計時（M2 不做背景通知/鬧鈴）。
- 倒數的「下一個觸發時間 / 剩餘秒數」計算為純函式（JVM 可測）。

## 7. 訓練量趨勢

- **session tonnage** = Σ(`weightKg` × `reps`)；以時間軸呈現趨勢。
- **每動作**：volume 趨勢、**est-1RM**（Epley：`1RM = w × (1 + reps/30)`）、**PR**（最大 weight、最大 est-1RM）。
- 全部純函式 → JVM 單元測試（含邊界：reps=1、空 session）。

## 8. 單位（kg↔lb 換算）

- 內部儲存與計算一律 **kg**。
- `WeightUnit { KG, LB }` 設定（DataStore，預設 `KG`）。
- 純換算函式：`lb = kg × 2.2046226218`、`kg = lb / 2.2046226218`；顯示四捨五入到 0.1（kg/lb），儲存保留 kg 全精度（避免往返輸入漂移）。
- 輸入時依目前單位換算回 kg 存；顯示時由 kg 換算為目前單位。
- 趨勢圖座標標示目前單位。

## 9. 測試策略

- **純核心（TDD）→ JVM 單元**：tonnage、Epley 1RM、PR、kg↔lb 換算、倒數剩餘秒數、free-exercise-db JSON 解析映射。
- **Room DAO + seeder → 模擬器 instrumented**（此環境可跑）：seed 筆數、搜尋/篩選、workout+sets 寫讀、聚合查詢正確。
- **UI**：compile-verified；記錄流程（加動作→記組→結束）加關鍵 instrumented（可選）。

## 10. 待解細節（plan 階段定案）

- free-exercise-db JSON 的確切取得方式（下載快照存進 `assets/`；釘版本）與授權標註位置。
- `primaryMuscles` 等 List 欄位在 Room 的存法（TypeConverter JSON 字串 vs 關聯表）——傾向 TypeConverter（查詢以 LIKE/正規化欄位輔助）。
- 趨勢圖元件（Compose 自繪 vs 輕量圖表庫）；M2 傾向簡單自繪折線，避免新依賴。
- 記錄流程的 instrumented 覆蓋深度。

## 11. repo / 分支

- 分支 `feature/m2-training-core`（建在 M1 scaffold 上）。M1 PR merge 後此分支 rebase 到 main；M2 自有 openspec change + plan + PR，走同一 pipeline。

## 12. 決策紀錄（brainstorm 結論）

| # | 決策 | 選擇 |
|---|---|---|
| 1 | 動作庫來源 | free-exercise-db（~800，離線 metadata）；首啟 seed Room |
| 2 | 動作圖 | M2 不做（deferred） |
| 3 | 趨勢指標 | tonnage + est-1RM(Epley) + PR |
| 4 | 單位 | 內部存 kg；支援 kg↔lb 顯示/輸入換算（預設 kg） |
| 5 | 休息計時 | restSeconds 手動輸入；自動倒數為選項、**預設關閉** |
| 6 | 持久化 | Room（本地，無雲端同步） |
| 7 | 資料模型銜接 M3 | SetEntity 即 Garmin 推送來源；M2 只存不推 |
