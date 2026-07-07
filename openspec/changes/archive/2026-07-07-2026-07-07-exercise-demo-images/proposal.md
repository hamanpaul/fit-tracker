## Why

Issue #17：實機使用回饋——動作 picker 只有文字名稱，建議加動作圖片比較好理解。free-exercise-db dataset 沒有火柴人/線條圖素材，但每動作附 2 張真人照片示範圖（`<id>/0.jpg` 起始、`<id>/1.jpg` 結束姿勢，The Unlicense / public domain），且 873 筆圖片路徑 100% 可由動作 id 推導。

全套原圖約 100 MB 不可打包；256px WebP q70 縮圖（僅 0.jpg）全套約 4.4 MB 可打包 → 採混合方案：離線打包縮圖 + 線上全尺寸圖。

## What Changes

- 新 `tools/fetch_exercise_images.py`：讀 `tools/exercises.src.json` 的 id 清單，下載每動作 `0.jpg` → 縮至長邊 256px WebP q70 → `app/src/main/assets/exercise_images/<id>.webp`（873 張、約 4.4 MB；續傳 + 緩速重試 + 缺漏報告）。
- 純邏輯 `ExerciseImages`（`training/data`，JVM TDD）：`assetPath` / `assetUri` / `remoteUrl` 由動作 id 推導路徑。
- 新依賴 `io.coil-kt:coil-compose:2.7.0`。
- UI：`ExercisePickRow` 前端 48dp 離線縮圖（缺圖 fallback 占位圖示）；`ExerciseCard` 展開區頂部 96dp 縮圖；點縮圖開全螢幕 dialog（Coil 線上載 0.jpg/1.jpg 全尺寸，placeholder 與離線 error fallback = 打包縮圖；顯示既有 `instructions` 步驟文字）。
- 無 Room schema 變更（圖片路徑由 id 推導，不進 DB）；APK 淨增約 4.4 MB。

## Out of Scope

- 火柴人/線條圖風格素材（dataset 不存在；以真人照片示範圖替代）。
- 圖片欄位進 Room / `ExerciseEntity`（不需要）。
- 全尺寸圖打包、預先快取整個動作庫。
- `1.jpg` 縮圖打包（僅打包 `0.jpg` 縮圖；`1.jpg` 只在 dialog 線上載）。

## Capabilities

### Modified Capabilities
- `training-core`：新增動作示範圖 requirement（離線打包縮圖 + 線上全尺寸圖，路徑由動作 id 推導）。
