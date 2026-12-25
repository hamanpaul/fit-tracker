# Changelog

本專案版號依 hamanpaul project policy v1.0.19 `stage-driven` profile 管理。
格式採 `Keep a Changelog` 精神，結合本 repo policy。

## [Unreleased]

## [0.0.5] - 2026-12-25

### Added
- 設定頁新增「匯出紀錄」與「匯入紀錄」：全部訓練與設定存成一個 JSON 檔，換手機或重裝後可以匯入。匯入會先顯示筆數並要求確認，中途失敗時保留原有紀錄；不需要新的權限。

### Changed
- 圖標檢查改用多核心讀圖，由約 25 分鐘縮短到約 3 分鐘，不再逼近 30 分鐘的時限；檢查規則與結果不變。
- 正式版 APK 改附在 GitHub Releases，手機可直接下載安裝；`test-apks` 分支已移除。
- 正式版固定用同一把金鑰簽署，並由 `scripts/android-release.py` 檢查後才產出，之後的版本都能直接覆蓋更新。`versionCode` 改由 `VERSION` 換算並逐版遞增，升級後不能直接裝回舊版。測試版改為獨立的 App（`.debug`），裝置測試不會再刪掉正式版的紀錄。

## [0.0.4] - 2026-12-23

### Changed
- 降低挑選動作頁的記憶體用量：縮圖沒有任何列使用時立刻回收，離開訓練詳情頁時釋放畫面元件，動作名稱等多行文字合併為一個元件。修正挑選頁少數列顯示正常、按「＋」卻沒有反應（v0.0.3 引入）。

## [0.0.3] - 2026-12-23

### Changed
- 畫面由 Jetpack Compose 改為 Android 內建 View，外觀與操作流程不變，降低記憶體用量並縮短啟動時間。月曆在第一個 frame 就畫完整；停止操作後釋放 SQLite 快取與垃圾。拖曳改期改用系統拖放，以手指放開的位置決定日期。修正訓練在別處結束後，詳情頁仍顯示修改按鈕。（OpenSpec `native-views`）

## [0.0.2] - 2026-12-23

### Added
- TestPilot 模擬器 PR 驗證工具（issue #57）：建立 `scripts/testpilot.sh` 工具腳本與 Gradle `testpilot` 驗證任務，支援自動檢索已合併 PR/Commit、模擬器 (AVD) 背景啟動與偵測、執行 Android connected 測試或實機驗證，並提供 `--dry-run` 模式與測試套件 `scripts/test_testpilot.sh`。
- 首頁問題回報按鈕（issue #54）：於 StatusScreen 新增「問題回報」按鈕，點擊時匯集系統版本號、SMB 設定狀態、上次同步時間及 Health Connect 權限狀態，並開啟 GitHub Issue 開立頁面。
- 月曆今日日期高亮顯示（issue #55）：於 `CalendarHome` 渲染月曆時判斷當前日期，並以淡黃色背景 (`#FFF9C4`) 高亮當日格子，方便使用者快速定位當天日期。
- TestPilot 模擬器 PR 驗證工具（issue #57）：新增 `scripts/testpilot.sh` 工具腳本與 Gradle `testpilot` task，支援自動檢索已合併 PR/Commit、模擬器 (AVD) 啟動與偵測、執行 Android connected 測試或實機驗證，並附帶 `scripts/test_testpilot.sh` 測試與 `docs/testpilot.md` 文件。
- 測試 APK 交付規範：明確禁止將測試 APK 發布至 GitHub Releases；測試 APK 必須上傳至 `test-apks` 分支（命名為 `health-integrator-debug-YYYY-MM-DD.apk`）。
- 長按與按鈕調整動作順序（issue #44）：於 `WorkoutDao` 及 `TrainingRepository` 新增 `reorderActions(workoutId, orderedActionIds)` 批次更新 `actionIndex` 排序，並編寫單元測試驗證排序正確性；於 `SessionDetailScreen` 與 `ExerciseCard` 加入順序調整機制（Header 提供上移 `action-move-up-${action.id}` / 下移 `action-move-down-${action.id}` 按鈕及長按手勢），連動觸發 `reorderActions` 寫回資料庫。
- 擴充訓練課表顏色（issue #45）：`WorkoutColor` 擴充至 10 種高對比辨識度顏色（RED, ORANGE, AMBER, YELLOW, GREEN, TEAL, BLUE, INDIGO, PURPLE, PINK），並更新 `WorkoutColorUi` 的 Compose Color 映射與單元測試。
- 月曆訓練排程手勢編輯（issue #41）：支援在月曆層長按並拖動訓練課表至其他日期以直接修改其排程日期（scheduledDate），拖動時支援 graphicsLayer 平移與半透明化平滑視覺反饋。
- CI instrumented test gate（issue #20）：`android-ci` 新增平行 `instrumented-tests` job，於 `ubuntu-latest` 啟用 KVM並使用釘住 `v2.38.0` 的 Android emulator action，在 API 29 x86_64 clean emulator 執行既有 25 個 `:app:connectedDebugAndroidTest`；job 以 25 分鐘 timeout 限制卡住成本，並在成功/失敗時保存 7 天 connected test reports。另新增由 `unit-tests` job 自動執行的 workflow contract check，防止 emulator gate 關鍵設定回歸。

