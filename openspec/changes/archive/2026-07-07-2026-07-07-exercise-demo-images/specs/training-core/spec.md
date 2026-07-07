## ADDED Requirements

### Requirement: Exercise demo images (bundled thumbnails + online full-size)
App SHALL 為動作庫每一動作提供示範圖：離線可用的打包縮圖（APK assets 內 256px WebP，每動作 1 張，來源 free-exercise-db `<id>/0.jpg`，The Unlicense / public domain 真人照片），與線上載入的全尺寸示範圖（`<id>/0.jpg` 起始、`<id>/1.jpg` 結束姿勢）；圖片路徑一律由動作 id 以純邏輯推導，不進資料庫 schema。

#### Scenario: picker 列表離線縮圖
- **WHEN** 使用者在 ExercisePicker 任一瀏覽模式（搜尋/系/型態）檢視動作列表
- **THEN** 每列前端顯示該動作的打包縮圖（48dp）
- **AND** 縮圖缺漏時顯示占位圖示，不影響列表操作

#### Scenario: 動作卡展開縮圖
- **WHEN** 使用者在 session 明細展開動作卡
- **THEN** set 表上方顯示該動作的打包縮圖（96dp）

#### Scenario: 點縮圖看全尺寸圖與動作說明
- **WHEN** 使用者點動作卡展開區的縮圖
- **THEN** 開啟全螢幕 dialog，以線上 URL 載入 0.jpg 與 1.jpg 全尺寸示範圖（載入中 placeholder 與離線 error fallback 均為打包縮圖）
- **AND** dialog 內顯示該動作 `instructions` 步驟文字

#### Scenario: 路徑由 id 推導
- **WHEN** 需要任一動作的縮圖 asset 路徑或線上全圖 URL
- **THEN** 由純邏輯 `ExerciseImages` 以動作 id 推導（`exercise_images/<id>.webp`；`https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/<id>/<index>.jpg`），無資料庫欄位、無 schema 變更
