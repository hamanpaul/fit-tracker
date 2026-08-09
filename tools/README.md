# tools

`build_exercise_library.py`：由 `exercises.src.json`（free-exercise-db 873 英文快照，Unlicense）
產生 `app/src/main/assets/exercises.json`（加 `nameZh`）。

重建：`python3 tools/build_exercise_library.py`

- 翻譯 = token/片語級組合（器材字吞掉、修飾詞入 `(…)` 後綴、片語→單字 glossary 由長到短貪婪比對），
  長尾以 OVERRIDE 精修（97 筆）；英文原名保留為 UI 副標。
- fail-on-untranslated：產出 nameZh 殘留非白名單（EZ/TRX/BOSU/RDL/JM）英文 token 時 exit 1 並列出清單。
  白名單與 `ExerciseNameZhTest`（JVM，直接驗 assets）同步。
- `family` 不在 JSON，由 app 端 `FamilyClassifier`（runtime，可單測）依 `primaryMuscles` 算。

`prepare_fitness_logo_batches.py`：將 `Barbell_Squat` 保留為 pilot，其他 872 個動作 ID
穩定切成 11 個互斥批次，輸出至 `artwork/fitness-action-logos/batches/`；每筆同時
記錄原始 `source_exercise_id` 與符合原始 fitness-logo gate 的 `NN-<slug>` logo ID。

重建：`python3 tools/prepare_fitness_logo_batches.py`

`build_fitness_logo_series.py`：依 batch mapping 與 873 份 movement specs 產生全系列
`series.json`。`--check` 以 byte-for-byte comparison 防止 mapping 或路徑 drift。

```bash
python3 tools/build_fitness_logo_series.py --write
python3 tools/build_fitness_logo_series.py --check
```

`fitness_logo_gate.py` 是本次生成使用的 `fitness-action-logo-pipeline` gate
位元組完全相同快照（SHA-256
`cc4e8eb138f385ba26c6df86bcf587dac9232d93a51e21e6ae1a77334fcdd969`）。
`run_fitness_logo_gate.py` 先驗證該固定 hash，再執行完整 package、PNG、audit 與
near-duplicate gate；乾淨 checkout 不依賴 user home 另裝 skill。

```bash
python3 tools/run_fitness_logo_gate.py --project artwork/fitness-action-logos
```

`build_exercise_logo_assets.py`：只接受 `fitness-action-logo-pipeline` gate 通過的
873 張 PNG，驗證 movement spec／prompt／actual-pixel audit 與 SHA 後，轉成
256×256 lossless WebP，原子替換 `app/src/main/assets/exercise_images/` 並建立
`exercise_logo_manifest.json`。工具不下載任何圖片。

建置（明確替換既有 assets）：

```bash
python3 tools/build_exercise_logo_assets.py --build --replace
```

驗證既有 assets、manifest、所有 source hashes 與單色像素契約：

```bash
python3 tools/build_exercise_logo_assets.py --check
```

依賴：Pillow。缺少任一 ID、orphan WebP、audit 非 actual-pixel PASS、hash drift、
非 256×256／非單色／前景比例或角落不合約都會 fail closed。
