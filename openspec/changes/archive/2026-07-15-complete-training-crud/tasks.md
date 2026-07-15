## 1. Data worker：transactional hierarchy CRUD

- [x] 1.1 先新增 `TrainingCrudMutationTest` RED cases：targeted metadata同步 `name/subject`且 preserve既有欄位/children、workout cascade、Action/Set ownership、malformed add-set cross-link、compaction、unrelated-row preservation、finished child rejection與 explicit result mapping，保存 RED 輸出。
- [x] 1.2 新增 `TrainingMutationResult<T>`/`WorkoutMetadataUpdate`，在 `WorkoutDao` 以 `@Transaction` 實作 guarded child create/update/delete、targeted workout metadata/delete與 sibling compaction；add-set只使用 verified Action derive的 workout/exercise IDs。
- [x] 1.3 更新 `TrainingRepository` 至 design 鎖定的 exact API，保留 lifecycle-safe compatibility adapters使 Data commit完整編譯、移除 unguarded legacy add-set path，並將 unexpected DAO exceptions映射為 `Failed`；調整 data tests，不改 entity/schema/version。
- [x] 1.4 跑 focused instrumented data suite，確認 RED→GREEN、cascade/rollback/compaction 與 finished lifecycle 全綠。

## 2. Settings worker：location/preferences/SMB reset

- [x] 2.1 先補 RED tests：`TrainingPrefs.resetUserPreferences` 保留 library version、`SettingsStore.clear` checked password commit + metadata clear、scheduler cancel daily+forced tag、null-settings與 reset-during-worker re-arm race都不建立 successor。
- [x] 2.2 實作 training preference atomic reset 與既有 `Locations.rename` edge-case coverage，不編輯 training UI files。
- [x] 2.3 實作 SMB checked `clear()`、`SMB_SYNC_TAG`、`cancelAll()`、null-settings terminal worker與 scheduleNext前 second settings check；只有 clear兩階段成功才更新 `AppUi` 欄位/feedback，save重新啟用。
- [x] 2.4 跑 focused JVM/instrumented settings+sync suites，確認 RED→GREEN，並驗證 secrets 不出現在 log/test output。

## 3. UI worker：workout/Action/Set UX and refresh

- [x] 3.1 先新增 Compose RED tests：finished Set row 不可 click、三種 delete cancel=no call、unconditional export warning、result-specific failure feedback、success-only refresh、location rename/reset UI。
- [x] 3.2 在 `TrainingRoot` 導入單一 `refreshRevision` 與 mutation result handling，接上 workout metadata form、whole-workout delete、navigation/state cleanup。
- [x] 3.3 在 detail/components 接上 confirmed Action/Set delete，移除 finished child clickable leak；所有成功 mutation advance refresh，所有非成功結果不 optimistic mutate。
- [x] 3.4 讓 `CalendarHome`、`DayView`、`SessionDetailScreen` 明確以 revision reload；確認 history 與 picker `+N` reopen 時重新 pull。
- [x] 3.5 在 training settings 接上 location rename 與 confirmed user-pref reset；跑 Compose tests 與 `assembleDebugAndroidTest` 至 GREEN。

## 4. Integration：merge、matrix and release gates

- [x] 4.1 依 Data、Settings、UI 順序整合 exclusive-owner commits；不得讓 worker 編輯 OpenSpec/plan/CHANGELOG 或另一 worker 的 source/test files。
- [x] 4.2 跑完整 JVM/build/AndroidTest assembly 與 clean emulator connected suite，修正 finding 後重跑。
- [x] 4.3 執行 manual CRUD matrix：Workout C/R/U/D、Action C/R/D、Set C/R/U/D、Locations C/R/U/D、training prefs reset、SMB save/read/reset、finished immutability、restart persistence 與 refresh totals。
- [x] 4.4 文件化 exercise catalog、Health Connect readings/sync state為 intentionally N/A；確認無 schema/version/picker/Health Connect/remote recall/Flow rewrite diff。
- [x] 4.5 更新 `CHANGELOG.md [Unreleased]`，完成 self-review、adversarial review、fix/re-review 與 `git diff --check`。
- [x] 4.6 執行 `openspec validate complete-training-crud --strict`、勾完 tasks 後 official archive、`openspec validate --specs --strict`、`python3 -m policy_check --repo .` 與 repo preflight。
- [x] 4.7 以 zh-TW Conventional Commit 完成實作提交；依使用者指示決定是否 push/PR，issues #26/#30 僅在完整 matrix 有證據時關閉。
