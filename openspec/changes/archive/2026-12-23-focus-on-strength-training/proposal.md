## Why

App 實際每天用到的只有重訓記錄。體脂同步與 Garmin 匯出的 NAS 接收端一直沒有建立，卻讓每次啟動先載入 Health Connect、WorkManager、SMB 與加密套件，還要多點一次才進得了重訓頁。

## What Changes

- 專案與 App 改名 `fit-tracker`；開啟 App 直接進入重訓月曆。
- **BREAKING**：移除體脂同步、Health Connect、SMB 設定與匯出、Garmin 匯出、問題回報頁，以及全部網路權限。
- 發行改用 R8 壓縮的 release build。
- 月曆、動作庫、訓練詳情、參數回顧與歷史清單改為記憶體快取；歷史清單與加組預設值改由 SQL 只取需要的列。
- 縮圖改用內建解碼，移除 Coil／OkHttp。
- 修正月曆拖曳改期無法使用。

## Capabilities

### Modified Capabilities

- `training-core`：成為唯一的 capability；新增升級相容與快取一致性要求，移除 SMB reset。

### Removed Capabilities

- `bodycomp-sync`、`garmin-strength-export`

## Impact

- 不變：applicationId、資料庫檔名、Room schema、動作 ID、既有訓練紀錄與重訓偏好、全部保留功能的測試。
- 舊版的 SMB 帳密與同步設定檔會在升級後第一次啟動時刪除。
