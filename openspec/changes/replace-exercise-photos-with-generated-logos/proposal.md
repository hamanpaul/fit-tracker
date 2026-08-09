## Why

目前 APK 內的 873 張真人動作縮圖與可選的線上全尺寸圖都來自第三方資料集，但每張圖片的可再散布權利鏈尚未獲得足夠證明。為關閉 issue #63 並維持離線辨識能力，動作 metadata 與圖片資產必須拆開治理，圖片改由專案自行產生且可機械核對的單色動作圖示。

## What Changes

- 將 873 張打包真人照片全部替換為一動作一張、離線可用的黑白火柴人／pictogram WebP。
- 移除第三方全尺寸照片 URL、網路載入邏輯與「線上高解析示範圖」設定，dialog 僅顯示本機圖示及既有文字步驟。
- 為每張圖建立 movement contract、英文 prompt、actual-pixel audit、來源 PNG 與 SHA-256 綁定，並由 manifest 將其連到 APK WebP。
- 將 free-exercise-db 限縮為 metadata 來源，獨立記錄 immutable revision 與 Unlicense；README 不再把 metadata 授權延伸宣稱為圖片權利證明。
- 加入 fail-closed 驗證，保證 873 個動作 ID 與資產／manifest 一一對應，且所有打包圖都符合單色圖示像素不變量。
- **BREAKING**：移除 `ExerciseImages.remoteUrl`、`DATASET_REV` 圖片用途及 `TrainingPrefs.onlineFullImages` API；既有 DataStore 中的舊 key 將被忽略。

## Capabilities

### New Capabilities

- 無。

### Modified Capabilities

- `training-core`：動作示範圖由「第三方縮圖＋opt-in 線上照片」改為「專案生成、全離線、manifest 綁定的單色圖示」。

## Impact

- Android：`ExerciseImages`、動作圖示 dialog、訓練設定與其 JVM／instrumented tests。
- Assets：`app/src/main/assets/exercise_images/` 的 873 個 WebP 與新的 checksum/provenance manifest。
- Tooling：移除第三方照片下載器，新增由已審核 PNG 建置 WebP 與驗證 manifest 的工具。
- Docs/spec：README、tools 文件、第三方 metadata provenance、CHANGELOG 與 `training-core` 規格。
- 不變：873 筆 exercise metadata、動作 ID、Room schema、既有 workout/sets 與 Garmin payload。
