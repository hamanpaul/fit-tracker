# tools

`build_exercise_library.py`：由 `exercises.src.json`（free-exercise-db 873 英文快照，Unlicense）
產生 `app/src/main/assets/exercises.json`（加 `nameZh`）。

重建：`python3 tools/build_exercise_library.py`

- 翻譯 = glossary 規則（器材+動作+修飾），常用以 OVERRIDE 精修；英文原名保留為副標。
- `family` 不在 JSON，由 app 端 `FamilyClassifier`（runtime，可單測）依 `primaryMuscles` 算。
