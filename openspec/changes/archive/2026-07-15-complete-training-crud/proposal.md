## Why

目前重訓資料雖可建立與讀取，但 workout 缺 metadata update/delete、Action 與 Set 缺 delete，finished workout 的 child write 又只靠部分 UI 狀態阻擋；設定端也缺少可驗證的 reset。Issues [#26](https://github.com/hamanpaul/health-integrator/issues/26) 與 [#30](https://github.com/hamanpaul/health-integrator/issues/30) 因此需要一個以使用者生命週期為中心、具交易與驗收證據的完整收斂。

## What Changes

- 為 workout metadata update/delete、Action delete、Set delete提供明確結果；child create/update/delete 在同一 Room transaction 內檢查 workout 存在且尚未完成。
- Action/Set 刪除後將同層 `actionIndex`/`setIndex` 壓回連續 1-based；workout delete 沿用既有 FK cascade，且不傷及其他 workout。
- 補齊 workout edit/delete、Action delete、Set delete的確認與失敗回饋；finished workout 的 child UI 不可進入新增、編輯或刪除，DAO 仍作最終守門。
- 任何 workout delete confirmation 都固定警告先前 SMB/Garmin 匯出不會被召回，不推測本機是否曾成功匯出。
- 以明確 refresh revision 讓 calendar/day/detail/history/+N/stat 在成功 mutation 後重載，並以重啟後讀回驗證持久化；不改成 Flow/ViewModel 架構。
- 在既有 `Locations.rename` 純函式上接上地點改名 UI；新增 user preferences reset，清除使用者設定但保留 `exercise_library_version`。
- 新增 SMB reset：清除 DataStore metadata 與 encrypted password、取消相關 WorkManager jobs，並使 worker 在 settings 為 null 時成功結束且不重排。
- 文件化完整 CRUD/N/A matrix 與自動/手動驗收證據。

## Capabilities

### New Capabilities

無。

### Modified Capabilities

- `training-core`: 補齊 workout/Action/Set CRUD 與 lifecycle、明確 refresh、地點改名、使用者偏好與 SMB reset 的可測試行為。

## Impact

- Data：`WorkoutDao`、`TrainingRepository` 與 Room instrumented tests；沿用 DB version 3 與既有 FK，無 migration。
- Training UI：`TrainingRoot`、calendar/day/detail、Action/Set components、training settings 與 Compose tests。
- Settings/sync：`TrainingPrefs`、`SettingsStore`、`DailySyncScheduler`、`BodyCompSyncWorker`、`AppUi` 與相關 tests。
- Release/integration：`CHANGELOG.md [Unreleased]`、OpenSpec archive、policy/preflight 與 emulator CRUD matrix 由整合者收斂。
