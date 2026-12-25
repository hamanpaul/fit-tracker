## Why

紀錄只存在手機的 App 資料夾，正式版又不能用 USB 讀出，換手機或重裝就會全部遺失。正式版過去用建置那台電腦的測試金鑰簽署，換一台電腦建置，手機就裝不上更新。

## What Changes

- 設定頁新增「匯出紀錄」「匯入紀錄」：以系統檔案選擇器存取單一 JSON 檔，不需要新的權限。
- 匯入會先顯示筆數並要求確認，再於單一交易內整份取代；任何一步失敗都保留原有紀錄。
- 正式版固定用一把放在 repo 外的金鑰；沒有金鑰時只產出未簽章的 APK。
- `versionCode` 由 `VERSION` 換算，每版遞增。
- debug 版改為獨立的 App（`.debug`），裝置測試不會碰到正式版。
- 新增 `scripts/android-release.py`，檢查通過才產出要附在 GitHub Release 的 APK。

## Capabilities

### Modified Capabilities

- `training-core`：新增訓練紀錄的匯出與匯入，以及正式版的更新相容性。

## Impact

- 不變：applicationId、資料庫檔名、Room schema（identity hash 相同）、DataStore 名稱與既有紀錄。
- `versionCode` 由固定的 1 改為遞增，升級後不能再用 `adb install -r` 裝回舊版；需要退回時先匯出紀錄。
- 沒有新增相依套件或權限。
