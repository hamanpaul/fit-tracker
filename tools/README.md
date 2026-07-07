# tools

`build_exercise_library.py`：由 `exercises.src.json`（free-exercise-db 873 英文快照，Unlicense）
產生 `app/src/main/assets/exercises.json`（加 `nameZh`）。

重建：`python3 tools/build_exercise_library.py`

- 翻譯 = token/片語級組合（器材字吞掉、修飾詞入 `(…)` 後綴、片語→單字 glossary 由長到短貪婪比對），
  長尾以 OVERRIDE 精修（97 筆）；英文原名保留為 UI 副標。
- fail-on-untranslated：產出 nameZh 殘留非白名單（EZ/TRX/BOSU/RDL/JM）英文 token 時 exit 1 並列出清單。
  白名單與 `ExerciseNameZhTest`（JVM，直接驗 assets）同步。
- `family` 不在 JSON，由 app 端 `FamilyClassifier`（runtime，可單測）依 `primaryMuscles` 算。
