## 1. 純邏輯與資產

- [x] 1.1 `ExerciseImages` 路徑推導（`assetPath`/`assetUri`/`remoteUrl`），JVM TDD 紅燈先行
- [x] 1.2 `tools/fetch_exercise_images.py`：下載 873 張 0.jpg → 256px WebP q70 → `assets/exercise_images/`（續傳 + 緩速重試 + 缺漏報告）
- [x] 1.3 873 張縮圖產出並 commit；`ExerciseImageAssetsTest` pin asset 完整性

## 2. 依賴與 UI

- [x] 2.1 `io.coil-kt:coil-compose:2.7.0` 依賴（libs.versions.toml + app/build.gradle.kts）
- [x] 2.2 `ExerciseThumb` / `ExerciseImageDialog` 共用元件（Coil asset URI + remote URL，fallback 打包縮圖）
- [x] 2.3 `ExercisePickRow` 前端 48dp 縮圖
- [x] 2.4 `ExerciseCard` 展開區 96dp 縮圖 + 點開全圖 dialog（0.jpg/1.jpg + instructions）；instrumented asset 解碼測試

## 3. 文件與驗證

- [x] 3.1 `README.md` 資料來源敘述更新（縮圖已打包）+ `tools/README.md` 工具說明
- [x] 3.2 `:app:testDebugUnitTest` / `:app:assembleDebug` / `:app:assembleDebugAndroidTest` 全綠
- [x] 3.3 CHANGELOG entry + policy_check + PR（Closes #17）