### Changed
- 將 policy manifest 遷移為 `.project-policy.yml`、pin paulsha-conventions v1.0.14，並加入可攜的 Android preflight launcher。
- Issue #63：將 873 張權利鏈未充分證實的第三方 exercise 照片替換成專案生成、逐張 actual-pixel audit 且 SHA 綁定的黑白動作圖示；runtime 改為全離線、移除照片 URL／設定，並加入 metadata／generated-image 分離的 provenance、manifest 與全量 pixel/hash gates。
- 專案改名 `fit-tracker`，只保留重訓；開啟 App 直接進入重訓月曆。移除體脂同步、Health Connect、SMB、Garmin 匯出、問題回報與所有網路權限。改以 R8 release build 交付；月曆、動作庫、訓練詳情、參數回顧與歷史清單改用記憶體快取，搜尋改為單次掃描，縮圖改為內建解碼。修正月曆拖曳改期無法使用、回到月曆後仍可能開啟過期的訓練、連點「建立」重複建立、連點排序可能存成較早的順序、磅數訓練量顯示過長小數、清空體重／MET 不會存檔，以及 `versionName` 與 `VERSION` 不一致（issue #65）。升級時刪除舊的 SMB 帳密與同步設定。`testpilot.sh` 只自動選用模擬器，避免測試清掉手機上的訓練紀錄。applicationId、資料庫檔名與 Room schema 不變，覆蓋升級會保留既有訓練紀錄。（OpenSpec `focus-on-strength-training`）
- 升級 paulsha-conventions policy 至 v1.0.15：同步 `.project-policy.yml`、四份 agent convention 檔（`CLAUDE.md`/`AGENTS.md`/`GEMINI.md`/`.github/copilot-instructions.md`，含 `managed-by` 標記）與 canonical `.github/workflows/policy-check.yml` 的 `policy_version`/`workflow_ref`/`policy_engine_ref` 至新版釘選 commit（`a764806046c410eb4f254ac0b6a8aec8b7559dab`）。
- paulsha-conventions 由 v1.0.15 升至 v1.0.19：同步更新 `.project-policy.yml`、四份 agent convention 檔與 policy workflow 的 release commit pin。GitHub Actions 無法執行期間，以本機 `preflight-ci` 作為合併前的檢查。
- 動作圖片權利鏈與全離線圖示切換（issue #63）：把 873 張 free-exercise-db 真人縮圖替換成一動作一張的專案生成黑白火柴人／pictogram；移除第三方全尺寸照片 URL、線上載入設定與未使用的照片 dialog。每張來源 PNG 均有 movement contract、deterministic English prompt、11 項 actual-pixel audit 與 SHA-256，建置成 256×256 lossless WebP 後再由 APK manifest 綁定 spec/prompt/audit/source/output hashes。另將 free-exercise-db 限縮為 immutable revision `b0eed061` 的 metadata 來源，加入 source／APK notice、全量 ID/hash gate 與 873 張解碼像素不變量；不改 exercise IDs、Room schema、workout data 或 Garmin payload。（OpenSpec `replace-exercise-photos-with-generated-logos`）
- 調整動作組數歷史回顧與建議預設值（issue #56）：歷史組數回顧與建議預設值（NewSetDefaults、ExerciseHistoryAgg、ExerciseUsageAgg）統一依據「上次同動作最後一組」（completedAt / setIndex 最大者）的重量與組數，取代歷史最大值 (max/PR)；並擴充相關單元測試。
- Google Health (Health Connect) 整合 replan 與 UI/設定文案同步（issue #42）：於 `docs/google_health_plan.md` 建立並補齊完整的 Google Health 整合架構與 API/SDK 遷移規劃文件；檢視並更新 `HealthPermissions`、`AppUi`、`SettingsScreen` 等 UI 介面與設定文案為「Google Health (Health Connect)」；新增 `HealthPermissionsTest` 單元測試驗證文案與權限輔助訊息符合規範。
- Policy manifest 改用 canonical `.project-policy.yml`，workflow 與 agent marker 同步 pin v1.0.15，並啟用 `changelog.d` fragment gate。
- 重訓 CRUD 與設定重置完整化（issues #26/#30）：新增 Workout metadata更新與整筆刪除、Action/Set交易式刪除與 owner/lifecycle檢查、刪後 index壓縮、明確 mutation results，並保持 coroutine cancellation 向上傳播；Compose UI加入 confirmed delete、finished child唯讀、success-only `refreshRevision`、Calendar/Day/Detail即時 reload、地點改名與訓練偏好 reset。SMB reset以 checked encrypted-password clear、metadata clear、tagged/awaited WorkManager cancellation及 worker re-arm鎖完成本機停用，並固定揭露已開始或既有遠端 export不會被召回。無 Room schema、`VERSION`、ExercisePicker、Health Connect或 export payload變更；OpenSpec change `complete-training-crud` 已封存。
- 重訓動作 picker 探索改善（issues #28/#29）：搜尋框改為固定顯示，任何 family/pattern/history mode 輸入中英文 query 都切換至全庫結果，清空後恢復原 mode 與展開狀態；空 query 預設 7 大系，展開後依「最近 5 個 distinct → M3 §6 建議動作 → 槓鈴 → 啞鈴 → cable → 器械 → 徒手 → 其他」first-match 去重分段，873 筆 bundled 動作皆可達。無 DB schema、assets dataset 或 VERSION 變更；新增 pure catalog/curated-ID tests、Room whitespace search test 與 Compose mode-restore tests。OpenSpec change `2026-07-15-improve-exercise-picker-discovery` 已封存。
- docs：`CLAUDE.md` Project Tracker 收尾同步（2026-07-07 實機回饋 wave 完結：issues #8/#14/#15/#16/#17 全數修復關閉、CI gates 上線、切出 first release v0.0.1；follow-up：#20 CI instrumented job）。

