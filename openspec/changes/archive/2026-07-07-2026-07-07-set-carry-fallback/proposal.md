## Why

GitHub issue 14：「新組數不會帶上一組的數值」。root cause 非 regression：carry-previous 的範圍自 P1 起即限定在單一動作卡（`SessionDetailScreen` 只餵 `action.sets` 給 `NewSetDefaults.forNextSet`）。picker「+N」語意是每按一下 addAction 一次＝一張獨立空卡，因此對同動作多按幾下產生的第二張（含以後）空卡，其首組永遠拿固定預設 10 reps / 0 kg / 30 sec / Warm-Up——即使上方同名卡已有 8/3/35 的組數就在旁邊。模擬器以實機同一顆 APK 重現確認。

## What Changes

- `NewSetDefaults.forNextSet` 新增 `(existing, fallback)` overload：本卡（existing）非空維持現行 carry（`maxByOrNull { setIndex }`）；本卡空且 fallback 非空 → carry fallback 中 `completedAt` 最大的一組（tie-break：`setIndex` 較大者）；兩者皆空 → 現行固定預設。既有單參數簽名保留並委派。
- `TrainingRepository.draftForNextSet(actionId, workoutId, exerciseId)`（suspend，Dispatchers.IO）：讀 `actionsForWorkout(workoutId)` 取本卡 sets 為 existing；fallback 依序＝同 workout 其他同 exerciseId 卡的全部 sets → 既有 `exerciseHistory(exerciseId)` 跨 workout 歷史 → 空；委派 `forNextSet(existing, fallback)`。
- `SessionDetailScreen` 的「＋ 加組」改呼叫 `repo.draftForNextSet(...)`（原 `NewSetDefaults.forNextSet(action.sets)` 呼叫移除）。
- 無 DB schema 變更、無 migration、無新 DAO 查詢。

## Out of Scope

- picker「+N＝多張獨立空卡」語意的重新設計（issue 15 picker 歷史記錄另案）。
- MoHot「Apply historical actions」套用式預填（redesign 設計文件明確列 OUT）。
- Garmin 契約（`garmin-strength/v1`）與 consumer 端。

## Capabilities

### Modified Capabilities
- `training-core`：「新動作卡第一組預設」擴充為三層 fallback（同 workout 同動作前卡 → 跨 workout 歷史 → 固定預設）；同卡 carry-previous 行為不變。
