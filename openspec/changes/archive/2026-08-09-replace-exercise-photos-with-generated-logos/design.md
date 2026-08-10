## Context

`training-core` 目前把 free-exercise-db 的 873 張 `0.jpg` 轉成 APK 內 WebP，另保留 opt-in 的 `0.jpg`／`1.jpg` 網路 URL。metadata repo 的 Unlicense 無法單獨證明每張上游照片的權利鏈；同時現行 spec、工具、設定與 dead dialog code 仍會把圖片權利問題帶進 public artifact。

本 change 橫跨生成素材、Android assets/runtime、設定、測試、OpenSpec 與 provenance。使用者提供的七張 PNG 只作為系列風格參考，其中可見的動作或透視錯誤不得複製。

## Goals / Non-Goals

**Goals:**

- 873 個既有 exercise ID 各有一張三秒內可辨識的黑白動作圖示，APK 不再包含或下載第三方 exercise 照片。
- 每張圖先有獨立 movement contract，經英文 prompt 生圖、actual-pixel review、SHA 綁定後才轉成 APK WebP。
- metadata 與生成圖片各自有明確來源、revision／生成方法、權利依據與 checksum manifest。
- 以可執行 gate 保證 ID 覆蓋、prompt determinism、manifest hash 與單色像素不變量，不用靜態全域宣稱取代 runtime 驗證。

**Non-Goals:**

- 不改 873 筆 metadata、中文名稱、Room schema、exercise ID 或 Garmin mapping。
- 不提供逐格動作動畫、起始／結束兩張連環圖或醫療級姿勢教學。
- 不重新主張上游照片的授權，也不把任何第三方照片作為生圖輸入。

## Decisions

### 1. Runtime 改為全離線單圖

只保留 `exercise_images/<id>.webp` 的本機 asset URI。刪除遠端 URL、設定開關與未被 UI 呼叫的全螢幕照片 dialog，從能力面移除第三方圖片下載，而不是只把預設值關閉。

替代方案是保留 opt-in 網路照片；這仍會把未釐清權利內容暴露為產品功能，無法滿足 issue #63。

### 2. 以 high-resolution reviewed PNG 作 source of truth

生圖輸出為至少 1024×1024 的 1:1 PNG；每張經 11 項 actual-pixel audit 並以 SHA-256 綁定。建置工具只接受 gate 通過且 hash 相符的 PNG，再縮成 256×256 lossless WebP，並輸出包含 spec/prompt/audit/source/output hashes 的 manifest。

直接只保存 256px WebP 雖較小，但會失去可重審來源；保存第三方照片再做 style transfer 則會重新引入來源像素與權利風險。

### 3. Pilot-first、互斥批次、root 逐張放行

先以 `Barbell_Squat` 驗證系列風格、橫槓透視、四肢與負重路徑。Pilot 通過後才讓 11 個互斥 batch render；每個 worker 只寫自己清單中的 IDs。Worker audit 是候選證據，最終整合前仍由 root 直接看 actual pixels 並可退修。

### 4. Metadata 與圖片 provenance 分離

`exercises.json`／`tools/exercises.src.json` 繼續記錄 free-exercise-db immutable revision 與 Unlicense，`images` 欄位只視為未使用的上游 metadata。生成圖另外記錄 owner-supplied style references、prompt/spec/audit hashes、生成日期與 project-generated asset kind。README 不再把 metadata license 延伸到圖片。

### 5. 全稱宣稱由機械 gate 支撐

JVM gate 檢查 873 IDs、manifest 與實際檔名／SHA 一一相符；instrumented gate 解碼所有 WebP 並檢查尺寸、低色彩度、前景比例、乾淨角落與基本對比。語意正確性仍由 actual-pixel audit 負責，不能由像素 heuristic 自證。

## Risks / Trade-offs

- [873 張生圖容易出現重複的解剖或器械錯誤] → pilot-first、互斥批次、逐張 audit、root 退修與 fail-closed gate。
- [極簡單一姿勢無法完整教學] → 圖示只負責辨識，詳細動作仍由既有 instructions 提供。
- [high-resolution source 增加 repo 體積] → 僅保留最終通過版本；APK 使用 256px lossless WebP，discarded variants 不入版控。
- [像素 gate 可能把單色錯誤姿勢誤判 PASS] → gate 明文限定結構檢查；語意、人體、器械與混淆測試由 actual-pixel audit。
- [移除舊 preference 後裝置仍留 DataStore key] → key 不再被讀取，對 runtime 無影響；reset 不需特別遷移。

## Migration Plan

1. 建立 movement contracts、prompts 與 `Barbell_Squat` pilot，pilot gate 綠後才展開批次。
2. 完成 873 張 actual-pixel audit，產生 PNG→WebP manifest，原子替換 assets 目錄。
3. 移除網路圖片 API／設定／dead dialog，更新 tests、README、provenance、OpenSpec、CHANGELOG。
4. 執行 logo gate、asset manifest/pixel gates、unit/instrumented/policy/preflight/build。
5. 從通過 gate 的 feature tree 建置 debug APK，只發佈到 `test-apks` branch 並以遠端 blob checksum 回驗。

Rollback：回退 feature commit 即可恢復舊 assets/runtime；`test-apks` artifact 是獨立 branch，不建立 GitHub Release。

## Open Questions

- 無。輸出採白底、不使用透明背景，以避免額外透明處理與 Android theme 對比差異。