### Fixed
- `changelog-guard` 改為接受 `changelog.d/*.md` fragment，解除與 fragment 模型的衝突。
  
  該 guard 原本只認 `CHANGELOG.md` 本身有變動，但 policy v1.0.9+ 的 fragment 模型明定
  **不再直接編輯 `CHANGELOG.md [Unreleased]`**，改由 release 時
  `policy-check-changelog collate` 將 `changelog.d/*.md` 併入。兩者衝突的結果是：任何
  遵循現行 fragment 模型的 PR 都會被這個 repo-owned guard 擋下（本次 policy v1.0.15
  升級 PR 即命中）。
  
  改為「改了 `CHANGELOG.md` **或** 新增 `changelog.d/*.md` fragment」皆通過。此為既有
  衝突，非本次升級引入。
- 修正 `changelog.d/48-project-policy-manifest.md` 的非法 `type: chore`（`chore` 不在 fragment 型別白名單內，導致 `collate` 直接以 `FragmentError` 擋下 release）為 `type: change`，內容不變。此缺陷早於本次 policy 1.0.15 升級即已存在（隨 #48 PR 併入 main），本次升級順手修正以讓 `collate` 乾跑通過。
- 重新同步按鈕 UX 與 SMB 條件檢查（issue #52）：點擊「重新同步」按鈕時加入 `evaluateSyncTrigger` 判斷；若 SMB 尚未完成設定，跳出 Toast 提示「請先完成 SMB 設定」；若已設定則發送背景 Task 並跳出 Toast 提示「已觸發重新同步」，避免 UI 缺乏狀態反饋。
- 單刪動作增強與 UI 可用性修正（issue #43）：於 `ExerciseCard` 標題列右側新增直接觸發動作刪除的按鈕（testTag `"action-delete-header"`），使使用者在動作卡片未展開狀態下亦能直接進行單刪動作，並新增 Compose UI 自動化測試驗證刪除流與權限控制。
- 月曆與 UI 導航體驗優化（issues #35/#36/#37/#38/#39/#41）：
  - 星期六與星期日於月曆中分別以藍色與紅色高亮顯示（issue #35）。
  - 月曆訓練色塊替換為顯示訓練科目名稱的 Text 標籤，便於直接查看當日項目（issue #36）。
  - 移除訓練記錄組數卡片展開時的動作縮圖（ExerciseThumb），使其僅在挑選動作畫面顯示（issue #37）。
  - 整合多層返回鍵 BackHandler 處理，除子畫面返回上一頁外，重訓月曆層按返回鍵可回退至體脂同步頁，並在 Manifest 宣告 enableOnBackInvokedCallback 以使 Android 13+ 實機手勢返回與返回鍵正常攔截，避免退回桌面（issue #38）。
  - AndroidManifest.xml 加入 queries 區塊，賦予 Health Connect 套件（com.google.android.apps.healthdata）可見性，並宣告 ViewPermissionUsageActivity 的 activity-alias 註冊，解決 Android 14+ 實機點擊授權沒反應的問題（issue #39）。

## [0.0.1] - 2026-07-07

