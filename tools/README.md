# tools

`build_exercise_library.py`：由 `exercises.src.json`（free-exercise-db 873 英文快照，Unlicense）
產生 `app/src/main/assets/exercises.json`（加 `nameZh`）。

重建：`python3 tools/build_exercise_library.py`

- 翻譯 = token/片語級組合（器材字吞掉、修飾詞入 `(…)` 後綴、片語→單字 glossary 由長到短貪婪比對），
  長尾以 OVERRIDE 精修（97 筆）；英文原名保留為 UI 副標。
- fail-on-untranslated：產出 nameZh 殘留非白名單（EZ/TRX/BOSU/RDL/JM）英文 token 時 exit 1 並列出清單。
  白名單與 `ExerciseNameZhTest`（JVM，直接驗 assets）同步。
- `family` 不在 JSON，由 app 端 `FamilyClassifier`（runtime，可單測）依 `primaryMuscles` 算。

`fetch_exercise_images.py`：由 `exercises.src.json` 的 id 清單下載 free-exercise-db 每動作
`<id>/0.jpg`（起始姿勢），縮成長邊 256px 的 WebP q70，寫入
`app/src/main/assets/exercise_images/<id>.webp`（873 張，約 4.4 MB，打包進 APK 供離線縮圖）。

執行：`python3 tools/fetch_exercise_images.py`（依賴 Pillow、requests）

- 續傳：目標 `.webp` 已存在即跳過，可中斷重跑。
- 緩速：每張間隔 0.2s；HTTP 失敗指數退避重試 3 次；結束報告缺漏 id（有缺漏 exit 1）。
- 全尺寸原圖不打包：app 內點開 dialog 時由 GitHub raw 線上載入（`ExerciseImages.remoteUrl`）。
