# Changelog

本專案版號依 hamanpaul project policy v1.0.0 `stage-driven` profile 管理。
格式採 `Keep a Changelog` 精神，結合本 repo policy。

## [Unreleased]

### Added
- 重訓列表資料層 P1（training-core v3 data-foundation，MoHot 重設計 P1）：三層 `Workout → WorkoutExercise(Action) → WorkoutSet` Room 資料模型；新 `WorkoutExerciseEntity`（`workout_exercises` 表：`id`/`workoutId` FK→workouts CASCADE/`exerciseId`/`actionIndex`）；`WorkoutSetEntity` 新增 nullable `workoutExerciseId` FK；`WorkoutEntity` 新增 nullable `subject`/`colorLabel`/`scheduledDate`；Room DB v2→v3（`fallbackToDestructiveMigration`，pre-release，無 production data）；`WorkoutDao` 新增 `insertWorkoutExercise`/`exercisesForWorkout`/`setsForWorkoutExercise`；`TrainingRepository` 新增 `createWorkout`/`addAction`/`addSetToAction`/`actionsForWorkout`；`WorkoutExercise` domain model + `SetDraft`；pure-JVM `NewSetDefaults.forNextSet`（同動作卡第一組預設 10 reps/0 kg/30 sec/WARMUP，後續組 carry 上組值）。全 additive — 現有 UI 不變。驗證：NewSetDefaultsTest **2/2 JVM** + WorkoutExerciseDaoTest **2/2** + TrainingRepositoryActionTest **1/1** instrumented + TrainingDaoTest **4/4** 回歸，全綠。OpenSpec change `2026-06-29-redesign-training-list-data-foundation`（`openspec validate --strict` 通過）。
- MoHot 重訓 list 操作邏輯 分析 + 設計（training-core v3 brainstorm，docs-only）：`docs/superpowers/specs/2026-06-29-mohot-training-list-analysis.md`（真實 MoHot 實機探索 17 截圖 + 4 視角 workflow 分析、對截圖逐條對抗式核實、空日操作測試 §7 取得 RPE 量表/Kg Volume 第二資料點/KCAL per-set/carry-previous 等實測）與 `2026-06-29-mohot-training-list-redesign-design.md`（定案設計：月曆首頁 + 點日建立、三層 `Workout→WorkoutExercise(Action)→Set` 模型 + Room migration、加動作搜尋多加 +N + 動作型態分類瀏覽、EditValue 步進編輯、RPE 段強度、carry-previous 新組、移除 KCAL；計算 parity / 休息 stopwatch / 教練平台 / 範本 列 OUT；P1/P2/P3 里程碑切分）。
- Launcher app icon（修復桌面無圖示）：新增向量 adaptive launcher icon（minSdk 26，純 adaptive-icon、無 PNG/mipmap-密度資料夾）。`res/mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml`（含 `monochrome`，支援 Android 13+ themed icon）；`res/drawable/ic_launcher_background.xml` 為 app 主題紫 `#6750A4`（Material3 預設 primary，即畫面按鈕的紫）純色背景；`res/drawable/ic_launcher_foreground.xml` 為白色置中啞鈴（108×108 viewport，圖形控制在中央安全區）。`AndroidManifest.xml` `<application>` 接上 `android:icon` / `android:roundIcon`。驗證：`assembleDebug` 綠、`aapt dump badging` 確認 `application-icon-*` 指向 `res/.../ic_launcher`、模擬器安裝後 launcher 顯示紫底白啞鈴圖示。
- 初始化 `health-integrator` repo：README、Android `.gitignore`、paulsha-conventions policy 檔（`.paul-project.yml`、`VERSION`、4 份 agent convention 檔、`.github/pull_request_template.md`）、OpenSpec scaffold。
- M1 設計 spec：`docs/superpowers/specs/2026-06-14-m1-bodycomp-sync-design.md`（Health Connect 體重體脂 → NAS notes via SMB drop；含 3 里程碑拆解與決策紀錄）。
- OpenSpec change `2026-06-14-add-bodycomp-sync-app`：M1 producer 端（Android App body-comp sync）proposal / tasks / `bodycomp-sync` spec delta（`openspec validate --strict` 通過）。
- M1 實作計畫：`docs/superpowers/plans/2026-06-14-bodycomp-sync-app.md`（13 tasks；Task 1–7 為純 JVM TDD 核心，Task 8–12 為 Health Connect / SMB / WorkManager / Compose 轉接層）。
- M1 producer app 實作（Task 0–12）：Android scaffold（Kotlin/Compose）＋純核心 TDD（`health-bodycomp/v1` payload、`record_uid`、reading 映射、每日去重、21:30 排程計算、syncer 編排、原子 drop；16 unit tests 綠）＋轉接層（Health Connect reader、SMBJ atomic drop writer、EncryptedSharedPreferences SMB 設定、WorkManager 每日 21:30 worker/scheduler、Compose 授權/狀態/設定 UI）。`assembleDebug` 與 `testDebugUnitTest` 皆綠。
- 工具鏈基線（實機 build 校正）：JDK 17、Android SDK android-34/36 + build-tools、Gradle 8.11.1、AGP 8.9.1、Kotlin 2.0.20 + `kotlin.plugin.compose`、compileSdk 36（health-connect 當前版要求）。
- 待裝置/手機驗證（device-side follow-up，未阻擋本 producer）：Health Connect / SMB / WorkManager 的 instrumented 與端到端 e2e。consumer 端 `health-bodycomp-ingest`（homeclaw-builder）為獨立 change。
- M2 設計 spec：`docs/superpowers/specs/2026-06-14-m2-training-core-design.md`（MOHOT 重訓核心：free-exercise-db 離線動作庫 + session 組數記錄 + 休息計時 + 訓練量趨勢 + kg↔lb 換算；不依賴帳號/權限）。
- M2 OpenSpec change `2026-06-14-add-training-core`：`training-core` capability proposal / tasks / spec delta（`openspec validate --strict` 通過）。
- M2 實作計畫：`docs/superpowers/plans/2026-06-14-training-core.md`（16 tasks；純核心 TDD：單位換算/tonnage/Epley 1RM/PR/休息倒數/JSON 解析，Room 持久化 + 模擬器 instrumented，Compose UI）。
- M2 實作（Task 0–15）：free-exercise-db 離線動作庫（873，首啟 seed Room）、訓練 session 組數記錄、kg↔lb 換算、tonnage / Epley est-1RM（reps==1 特例回該重量）/ PR、休息（手動輸入 + 自動倒數選項預設關）、Compose UI（動作庫/session/趨勢 + 體脂/重訓 section nav）。驗證：`assembleDebug` + 全 app suite **26 JVM unit**（M1 17 + M2 9，含核心 TDD）+ **5 模擬器 instrumented**（M2 Room 2：seed 873 / DAO round-trip；M1 WorkManager 3）全綠。
- OpenSpec archive（M1+M2 merge 後）：`add-bodycomp-sync-app`、`add-training-core` 封存至 `openspec/changes/archive/`，spec delta 併入 `openspec/specs/{bodycomp-sync,training-core}/` baseline。
- M3 設計 spec：`docs/superpowers/specs/2026-06-15-m3-garmin-correction-design.md`（推送校正 Garmin：重訓 set 修正既有 activity + HC 體脂推 Garmin 體組成；伺服器端 NAS 複用 M1 傳輸與憑證，feasibility spike 先行）。
- M3 OpenSpec change `2026-06-15-add-garmin-strength-export`：health-integrator producer（workout 結束自動匯出 `garmin-strength/v1` → SMB drop）proposal / tasks / spec delta（`openspec validate --strict` 通過）；garmin-corrector 與實際 Garmin 推送為 homeclaw-builder 另案（需 Garmin 憑證 + spike）。
- M3 實作計畫：`docs/superpowers/plans/2026-06-15-garmin-strength-export.md`（producer：`garmin-strength/v1` payload + workout→payload 映射 + 抽出通用 `SmbFileDropper` + workout 結束自動匯出）。
- M3 producer 實作（health-integrator）：workout 結束自動匯出 `garmin-strength/v1` → SMB drop（`clawed/inbox/garmin-strength`，複用抽出的 `SmbFileDropper`，bodycomp 委派同一元件、Samba 整合回歸綠）；純 payload/映射 TDD。`assembleDebug` + **28 JVM unit** 全綠。下游 `garmin-corrector` 與 Garmin spike 為 homeclaw-builder 另案（需 Garmin 憑證）。
- `CLAUDE.md` 加入「專案追蹤 (Project Tracker)」段（發想 / 架構 / 開發環境 / 里程碑進度 / 未完成・gating / 契約 / 文件索引），作為 repo 內 project tracker；paulsha-conventions 政策 checklist 與 `policy_version` 保留於上方。
- 重訓 UX 重做設計 spec：`docs/superpowers/specs/2026-06-16-training-ux-mohot-redesign-design.md`（training-core v2，MOHOT 忠實復刻）。真機回饋驅動：動作庫保留 873 全翻 zh-tw 並歸 7 系（腿/胸/背/肩/臂/核心/其他）、session 明細卡片 + 可展開 set 表（reps/kg/休息/疲勞度）、疲勞度五級對應 RIR、`{地點}-{部位}-{日期}` 選擇式命名（地點可增改刪）、KCAL 由手填體重+MET 計。契約（`garmin-strength/v1`、`health-bodycomp/v1`）不變，疲勞度只存本地。`.gitignore` 加入 `docs/ref/`（MOHOT UI 參考截圖，不入 repo）。
- OpenSpec change `2026-06-16-redesign-training-ux`：`training-core` 能力 v2 proposal / tasks / spec delta（MODIFIED 動作庫繁中化+7 系、session 名稱+每組疲勞度；ADDED 疲勞度↔RIR、選擇式命名、可增改刪地點、體重/MET 估 KCAL、單一動作參數回顧；`openspec validate --strict` 通過）。
- 實作計畫：`docs/superpowers/plans/2026-06-16-training-ux-mohot-redesign.md`（18 tasks；Task 1–7 純核心 TDD：歸系/疲勞度↔RIR/KCAL/命名/地點/MOHOT 摘要字串/參數回顧聚合，Task 8–11 模型+繁中庫產生（glossary 翻譯器+§6 override）+Room v2+持久化，Task 12–17 Compose UI 重做+導覽，Task 18 全量驗證）。
- 重訓 UX 重做實作（training-core v2，MOHOT 忠實復刻）：
  - 純核心（JVM TDD）：`FamilyClassifier`（primaryMuscles→7 系，有序）、`Fatigue`（暖身/普通/保留次數/疲累/嫑嫑↔RIR 4..0）、`Calories`（MET×體重×時長）、`SessionNaming`（`{地點}-{部位}-{日期}`）、`Locations`（增改刪/去重）、`SetSummary`（`N sets/ X~Y kg/ A~B reps/r W~V sec`）、`ExerciseHistoryAgg`（參數回顧依日期聚合）。
  - 動作庫：保留 free-exercise-db 873，build-time `tools/build_exercise_library.py`（glossary 規則翻譯 + §6 精修 override）為每筆加 `nameZh`；`family` 由 runtime `FamilyClassifier` 依 `primaryMuscles` 算（單一規則來源）。
  - 資料層：`WorkoutSet.fatigue`、`Exercise.nameZh/family`、`Workout.name`；Room v1→v2（`fallbackToDestructiveMigration`，pre-release）；DAO `searchZh`/`byFamily`/`byIds`/`workoutById`；Repository 家族查詢/參數回顧/`finishWorkout` 保留 name；`TrainingPrefs` 持久化 體重/MET/地點清單。
  - UI（Compose，取代舊 3 分頁 `TrainingUi`）：首頁 session 列表 → `{地點}-{部位}-{日期}` 選擇式命名（地點 chip + 「＋新增地點」）→ MOHOT session 明細（統計列 總動作數/總訓練量KG/總消耗量KCAL + 動作卡 + 可展開 set 表 `reps|kg|休息|疲勞度`（加組帶新鮮 setIndex、疲勞度 5 chip）+ 結束自動匯出 `garmin-strength/v1`）→ 按 7 系 + 搜尋的動作 picker → 參數回顧 → 手填設定（體重/MET/單位/自動倒數/地點 CRUD）；`sealed Screen` 導覽。
  - 契約 `garmin-strength/v1`（`exercise_id` 仍為原 slug）、`health-bodycomp/v1` 不變；疲勞度只存本地、不進 payload。
  - 驗證：**50 JVM 單元** + **9 模擬器 instrumented**（seed 873 全有 nameZh/family、fatigue/name round-trip、prefs round-trip、既有 M1/M2 回歸）全綠；`assembleDebug` 綠；`policy_check` 無 failure。