### Added
- 動作示範圖（training-core，混合方案）：picker 列表（48dp）與動作卡展開區（96dp）顯示離線打包縮圖——free-exercise-db 每動作 `0.jpg` 縮 256px WebP q70，873 張約 4.4 MB 進 `assets/exercise_images/`，**APK 淨增 ~4.4 MB**；圖源 The Unlicense / public domain 真人照片示範圖（dataset 無火柴人素材，以照片替代）。點動作卡縮圖開全螢幕 dialog，以 Coil（新依賴 `io.coil-kt:coil-compose:2.7.0`）線上載入 `0.jpg`/`1.jpg` 全尺寸圖（placeholder 與離線 fallback = 打包縮圖），並顯示既有 `instructions` 步驟文字。純邏輯 `ExerciseImages`（assetPath/assetUri/remoteUrl 由動作 id 推導，JVM TDD；圖片路徑不進 Room schema）；`tools/fetch_exercise_images.py`（續傳 + 緩速重試 + 缺漏報告）產縮圖；`ExerciseImageAssetsTest` pin 873 張 asset 完整性 + instrumented WebP 解碼測試（issue #17）。OpenSpec change `2026-07-07-exercise-demo-images`（`openspec validate --strict` 通過，同 PR archive）。adversarial review 修正：線上全圖改 **opt-in**（設定「線上高解析示範圖」開關，預設關、附第三方連線揭露；關閉時 dialog 僅顯示內建縮圖、零對外連線），`remoteUrl` 釘選 dataset commit `b0eed06`（不再追上游 main，內容不可被上游變動悄悄替換）。
- 重訓 picker 歷史瀏覽維度 + 已加動作 +N seed（issue #15）：(1) `ExercisePicker` 新增「歷史」瀏覽分頁——列出已完課（`finishedAt` 非 null）workout 中實際記過組的動作，每列第三行顯示「最近使用日 · 該日組數摘要」（重用 `SetSummary.line` MoHot 格式），依最近使用新到舊排序（tie-break exerciseId 決定性）；資料鏈 `WorkoutDao.setsFromFinishedWorkouts()`（join workouts、單一 SQL 無 N+1）→ `repo.finishedSets()` → pure-JVM `ExerciseUsageAgg.recentFirst`。(2) `+N` 計數器進場時以當前 workout 既有 action 卡數 seed（`repo.actionsForWorkout` → pure `ExerciseUsageAgg.actionCountsByExercise`），跨 picker 開關持久，忠實 MoHot「停留清單 +N」語意；`ExercisePicker` 新增 `workoutId`/`unit` 參數，`TrainingRoot` 於 `Screen.Picker` 分支傳入（null-guard 仿 Detail）。無 DB schema/版本變更；不做 Apply-historical 預填；HISTORY 分頁不加搜尋框。驗證：ExerciseUsageAggTest 5 案 + ActionCountsByExerciseTest 2 案（JVM）+ WorkoutDaoFinishedSetsTest 2 案（instrumented，模擬器執行由 review 跑）；`testDebugUnitTest` + `assembleDebug` + `assembleDebugAndroidTest` 綠。OpenSpec change `2026-07-07-picker-history-badge`（validate --strict 通過，實作完成後同 branch archive）。
- CI gates（GitHub Actions，issue #8）：新增 `.github/workflows/policy.yml`——每個 PR 呼叫 `hamanpaul/paulsha-conventions` reusable workflow 自動跑 policy 規則全套（caller 釘 tag `v1.0.12`；policy engine 釘 v1.0.8 commit `8337bea081422302707a39d2b03fb4eded132dda`，最後一版 R-09 驗 `CHANGELOG.md [Unreleased]` 的引擎——升級 engine ≥v1.0.9 前需先把 repo 遷移到 `changelog.d/` fragment 流程）；新增 `.github/workflows/android-ci.yml`——PR 與 push main 時於 `ubuntu-latest`（temurin JDK 17 + Gradle cache，runner 內建 Android SDK）跑 `./gradlew :app:testDebugUnitTest :app:assembleDebug`，同 ref 併發自動取消。另補 `changelog-guard` job（adversarial review 修正）：v1.0.8 engine 的 R-09 只驗 `[Unreleased]` 非空、不驗 PR diff，此 job 強制每個 PR 實際修改 `CHANGELOG.md`（`skip-changelog` label 可豁免）。policy 把關自此不再依賴手動 `python3 -m policy_check`。
- 重訓 add-exercise + set-logging 操作 UI P3（training-core v3 logging，MoHot 重設計 P3）：在 P1 Action 模型上落地完整 add-exercise 與 set-logging 流程。(1) `Fatigue` enum 改為 6 個 MoHot RPE 段（Warm-Up / 1–3 Easy / 4–6 Moderate / 7–8 Hard / 9 Very Hard / 10 Maximal），取代原本 RIR 五級；本地存檔，不影響 `garmin-strength/v1` payload。(2) `MovementPattern` classifier（推/拉/下肢/核心/其他），作為動作 picker 瀏覽維度。(3) `repo.updateSet` + DAO，支援 per-set 編輯存回 DB。(4) `EditValue` 步進器畫面：per-set reps/weight（kg↔lb）/rest/RPE 各自可步進編輯。(5) `ExercisePicker` 全面翻新：多加 `+N` 計數器（重複動作允許、停留清單不返回、按「完成」才返回）；新增「動作型態」movement-pattern 瀏覽模式，與搜尋 + 系-family 並列；`repo.allExercises()` 新增。(6) `SessionDetail` 重接 Action 模型：每個 `WorkoutExercise` 渲染一張卡（重複動作產生獨立卡依 actionIndex 排序）、「＋ 加組」帶 carry-previous 預設、點組開 EditValue；統計列縮減為 動作數 + 訓練量KG（KCAL 移除）；休息 stopwatch 移除。`WorkoutSet.id` 新增。死碼清理：`HomeScreen.kt` + `NewSessionScreen.kt` 刪除（P2/P3 已 unreferenced）。驗證：FatigueRpeTest + MovementPatternTest（JVM）、UpdateSetTest（instrumented）、完整 create→multi-add→edit flow 模擬器確認；`assembleDebug` 綠。OpenSpec change `2026-06-29-redesign-training-list-logging`（`openspec validate --strict` 通過）。
- 重訓列表月曆 UI P2（training-core v3 calendar，MoHot 重設計 P2）：pure-JVM 月曆邏輯（`WorkoutColor` 6 色 enum；`CalendarWorkout` 日摘要；`CalendarMonth` Sunday-first 7×N 週格 + `entriesByDate`；`CalendarMapping.toCalendarWorkouts`：`scheduledDate`/`startedAt` 歸日、subject fallback name、color 由 colorLabel 映射）；`Workout` domain model + `toWorkoutDomain` mapper 補接 `subject`/`colorLabel`/`scheduledDate`；三個 Compose 畫面（`CalendarHome` 月格＋月導覽＋每日彩色點、`DayView` 清單＋空日 empty-state＋＋FAB、`CreateWorkout` subject＋6 色 picker＋date→`repo.createWorkout`，附 `WorkoutColorUi` 色彩對應）；`TrainingRoot` 導覽重接（月曆為起始畫面，路徑 `Calendar → Day(date) → Create(date) → SessionDetail`，舊 Home/New 留磁碟 unreferenced）。驗證：CalendarMonthTest **2/2 JVM** + CalendarMappingTest **3/3 JVM** + CreateWorkoutFieldsTest **1/1 instrumented** + 既有回歸全綠；模擬器截圖確認完整 create-on-day 流程。OpenSpec change `2026-06-29-redesign-training-list-calendar`（`openspec validate --strict` 通過）。
- 重訓列表資料層 P1（training-core v3 data-foundation，MoHot 重設計 P1）：三層 `Workout → WorkoutExercise(Action) → WorkoutSet` Room 資料模型；新 `WorkoutExerciseEntity`（`workout_exercises` 表：`id`/`workoutId` FK→workouts CASCADE/`exerciseId`/`actionIndex`）；`WorkoutSetEntity` 新增 nullable `workoutExerciseId` FK；`WorkoutEntity` 新增 nullable `subject`/`colorLabel`/`scheduledDate`；Room DB v2→v3（`fallbackToDestructiveMigration`，pre-release，無 production data）；`WorkoutDao` 新增 `insertWorkoutExercise`/`exercisesForWorkout`/`setsForWorkoutExercise`；`TrainingRepository` 新增 `createWorkout`/`addAction`/`addSetToAction`/`actionsForWorkout`；`WorkoutExercise` domain model + `SetDraft`；pure-JVM `NewSetDefaults.forNextSet`（同動作卡第一組預設 10 reps/0 kg/30 sec/WARMUP，後續組 carry 上組值）。全 additive — 現有 UI 不變。驗證：NewSetDefaultsTest **2/2 JVM** + WorkoutExerciseDaoTest **2/2** + TrainingRepositoryActionTest **1/1** instrumented + TrainingDaoTest **4/4** 回歸，全綠。OpenSpec change `2026-06-29-redesign-training-list-data-foundation`（`openspec validate --strict` 通過）。
- MoHot 重訓 list 操作邏輯 分析 + 設計（training-core v3 brainstorm，docs-only）：`docs/superpowers/specs/2026-06-29-mohot-training-list-analysis.md`（真實 MoHot 實機探索 17 截圖 + 4 視角 workflow 分析、對截圖逐條對抗式核實、空日操作測試 §7 取得 RPE 量表/Kg Volume 第二資料點/KCAL per-set/carry-previous 等實測）與 `2026-06-29-mohot-training-list-redesign-design.md`（定案設計：月曆首頁 + 點日建立、三層 `Workout→WorkoutExercise(Action)→Set` 模型 + Room migration、加動作搜尋多加 +N + 動作型態分類瀏覽、EditValue 步進編輯、RPE 段強度、carry-previous 新組、移除 KCAL；計算 parity / 休息 stopwatch / 教練平台 / 範本 列 OUT；P1/P2/P3 里程碑切分）。
- Launcher app icon（修復桌面無圖示）：新增向量 adaptive launcher icon（minSdk 26，純 adaptive-icon、無 PNG/mipmap-密度資料夾）。`res/mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml`（含 `monochrome`，支援 Android 13+ themed icon）；`res/drawable/ic_launcher_background.xml` 為 app 主題紫 `#6750A4`（Material3 預設 primary，即畫面按鈕的紫）純色背景；`res/drawable/ic_launcher_foreground.xml` 為白色置中啞鈴（108×108 viewport，圖形控制在中央安全區）。`AndroidManifest.xml` `<application>` 接上 `android:icon` / `android:roundIcon`。驗證：`assembleDebug` 綠、`aapt dump badging` 確認 `application-icon-*` 指向 `res/.../ic_launcher`、模擬器安裝後 launcher 顯示紫底白啞鈴圖示。
- 初始化 `health-integrator` repo：README、Android `.gitignore`、paulsha-conventions policy 檔（`.paul-project.yml`、`VERSION`、4 份 agent convention 檔、`.github/pull_request_template.md`）、OpenSpec scaffold。
- M1 設計 spec：`docs/superpowers/specs/2026-06-14-m1-bodycomp-sync-design.md`（Health Connect 體重體脂 → NAS notes via SMB drop；含 3 里程碑拆解與決策紀錄）。
- OpenSpec change `2026-06-14-add-bodycomp-sync-app`：M1 producer 端（Android App body-comp sync）proposal / tasks / `bodycomp-sync` spec delta（`openspec validate --strict` 通過）。
- M1 實作計畫：`docs/superpowers/plans/2026-06-14-bodycomp-sync-app.md`（13 tasks；Task 1–7 為純 JVM TDD 核心，Task 8–12 為 Health Connect / SMB / WorkManager / Compose 轉接層）。
- M1 producer app 實作（Task 0–12）：Android scaffold（Kotlin/Compose）＋純核心 TDD（`health-bodycomp/v1` payload、`record_uid`、reading 映射、每日去重、21:30 排程計算、syncer 編排、原子 drop；16 unit tests 綠）＋轉接層（Health Connect reader、SMBJ atomic drop writer、EncryptedSharedPreferences SMB 設定、WorkManager 每日 21:30 worker/scheduler、Compose 授權/狀態/設定 UI）。`assembleDebug` 與 `testDebugUnitTest` 皆綠。
- 工具鏈基線（實機 build 校正）：JDK 17、Android SDK android-34/36 + build-tools、Gradle 8.11.1、AGP 8.9.1、Kotlin 2.0.20 + `kotlin.plugin.compose`、compileSdk 36（health-connect 當前版要求）。
- 待裝置/手機驗證（device-side follow-up，未阻擋本 producer）：Health Connect / SMB / WorkManager 的 instrumented 與端到端 e2e。consumer 端 `health-bodycomp-ingest`（home-server）為獨立 change。
- M2 設計 spec：`docs/superpowers/specs/2026-06-14-m2-training-core-design.md`（MOHOT 重訓核心：free-exercise-db 離線動作庫 + session 組數記錄 + 休息計時 + 訓練量趨勢 + kg↔lb 換算；不依賴帳號/權限）。
- M2 OpenSpec change `2026-06-14-add-training-core`：`training-core` capability proposal / tasks / spec delta（`openspec validate --strict` 通過）。
- M2 實作計畫：`docs/superpowers/plans/2026-06-14-training-core.md`（16 tasks；純核心 TDD：單位換算/tonnage/Epley 1RM/PR/休息倒數/JSON 解析，Room 持久化 + 模擬器 instrumented，Compose UI）。
- M2 實作（Task 0–15）：free-exercise-db 離線動作庫（873，首啟 seed Room）、訓練 session 組數記錄、kg↔lb 換算、tonnage / Epley est-1RM（reps==1 特例回該重量）/ PR、休息（手動輸入 + 自動倒數選項預設關）、Compose UI（動作庫/session/趨勢 + 體脂/重訓 section nav）。驗證：`assembleDebug` + 全 app suite **26 JVM unit**（M1 17 + M2 9，含核心 TDD）+ **5 模擬器 instrumented**（M2 Room 2：seed 873 / DAO round-trip；M1 WorkManager 3）全綠。
- OpenSpec archive（M1+M2 merge 後）：`add-bodycomp-sync-app`、`add-training-core` 封存至 `openspec/changes/archive/`，spec delta 併入 `openspec/specs/{bodycomp-sync,training-core}/` baseline。
- M3 設計 spec：`docs/superpowers/specs/2026-06-15-m3-garmin-correction-design.md`（推送校正 Garmin：重訓 set 修正既有 activity + HC 體脂推 Garmin 體組成；伺服器端 NAS 複用 M1 傳輸與憑證，feasibility spike 先行）。
- M3 OpenSpec change `2026-06-15-add-garmin-strength-export`：health-integrator producer（workout 結束自動匯出 `garmin-strength/v1` → SMB drop）proposal / tasks / spec delta（`openspec validate --strict` 通過）；garmin-corrector 與實際 Garmin 推送為 home-server 另案（需 Garmin 憑證 + spike）。
- M3 實作計畫：`docs/superpowers/plans/2026-06-15-garmin-strength-export.md`（producer：`garmin-strength/v1` payload + workout→payload 映射 + 抽出通用 `SmbFileDropper` + workout 結束自動匯出）。
- M3 producer 實作（health-integrator）：workout 結束自動匯出 `garmin-strength/v1` → SMB drop（`drop/inbox/garmin-strength`，複用抽出的 `SmbFileDropper`，bodycomp 委派同一元件、Samba 整合回歸綠）；純 payload/映射 TDD。`assembleDebug` + **28 JVM unit** 全綠。下游 `garmin-corrector` 與 Garmin spike 為 home-server 另案（需 Garmin 憑證）。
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

