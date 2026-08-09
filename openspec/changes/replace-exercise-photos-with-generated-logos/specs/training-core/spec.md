## MODIFIED Requirements

### Requirement: Exercise demo images (bundled thumbnails + online full-size)
App SHALL 為動作庫每一動作提供一張專案生成、離線可用的單色動作圖示：APK assets 內 256×256 WebP，每動作 1 張；runtime MUST NOT 打包、下載或顯示 free-exercise-db 的第三方 exercise 照片。圖片路徑一律由動作 id 以純邏輯推導，不進資料庫 schema。

#### Scenario: picker 列表離線圖示
- **WHEN** 使用者在 ExercisePicker 任一瀏覽模式檢視動作列表
- **THEN** 每列顯示該動作的本機生成圖示（48dp）
- **AND** 圖示缺漏時顯示占位圖示，不影響列表操作

#### Scenario: 不提供第三方照片載入面
- **WHEN** App 顯示任一動作或訓練設定
- **THEN** 不提供第三方全尺寸照片 URL、下載開關或照片 dialog
- **AND** 不因顯示動作圖示而發出網路請求

#### Scenario: 路徑由 id 推導
- **WHEN** 需要任一動作的圖示 asset 路徑
- **THEN** 由純邏輯 `ExerciseImages` 以動作 id 推導 `exercise_images/<id>.webp`
- **AND** 不存在對應第三方照片的 runtime URL API

#### Scenario: 全量資產與 provenance 一一對應
- **WHEN** 執行 asset manifest gate
- **THEN** `exercises.json` 的 873 個唯一 ID、WebP 檔名與 manifest entries 完全相等
- **AND** 每筆 manifest 的 WebP SHA-256、source PNG SHA-256、spec、prompt 與 audit hash 均可核對

#### Scenario: 全量單色像素不變量
- **WHEN** instrumented gate 解碼 873 個打包 WebP
- **THEN** 每張均為 256×256、近單色、高對比、前景比例有界且角落乾淨的圖示
- **AND** 任一檔案不符合即使 build 成功也判定 gate 失敗

#### Scenario: 動作語意由實際像素審核
- **WHEN** 任一圖示完成最後一次 render
- **THEN** 其 audit MUST 直接檢視 actual pixels，逐項記錄 movement identity、anatomy、joint geometry、equipment topology、perspective、load/contact、occlusion、series style、small-size legibility、artifact 與 confusion test
- **AND** audit SHA-256 MUST 對應目前 source PNG；prompt 或 renderer caption 不得代替此審核