### Fixed
- 重訓 UX 重做最終 review 修正：加組防雙擊 race 並由新鮮 DB count 算 `setIndex`（避免撞號）；LB 模式 set 表頭/輸入標籤改用 `unit.label`（不再固定顯示 kg）；Settings 返回時若有進行中 session 導回 session 明細（非首頁）；動作 picker 切系前先清空，避免閃到上一系清單。
- code review 修正：(C1) 每日 sync worker 失敗時不再以 `finally` + `REPLACE` 取消自己的 retry，改為僅成功時排下一個 21:30，讓 CONNECTED + backoff 達成「連不上當天補送」；(C2) 缺 SMB 設定不再 `failure()` 中斷每日鏈，改 no-op success 並續排；(I1) SMB 改純 `rename(replaceIfExists)` 原子替換、移除前置 `rm` 的無檔空窗；(I5) 狀態頁顯示上次成功同步日期。
- SMB e2e（對本地 Samba 實跑）抓到並修正：rename 開檔原用 `GENERIC_ALL` 被 Samba 回 `STATUS_ACCESS_DENIED`，改用 `DELETE` + `FILE_READ_ATTRIBUTES`（rename 真正需要的最小權限）。新增 `SmbDropWriterIntegrationTest`（連不上 Samba 自動 skip），實證原子 `tmp→rename` 落檔正確、無 `.tmp` 殘留、resend 不重複。
- 測試基建：加速模擬器（WSL + KVM，API 34）上的 WorkManager instrumented 測試 `SyncWorkerInstrumentedTest`（scheduler plumbing + C2 修正，3 綠）。總驗證涵蓋 **16 JVM 單元 + 1 SMB 整合（真實 Samba）+ 3 模擬器 instrumented**，全綠。Health Connect 讀取的真實授權/裝置資料 e2e 仍留手機 manual。
- code review（M2）修正：把已測的計算/prefs 接進 UI — Trends 顯示各次 session tonnage 趨勢、開啟自動倒數時記完一組起前景倒數、加 kg↔lb 單位切換鈕（原本僅後端就緒、UI 未接線）。
- code review（M3 producer）修正：開始 workout 時重置匯出狀態（避免殘留到下一 session）、新增「重新匯出待校正」鈕（實現 spec 的「SMB 不可達可重試」）、匯出失敗加 `Log.w`、結束 workout 不再等 SMB 即回首頁。
- OpenSpec archive（M3 producer merge 後）：`add-garmin-strength-export` 封存至 `openspec/changes/archive/`，spec delta 併入 `openspec/specs/garmin-strength-export/` baseline。
- OpenSpec archive（重訓 UX 重做 PR #7 merge 後）：`2026-06-16-redesign-training-ux` 封存至 `openspec/changes/archive/`，spec delta（MODIFIED 動作庫繁中化+7 系、session 名稱+每組疲勞度；ADDED 疲勞度↔RIR、選擇式命名、可增改刪地點、體重/MET 估 KCAL、單一動作參數回顧）併入 `openspec/specs/training-core/` baseline；`openspec validate --specs` 3 specs 全綠。
