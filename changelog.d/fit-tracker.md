---
type: change
scope: training
---
專案改名 `fit-tracker`，只保留重訓；開啟 App 直接進入重訓月曆。移除體脂同步、Health Connect、SMB、Garmin 匯出、問題回報與所有網路權限。改以 R8 release build 交付；月曆、動作庫、訓練詳情、參數回顧與歷史清單改用記憶體快取，搜尋改為單次掃描，縮圖改為內建解碼。修正月曆拖曳改期無法使用、回到月曆後仍可能開啟過期的訓練、連點「建立」重複建立、連點排序可能存成較早的順序、磅數訓練量顯示過長小數、清空體重／MET 不會存檔，以及 `versionName` 與 `VERSION` 不一致（issue #65）。升級時刪除舊的 SMB 帳密與同步設定。`testpilot.sh` 只自動選用模擬器，避免測試清掉手機上的訓練紀錄。applicationId、資料庫檔名與 Room schema 不變，覆蓋升級會保留既有訓練紀錄。（OpenSpec `focus-on-strength-training`）
