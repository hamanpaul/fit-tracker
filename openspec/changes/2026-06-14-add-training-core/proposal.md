## Why

`health-integrator` 的 **M2**：復刻 MOHOT 的重訓記錄核心。與 M1 不同，M2 **純本地、完全不依賴帳號/權限**（無 Health Connect / SMB / Garmin），可在開發環境完整 build + 測試。

完整設計見 `docs/superpowers/specs/2026-06-14-m2-training-core-design.md`。M2 的 `WorkoutSetEntity`（exercise / reps / weightKg / time）即是 **M3 推 Garmin 的資料來源**；M2 只做本地記錄與呈現，不推送。

## What Changes

- 內建 free-exercise-db 動作庫（~800，離線 metadata，無圖），首次啟動 seed 進 Room。
- Room 持久化：`ExerciseEntity` / `WorkoutEntity` / `WorkoutSetEntity`。
- 訓練 session 記錄：每動作多組，每組記重量（內部 kg）× 次數 + 可選休息秒數。
- 休息：`restSeconds` 由使用者手動輸入；自動倒數計時為設定，**預設關閉**。
- 訓練量趨勢：session tonnage（Σ weightKg×reps）、每動作 est-1RM（Epley）、PR。
- 單位：內部存 kg，支援 kg↔lb 顯示/輸入換算（預設 kg）。
- Compose UI：動作庫瀏覽/搜尋、session 記錄、休息計時、趨勢。

## Out of Scope

- 動作示範圖（deferred）。
- Garmin 推送與體脂校正顯示（M3）。
- 社群 / 課表範本 / 雲端同步。

## Capabilities

### New Capabilities
- `training-core`：離線重訓記錄 — free-exercise-db 動作庫 seeding、Room session/set 記錄、休息計時（自動倒數選項預設關閉）、訓練量趨勢（tonnage / est-1RM / PR）、kg↔lb 換算。

### Modified Capabilities
（無。）
