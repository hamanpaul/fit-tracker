# fit-tracker

離線的 Android 重訓記錄 App，復刻 MOHOT 重訓核心。開啟就是重訓月曆；沒有網路權限，資料只存在手機上。原名 `health-integrator`。

## 功能

- 月曆首頁：每日訓練標籤、切換月份、長按拖曳改期。
- 訓練記錄：動作卡、組數（次數、重量、休息、疲勞度），加組時自動帶入上一組的數值。
- 動作庫：873 個中英文動作，可依部位、動作型態、歷史瀏覽或搜尋。
- 參數回顧：每個動作的歷次紀錄；kg／lb 切換。
- 備份：把全部訓練與設定匯出成一個 JSON 檔，換手機或重裝後再匯入。

## Install

從 [Releases](https://github.com/hamanpaul/fit-tracker/releases/latest) 下載 `fit-tracker-<版本>.apk`，在手機上點開安裝；需要 Android 8.0 以上。之後的版本直接覆蓋安裝，訓練紀錄會保留。

若出現 `INSTALL_FAILED_UPDATE_INCOMPATIBLE` 或「與現有套件衝突」，代表手機上的版本是用別把金鑰簽的。**先不要解除安裝**，那會刪除紀錄；請先在「設定 → 匯出紀錄」存檔，再解除安裝、裝新版、匯入。v0.0.4 以前沒有匯出功能，要先在原本建置的電腦上，用原本的金鑰建置本版的 release 覆蓋安裝（金鑰設定見 [`docs/release.md`](docs/release.md)），再匯出。

自行建置（需要 JDK 17 與 Android SDK 36；找不到 SDK 時請設定 `ANDROID_HOME`）：

```bash
./tools/android-gradle :app:assembleDebug
adb install -r app/build/outputs/apk/debug/fit-tracker-debug.apk
```

這樣裝的是「fit-tracker 測試版」，和正式版是兩個獨立的 App，紀錄不共用。正式版的簽章與發行步驟見 [`docs/release.md`](docs/release.md)。

## Usage

1. 在月曆點日期，按「＋」建立訓練。
2. 按「＋ 動作」加入動作，展開動作卡後按「＋ 加組」，點該組即可修改數值。
3. 練完按「結束」。
4. 在「⚙ → 備份」匯出或匯入紀錄。匯入會取代手機上現有的全部紀錄與設定，確認前會先顯示筆數。匯出檔沒有加密，請存放在自己信任的位置；存到雲端硬碟時，請再確認檔案已上傳完成。

測試：

```bash
./tools/android-gradle :app:testDebugUnitTest
ANDROID_SERIAL=<測試裝置> ./tools/android-gradle :app:connectedDebugAndroidTest
```

`connectedDebugAndroidTest` 結束後會解除安裝「fit-tracker 測試版」，測試版裡的紀錄會一併刪除；正式版不受影響。

## Version

`VERSION` 為版號 single source of truth，App 的 `versionName` 直接讀取它；profile：`stage-driven`（policy v1.0.19）。

## 資料來源

- 動作 metadata：[free-exercise-db](https://github.com/yuhonas/free-exercise-db) revision `b0eed061e1c832b3ed815fbaa4b45b3cdc14df49` 的 [dist/exercises.json](https://github.com/yuhonas/free-exercise-db/blob/b0eed061e1c832b3ed815fbaa4b45b3cdc14df49/dist/exercises.json)（The Unlicense），內建 873 筆於 `app/src/main/assets/exercises.json`。來源 bytes、revision、license 與 checksum 詳見 [`docs/exercise-asset-provenance.md`](docs/exercise-asset-provenance.md)；metadata 的 `images` 欄位不會觸發下載或顯示上游照片。
- 動作圖示：每個動作各一張專案生成的黑白火柴人／pictogram，僅離線打包為 256×256 lossless WebP；不包含或載入 free-exercise-db 照片。movement contracts、英文 prompts、actual-pixel audits、來源 PNG 與 APK assets 由 [`app/src/main/assets/exercise_logo_manifest.json`](app/src/main/assets/exercise_logo_manifest.json) 以 SHA-256 綁定。