### Changed
- docs：`CLAUDE.md` Project Tracker 同步——training-core v3 P4 標記 ✅ merged + archived（PR #13）、active openspec change 清空、記錄實機回饋 issues #14–#17 與 #8（CI gate）為當前待辦；`.gitignore` 新增 `.superpowers/`（agent SDD 工作筆記不入 repo）。
- 重訓 training-core v3 P4.1 原子 index 指派 + @Relation 查詢重構（hardening）：`WorkoutDao.insertActionNext` 與 `insertSetNext` 改以 `@Transaction` + `SELECT MAX(...)+1` 原子指派 actionIndex / setIndex，消除多執行緒 race；`actionsForWorkout` N+1 查詢改以 `@Relation` 單次載入（`ActionWithSets` data class + `actionsWithSets` DAO 方法）。無 DB schema 或版本變更。

### Removed
- 重訓 training-core v3 P4.2 死碼清理：`Calories`（class + unit tests）、`RestCountdown`（class + tests）、`SessionNaming`（class + tests）、`TrainingRepository.startWorkout`、auto-countdown 設定端到端（`TrainingPrefs.autoRestCountdownEnabled`/`defaultRestSeconds` 存取器、`SettingsScreen` 倒數切換開關、`TrainingRoot` 相關狀態）全部移除；程式碼不再保留任何 calories 估算或 auto-countdown 基建。

