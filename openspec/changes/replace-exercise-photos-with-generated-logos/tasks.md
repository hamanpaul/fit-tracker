## 1. 生成契約與並行邊界

- [x] 1.1 將七張 owner-supplied style references 正規命名並記錄 SHA-256 與 style-only 限制
- [x] 1.2 將 `Barbell_Squat` 設為 pilot，剩餘 872 IDs 切成 11 個互斥批次並驗證無缺漏／重複
- [x] 1.3 為 873 個動作建立獨立 movement contracts 與 deterministic English prompts

## 2. Pilot 與全量 Render

- [x] 2.1 生成、actual-pixel audit 並 gate `Barbell_Squat` pilot
- [x] 2.2 Pilot PASS 後讓 11 個批次逐動作生成 1:1 黑白 PNG
- [x] 2.3 Root 逐張檢視 actual pixels、退修缺陷並重新 stamp 最終 SHA
- [x] 2.4 執行全系列 prompt check 與 `fitness_logo_gate.py --fail-on major --detail`

## 3. Asset 建置與 Provenance

- [x] 3.1 新增 fail-closed PNG→256px lossless WebP 建置工具與 checksum manifest
- [x] 3.2 原子替換 `exercise_images/` 的 873 張第三方縮圖並確認無 orphan
- [x] 3.3 新增 metadata／generated-image 分離的 provenance 文件與 README 說明
- [x] 3.4 移除第三方照片下載工具並更新 tools 文件

## 4. Android Runtime Cutover

- [x] 4.1 移除 `ExerciseImages` 的第三方 dataset revision／remote URL surface
- [x] 4.2 移除線上照片設定與未使用的照片 dialog，保留本機 picker 圖示
- [x] 4.3 更新 JVM／Compose／instrumented tests，涵蓋本機-only 行為

## 5. 機械 Gate 與政策

- [x] 5.1 新增 873 IDs／manifest／實際 WebP SHA 全等 gate
- [x] 5.2 新增解碼全部 WebP 的尺寸、單色、對比、前景與乾淨角落 gate
- [ ] 5.3 更新 `CHANGELOG.md [Unreleased]` 並封存本 OpenSpec change
- [ ] 5.4 通過 logo gate、OpenSpec strict、unit、instrumented、assemble、policy 與 preflight

## 6. Debug APK 交付

- [x] 6.1 從通過 gate 的 feature tree 建置 dated debug APK 並計算 SHA-256
- [x] 6.2 僅更新 `test-apks` branch 的 APK 與 `APKS.md`，不得建立 GitHub Release
- [x] 6.3 Push 後由遠端 blob 回讀並核對 APK checksum 與 branch HEAD