### Fixed
- [Issue #27](https://github.com/hamanpaul/health-integrator/issues/27)：`EditValue` 的 reps、weight、rest 改為可直接輸入的數值欄位並保留 `+/-`；以字串草稿安全處理空白、無效值與溢位，修正前禁止確認。清空 rest 明確儲存 `null`、輸入 `0` 儲存零，lb 僅在確認邊界換算 kg 一次；編輯器支援 IME-aware scrolling，單位變更不會清掉 reps/rest 草稿。
- 動作庫 nameZh 補翻完成（issue #16）：`tools/build_exercise_library.py` 的 translate() 重寫為 token/片語級組合翻譯（器材字吞掉避免與前綴重複、修飾詞集中 `(…)` 後綴、片語→單字 glossary 由長到短貪婪比對、填充字丟棄、未命中 token 不再整串照抄英文），glossary 自 42 條擴充至約 400 條、OVERRIDE 精修 25→97 筆；重生 `app/src/main/assets/exercises.json`，873 筆 nameZh 全中文化（僅允許 EZ/TRX/BOSU/RDL/JM 白名單縮寫殘留，共 14 筆），修復原先 130 筆全英照抄 + 319 筆半翻中英混雜。工具加 fail-on-untranslated 硬閘（殘留非白名單英文 token 即 exit 1 並列出清單）；新增 JVM `ExerciseNameZhTest` 直接驗 assets 產物防回歸。已安裝裝置更新：新增動作庫版本機制（`ExerciseLibrary.VERSION = 2` + `TrainingPrefs.exerciseLibraryVersion`，`shouldReseed` 純邏輯可單測），版本落後時 `ExerciseSeeder.upsertAll()`（Room `INSERT OR REPLACE`）全量刷新 873 筆並升版 prefs；`workout_sets` 以 exerciseId 字串參照、`exercises` 表無被 FK 參照，既有訓練記錄不受影響（`ExerciseReseedTest` instrumented 驗證）。無 DB schema/版本變更。merge 前追加全量品質複審：768 筆變更譯名逐筆審校，修正 104 筆語序錯亂/意義錯誤/資訊丟失（如 `3/4 Sit-Up`→`3/4仰臥起坐`、`Figure 8`→`8字繞環`、`Mixed Grip Chin`→`引體向上(正反握)`、`IT Band`→`髂脛束`、`Trap Bar`→`六角槓`），OVERRIDE 97→199 筆，並以 `quality_regrade_spot_checks` JVM 測試 pin 住 10 筆代表案例。
- 重訓「＋ 加組」空動作卡首組 carry fallback（issue 14，root cause 非 regression）：carry 範圍原限定單一動作卡（`SessionDetail` 只餵 `action.sets` 給 `NewSetDefaults.forNextSet`），picker「+N」產生的同動作第二張空卡首組永遠拿固定預設 10/0/30/Warm-Up。新增 `NewSetDefaults.forNextSet(existing, fallback)` overload（本卡非空維持現行 carry；空卡 → carry fallback 中 `completedAt` 最大者、tie-break `setIndex`；皆空 → 固定預設）與 `TrainingRepository.draftForNextSet(actionId, workoutId, exerciseId)`（suspend/Dispatchers.IO；fallback 依序＝同 workout 其他同 exerciseId 卡全部 sets → 跨 workout `exerciseHistory` → 空），`SessionDetail`「＋ 加組」改走該 API。無 DB schema 變更、無新 DAO 查詢。驗證：NewSetDefaultsTest 6 JVM（+4）、DraftForNextSetTest 3 instrumented（`assembleDebugAndroidTest` 編譯綠，執行由 review 跑）、`testDebugUnitTest`/`assembleDebug` 全綠。OpenSpec change `2026-07-07-set-carry-fallback`（validate --strict 通過，已同 PR archive 併入 training-core baseline）。
- 重訓 UI P4.3 UX 小修（P4 polish）：(1) 卡片展開狀態跨導覽持久化（`expandedAction` hoisted 至 `TrainingRoot`，返回 EditValue/Picker 時展開卡維持）；(2) `EditValue` null-rest 修正（`initialRest == null` 且未觸碰步進器時 `onConfirm` 傳回 `null` 而非 `0`）；(3) EditValue 重量顯示去除 trailing `.0`（`fmt` 函式，傳給 `onConfirm` 的 kg 值精度不變）；(4) `TrainingRoot Create` 雙重 `System.currentTimeMillis()` 改為計算一次；(5) 頂 bar 標題 Day/Create 畫面改顯示日期字串（`s.date.toString()`），取代舊 sessionName。


- 重訓 UX 重做最終 review 修正：加組防雙擊 race 並由新鮮 DB count 算 `setIndex`（避免撞號）；LB 模式 set 表頭/輸入標籤改用 `unit.label`（不再固定顯示 kg）；Settings 返回時若有進行中 session 導回 session 明細（非首頁）；動作 picker 切系前先清空，避免閃到上一系清單。
- code review 修正：(C1) 每日 sync worker 失敗時不再以 `finally` + `REPLACE` 取消自己的 retry，改為僅成功時排下一個 21:30，讓 CONNECTED + backoff 達成「連不上當天補送」；(C2) 缺 SMB 設定不再 `failure()` 中斷每日鏈，改 no-op success 並續排；(I1) SMB 改純 `rename(replaceIfExists)` 原子替換、移除前置 `rm` 的無檔空窗；(I5) 狀態頁顯示上次成功同步日期。
- SMB e2e（對本地 Samba 實跑）抓到並修正：rename 開檔原用 `GENERIC_ALL` 被 Samba 回 `STATUS_ACCESS_DENIED`，改用 `DELETE` + `FILE_READ_ATTRIBUTES`（rename 真正需要的最小權限）。新增 `SmbDropWriterIntegrationTest`（連不上 Samba 自動 skip），實證原子 `tmp→rename` 落檔正確、無 `.tmp` 殘留、resend 不重複。
- 測試基建：加速模擬器（WSL + KVM，API 34）上的 WorkManager instrumented 測試 `SyncWorkerInstrumentedTest`（scheduler plumbing + C2 修正，3 綠）。總驗證涵蓋 **16 JVM 單元 + 1 SMB 整合（真實 Samba）+ 3 模擬器 instrumented**，全綠。Health Connect 讀取的真實授權/裝置資料 e2e 仍留手機 manual。
- code review（M2）修正：把已測的計算/prefs 接進 UI — Trends 顯示各次 session tonnage 趨勢、開啟自動倒數時記完一組起前景倒數、加 kg↔lb 單位切換鈕（原本僅後端就緒、UI 未接線）。
- code review（M3 producer）修正：開始 workout 時重置匯出狀態（避免殘留到下一 session）、新增「重新匯出待校正」鈕（實現 spec 的「SMB 不可達可重試」）、匯出失敗加 `Log.w`、結束 workout 不再等 SMB 即回首頁。
- OpenSpec archive（M3 producer merge 後）：`add-garmin-strength-export` 封存至 `openspec/changes/archive/`，spec delta 併入 `openspec/specs/garmin-strength-export/` baseline。
- OpenSpec archive（重訓 UX 重做 PR #7 merge 後）：`2026-06-16-redesign-training-ux` 封存至 `openspec/changes/archive/`，spec delta（MODIFIED 動作庫繁中化+7 系、session 名稱+每組疲勞度；ADDED 疲勞度↔RIR、選擇式命名、可增改刪地點、體重/MET 估 KCAL、單一動作參數回顧）併入 `openspec/specs/training-core/` baseline；`openspec validate --specs` 3 specs 全綠。
