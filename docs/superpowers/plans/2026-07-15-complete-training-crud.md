# Issues 26/30：完成重訓 CRUD 與 reset Implementation Plan

**Goal:** 以使用者可驗證的生命週期完成 Workout / Action / Set CRUD 缺口、地點改名、training prefs / SMB reset，並讓成功 mutation 立即 refresh；finished workout child 寫入由 UI 與 DAO 雙層阻擋。

**Issues:** [#26 不能刪除動作](https://github.com/hamanpaul/health-integrator/issues/26)、[#30 整個 APK CRUD 盤點](https://github.com/hamanpaul/health-integrator/issues/30)

**Base / branch:** `03c32ce` on `feature/issues-26-30-training-crud`；implementation 前先確認 issues 27/28/29 已落到預期 base，再只做 ff-only sync/rebase 決策，不覆寫其 direct input / picker 行為。

**Architecture:** 保留 `TrainingRoot -> TrainingRepository -> WorkoutDao` 與既有 Compose screen navigation。Room DAO transaction 擁有 finished lifecycle + ownership + delete/compaction，repository 對外只回單一 generic result；`TrainingRoot` 用 monotonic `refreshRevision` 作成功 mutation 的明確 invalidation。Reset 路徑留在既有 DataStore / EncryptedSharedPreferences / WorkManager surfaces，不引入新 framework。

**Hard constraints:** 不改 Room entity/schema/version 3；不改 exercise picker、Health Connect reading、Garmin/SMB remote payload/recall protocol；不加 export ledger；不導入 Flow/ViewModel/navigation rewrite；不改 `VERSION`。任何 whole-workout delete confirmation 都固定警告外部 export 不會被召回。

## Read-only audit anchors

以下是 `03c32ce` 的 implementation anchors；若 base 漂移，worker 先重新定位符號，不以舊 line number 盲改：

- `WorkoutDao.kt:9-64` 只有 insert/read/update-set；無 workout/action/set delete，`insertActionNext` / `insertSetNext` transaction 只算 index，沒有 parent lifecycle guard。
- `TrainingRepository.kt:41-129` 的 `addAction`、`addSetToAction`、`updateSet` 直通 unguarded DAO；沒有 metadata/delete API。
- `WorkoutExerciseEntity.kt:8-24`、`WorkoutSetEntity.kt:8-26` 已宣告 `ON DELETE CASCADE`；`AppDatabase.kt:7-10` 固定 version 3，因此 whole-workout / Action delete 可沿用 FK，不需要 migration。
- `SessionDetailScreen.kt:145-160` 在 `editable=false` 時仍對 Set row 套用 clickable，是 finished child edit leak；同檔的 add/finish controls 才有 `editable` guard。
- `CalendarHome.kt:46-51` 與 `DayView.kt:44-49` 只以 month/date 觸發 load，mutation 後沒有 explicit refresh key。
- `Locations.kt:11-14` 已有 trim/dedupe rename pure function與 JVM test，但 `ui/training/SettingsScreen.kt:95-109` 只接 add/delete。
- `TrainingPrefs.kt:21-65` 將 user prefs 與 `exercise_library_version` 放在同一 DataStore，沒有 preserve-sentinel reset。
- `SettingsStore.kt:30-50` 的有效設定依賴 metadata + encrypted password，沒有 clear；`BodyCompSyncWorker.kt:21-37` 在 settings null 仍會 re-arm daily work。
- `Export.kt:9-24` 只負責外送且沒有 recall/export-history API，故 warning 必須 unconditional，不得推測成功與否。

## Locked public contract

Data worker先建立下列 exact types；後續 worker 不得另造 boolean/row-count variant：

```kotlin
sealed interface TrainingMutationResult<out T> {
    data class Applied<T>(val value: T) : TrainingMutationResult<T>
    data object NotFound : TrainingMutationResult<Nothing>
    data object FinishedWorkout : TrainingMutationResult<Nothing>
    data class Failed(val cause: Throwable) : TrainingMutationResult<Nothing>
}

data class WorkoutMetadataUpdate(
    val subject: String,
    val colorLabel: String,
    val scheduledDate: String,
)
```

Repository exact signatures：

```kotlin
fun updateWorkoutMetadata(workoutId: Long, update: WorkoutMetadataUpdate): TrainingMutationResult<Unit>
fun deleteWorkout(workoutId: Long): TrainingMutationResult<Unit>
fun addAction(workoutId: Long, exerciseId: String): TrainingMutationResult<Long>
fun addSetToAction(workoutId: Long, actionId: Long, set: WorkoutSet): TrainingMutationResult<Long>
fun updateSet(workoutId: Long, actionId: Long, setId: Long, reps: Int, weightKg: Double,
              restSeconds: Int?, fatigue: Fatigue?): TrainingMutationResult<Unit>
fun deleteAction(workoutId: Long, actionId: Long): TrainingMutationResult<Unit>
fun deleteSet(workoutId: Long, actionId: Long, setId: Long): TrainingMutationResult<Unit>
fun finishWorkout(workoutId: Long, finishedAt: Long, note: String? = null): TrainingMutationResult<Unit>
```

`Applied(Long)` 只用於 create generated ID；其他成功為 `Applied(Unit)`。Missing parent或 child ownership mismatch → `NotFound`；finished 的 Action/Set create/update/delete與重複 finish → `FinishedWorkout`；unexpected DAO exception → `Failed(cause)`。Metadata edit與 whole-workout delete 對 active/finished 都允許。

Metadata update必須用 targeted SQL 同步寫 `name = subject`、`subject = subject`、colorLabel、scheduledDate，並保留 id/startedAt/finishedAt/note/children；不可用整個 entity copy把 stale欄位覆回去，也不可繼續依賴 `name ?: subject` 讓 Calendar/Detail顯示分歧。

Data worker獨立 commit時 existing UI仍須完整編譯。保留以下 `@Deprecated` compatibility adapters，但全部委派 lifecycle-safe DAO；UI worker整合後 production callers一律換 owner-explicit APIs，repo不得留下任何 unguarded legacy path：

```kotlin
fun addSetToAction(actionId: Long, workoutId: Long, exerciseId: String,
                   set: WorkoutSet): TrainingMutationResult<Long>
fun updateSet(setId: Long, reps: Int, weightKg: Double,
              restSeconds: Int?, fatigue: Fatigue?): TrainingMutationResult<Unit>
fun finishWorkout(workoutId: Long, startedAt: Long, finishedAt: Long,
                  note: String? = null): TrainingMutationResult<Unit>
```

Add-set adapter忽略 caller的 `exerciseId`與 `set.exerciseId`，只從 verified Action derive workoutId/exerciseId；action屬 W1但 supplied workout為 W2時回 `NotFound`。Update-set adapter由 set owner反查 action/workout後走相同 finished guard；finish adapter忽略 legacy startedAt、只更新存在的 row。無 caller的 unguarded `addSet(workoutId,set)` 直接路徑直接移除。

Settings exact signatures：

```kotlin
suspend fun TrainingPrefs.resetUserPreferences()
suspend fun SettingsStore.clear()
suspend fun DailySyncScheduler.cancelAll()
```

`resetUserPreferences` 在單一 DataStore edit 移除 `weight_unit`、`bodyweight_kg`、`met`、`locations`、`online_full_images`，不 clear/rewrite `exercise_library_version`。`SettingsStore.clear()` 先對 encrypted password使用 synchronous `commit()` 並檢查 boolean，false即 failure/throw；成功後再 clear metadata。UI只在兩階段都成功後清空欄位/顯示成功。SMB daily/forced requests共同 tag `SMB_SYNC_TAG`；suspend `cancelAll()` 同時 cancel `DAILY` unique work與該 tag並 await兩個 WorkManager operations。Settings null worker success-return且不 re-arm；non-force worker成功後在 `scheduleNext()` 前 second-load settings，reset後為 null則不 re-arm；save 明確重新排程。

## Worker handoff boundaries

三個 worker 可拆 worktree/branch，但 source/test ownership 不重疊。Worker 不改 OpenSpec、plan或 CHANGELOG；integration owns those artifacts and all merge resolution。

| Order | Worker | Exclusive source ownership | Exclusive test ownership | Handoff gate |
|---|---|---|---|---|
| 1A | Data | `app/src/main/.../data/TrainingMutationResult.kt`、`data/TrainingRepository.kt`、`data/db/WorkoutDao.kt` | `androidTest/.../data/TrainingCrudMutationTest.kt`，以及只為 signature 調整的既有 `data/*Test.kt` | focused data instrumented tests GREEN；回報 API diff與 RED/GREEN evidence |
| 1B | Settings | `settings/TrainingPrefs.kt`、`settings/SettingsStore.kt`、`sync/DailySyncScheduler.kt`、`sync/BodyCompSyncWorker.kt`、`training/session/Locations.kt`、`ui/AppUi.kt` | `androidTest/.../settings/TrainingPrefsTest.kt`、new `SettingsStoreTest.kt`、`androidTest/.../sync/SyncWorkerInstrumentedTest.kt`、`test/.../training/session/LocationsTest.kt` | focused settings/sync tests GREEN；證明 password cleared + no re-arm |
| 2 | UI | 所有需要變更/新增的 `ui/training/**`，包含 `TrainingRoot`、calendar/day/detail、components、training `SettingsScreen` | new `androidTest/.../ui/training/TrainingCrudUiTest.kt` 與既有 `ui/training/*Test.kt` | Data/Settings API 已可用；Compose tests GREEN + manual checklist ready |
| 3 | Integration | `openspec/changes/complete-training-crud/**`、本 plan、`CHANGELOG.md`、合併衝突與 final gates | cross-worker/full suite only，不接管 worker 測試檔 ownership | full matrix、archive、policy/preflight/review |

Data與Settings可並行；UI 必須在兩者 public contract commit 都整合後開始。任何 worker發現需要跨界修改時先停下回報 integration，不直接寫另一列檔案。

## Task 1：Data RED — lifecycle、ownership、cascade、compaction

**Files:**

- Create: `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/TrainingCrudMutationTest.kt`
- Modify only for signature adaptation: existing `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/*Test.kt`
- Create later: `app/src/main/java/com/hamanpaul/healthintegrator/data/TrainingMutationResult.kt`
- Modify later: `app/src/main/java/com/hamanpaul/healthintegrator/data/TrainingRepository.kt`
- Modify later: `app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutDao.kt`

1. 建立兩個 workouts（target + unrelated），target 建三 Actions、每張各三 Sets；exercise IDs刻意重複，避免錯把 exerciseId 當 ownership。
2. RED assertions：
   - metadata update 對 active/finished 都回 `Applied(Unit)`，targeted SQL同步 `name=subject`/`subject=subject`/color/date，preserve id/startedAt/finishedAt/note/children；missing 回 `NotFound`。
   - delete middle Set 後 target Action setIndex 恰為 `[1,2]`，其他 Action/workout rows byte-for-field 不變。
   - delete middle Action 後其 Sets cascade，剩餘 actionIndex `[1,2]`，其他 workout 不變。
   - delete workout後 workout/Actions/Sets全無，unrelated workout完整。
   - wrong workoutId/actionId/setId組合回 `NotFound` 且零 mutation/zero compaction。
   - malformed add-set cross-link：Action屬 W1但 supplied W2回 `NotFound`；owner正確但 caller/set宣稱 other exercise時 stored exerciseId必須 normalize成 Action.exerciseId；unrelated snapshot無損。
   - finish後 add Action、add Set、update Set、delete Action、delete Set均回 `FinishedWorkout` 且 snapshot完全相等。
   - 重複 finish回 `FinishedWorkout`；missing finish回 `NotFound`。
3. 先跑新 test class，production contract不存在，必須保存正確 compile RED：

   ```bash
   source ~/android-dev/env.sh
   ./gradlew :app:connectedDebugAndroidTest \
     -Pandroid.testInstrumentationRunnerArguments.class=com.hamanpaul.healthintegrator.data.TrainingCrudMutationTest
   ```

4. 若 emulator尚未可用，至少先 `:app:assembleDebugAndroidTest` 保存 compile RED；不可把「未執行」寫成 PASS。

## Task 2：Data GREEN — transaction guards與 exact result

1. 新增 locked result/update types；不要把 exception message render進 UI或 logs。
2. DAO新增 owner-constrained lookup/delete/update queries，以及 `@Transaction` wrappers。所有 child wrapper順序固定：workout exists → unfinished → ownership → write → compact → success。Metadata用 targeted update同步 name/subject，保留 startedAt/finishedAt/note/children。
3. `deleteSet` 只 compact supplied Action；`deleteAction` 依既有 cascade刪 Sets再 compact workout Actions；transaction 中任何例外須 rollback。
4. `deleteWorkout` 用 affected row count辨別 `Applied/NotFound`，沿用兩條既有 FK cascade；不加 `@Entity` 欄位或 DB version。
5. `addSetToAction` 不再相信 caller supplied workout/exercise IDs或 `WorkoutSet.exerciseId`；Action必須 owner-match supplied workout，entity的 workoutId/exerciseId只從 verified Action取得。保留 carry/default計算順序。
6. Repository換成 locked signatures，加入上節 lifecycle-safe compatibility adapters讓現有 UI source可完整 compile，移除 unguarded `addSet(workoutId,set)`；`runCatching` 只在 repository boundary把 persistence exception變 `Failed`，並調整既有 data tests caller。
7. 跑 focused data class至 GREEN，再跑全部 data instrumented classes + JVM/build：

   ```bash
   source ~/android-dev/env.sh
   ./gradlew :app:connectedDebugAndroidTest \
     -Pandroid.testInstrumentationRunnerArguments.package=com.hamanpaul.healthintegrator.data
   ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
   ```

## Task 3：Settings RED — preserve reset、credential clear、worker quiescence

**Files:**

- Modify: `app/src/androidTest/java/com/hamanpaul/healthintegrator/settings/TrainingPrefsTest.kt`
- Create: `app/src/androidTest/java/com/hamanpaul/healthintegrator/settings/SettingsStoreTest.kt`
- Modify: `app/src/androidTest/java/com/hamanpaul/healthintegrator/sync/SyncWorkerInstrumentedTest.kt`
- Modify: `app/src/test/java/com/hamanpaul/healthintegrator/training/session/LocationsTest.kt`
- Production files in Settings ownership table, later only.

1. TrainingPrefs RED：先寫非預設 unit/bodyweight/MET/locations/online flag + library version `N`；reset後前五者回 defaults、library version仍 `N`。
2. Location RED/coverage：rename trims並保序；blank、duplicate、missing old都是 no-op。既有 pure function預期大部分已 GREEN，新增 missing-old避免 UI誤報成功。
3. SettingsStore RED：save完整 settings，確認 load；clear後 load null，並以相同 MasterKey/EncryptedSharedPreferences file驗 `contains("password") == false`；由可控 password-editor seam驗 `commit()==false` 時 clear failure且 metadata/UI不宣告成功。不得輸出 password value。
4. Scheduler RED：enqueue daily + forced，reset cancellation後以 WorkManager flow驗 matching works進入 CANCELLED/no ENQUEUED；兩種 requests都有 `SMB_SYNC_TAG`。
5. Worker RED：先 `SettingsStore.clear()` 和清空 WorkManager state，再直接 build non-force worker；結果 success且 `DAILY`查無 ENQUEUED work。再以 controllable re-arm seam/worker race case模擬 initial settings存在、sync完成前 reset，驗 second-load為 null後不 enqueue successor。這會刻意推翻既有 `worker_with_no_settings_succeeds_and_reschedules_C2` 期待，test rename成 no-rearm contract。
6. Run：

   ```bash
   source ~/android-dev/env.sh
   ./gradlew :app:assembleDebugAndroidTest
   ./gradlew :app:connectedDebugAndroidTest \
     -Pandroid.testInstrumentationRunnerArguments.package=com.hamanpaul.healthintegrator.settings
   ./gradlew :app:connectedDebugAndroidTest \
     -Pandroid.testInstrumentationRunnerArguments.package=com.hamanpaul.healthintegrator.sync
   ```

   新 APIs/behavior尚不存在時保存 RED；測試間必須 clear stores/work，不能依執行順序。

## Task 4：Settings GREEN — reset coordination

1. `TrainingPrefs.resetUserPreferences()` 在單一 edit逐 key `remove`；不得使用 `clear()`，不得先讀後重寫 seed version。
2. `SettingsStore.clear()` 先用 `securePrefs.edit().remove("password").commit()` 並 checked true，false則 throw/failure；再以 DataStore edit移除 host/share/dropDir/domain/user。兩 stores無法原子 commit，若 metadata階段失敗則 UI回 failure、可重試且 secret已先安全移除；test確證 success時兩者都空。
3. `DailySyncScheduler` 對 daily/forced requests都 `.addTag(SMB_SYNC_TAG)`；suspend `cancelAll()` cancel unique daily與 tag、await兩個 Operations，保留非 SMB work。
4. `BodyCompSyncWorker` 若 initial settings null直接 `Result.success()`，不初始化 Health Connect、不 sync、不 scheduleNext；settings非 null時 sync成功後、非 force re-arm前再次 `load()`，仍非 null才 scheduleNext；failure維持 retry。
5. `ui/AppUi.kt` 增 confirmed「重設 SMB」：cancel/dismiss零 side effect；confirm依序 `store.clear()`（兩階段成功）→ `scheduler.cancelAll()` → blank local fields → success feedback。任一步 failure保留欄位並顯示 generic failure。Save仍 scheduleNext。
6. Race驗收邊界：reset不承諾召回 already-started remote write；承諾 `clear()` + cancellations settle後本機沒有 ENQUEUED daily/forced work，且 reset途中完成的 worker不會建立 successor。以 test查 WorkManager final states，manual matrix記錄此限制。
7. Run Task 3 focused suites至 GREEN，再跑 JVM/build/AndroidTest assembly。

## Task 5：UI RED — confirmation、finished immutability、refresh

**Files:**

- Create: `app/src/androidTest/java/com/hamanpaul/healthintegrator/ui/training/TrainingCrudUiTest.kt`
- Modify/add later only under: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/**`

1. 優先將 dialog/control抽成可直接 render的 stateless composables，callback帶 locked mutation request；tests不靠 brittle座標。
2. Compose RED cases：
   - workout delete dialog對 active與finished都含 `SMB/Garmin` + `不會被召回`；cancel不觸發 callback，confirm恰一次。
   - Action/Set delete也有 confirm；cancel恰零 calls。
   - `ExerciseCard` / Set row在 `editable=false` 時找不到 enabled add/delete/edit semantics，performClick不觸發 callbacks。
   - `editable=true` 時 edit/delete controls存在；result `Applied`才呼叫 refresh callback，`NotFound/FinishedWorkout/Failed`顯示不同 generic feedback且不 optimistic remove。
   - location rename dialog：trim success、blank/duplicate no write、cancel no write。
   - training prefs reset dialog：cancel no call、confirm one call並 reload defaults。
3. 需要整合 repository的 Compose case可用 in-memory Room；測試結束 close DB。不要為測試把 `TrainingRepository` 改 interface或引入 DI framework。
4. 先跑 `./gradlew :app:assembleDebugAndroidTest`；production semantics未接線時保存 assertion RED。

## Task 6：UI GREEN — metadata/delete與 explicit refresh

1. `TrainingRoot` 新增 `mutableIntStateOf(0)` 的 `refreshRevision` 和單一 result handler；只有 `Applied` 推進 revision。
2. 新增 workout metadata edit screen/dialog，欄位只含 trimmed nonblank subject、既有六色 key、ISO scheduledDate；success以回傳 update同步 root的 sessionName/subject + revision，cancel/no-success不改，重開 Detail與Calendar顯示同一 subject。
3. 接 whole-workout delete。每次 dialog固定顯示：`刪除只影響本機；先前已匯出的 SMB/Garmin 資料不會被召回。` Success清 `workoutId/editingSet/expandedAction`、revision++、回 Day/Calendar；不追蹤 export success。
4. `SessionDetailScreen` / `ExerciseCard` / Set row接 Action/Set confirmed delete；success reload/refresh。Finished時不 render child mutation controls，且 outer clickable設 `enabled = editable`或完全省略。
5. 現有 addAction/addSet/updateSet/finish callers全部改用 owner-explicit locked APIs並處理結果；`FinishedWorkout` stale result顯示訊息並返回 source truth，不做 optimistic write。完成後 rg證明 production UI不呼叫 compatibility adapters。
6. `CalendarHome` 改 `LaunchedEffect(month, refreshRevision)`、`DayView` 改 `LaunchedEffect(date, refreshRevision)`、detail改 `LaunchedEffect(workoutId, refreshRevision)`。Picker/history不改其內容，只確保 reopen會重新 pull current DB。
7. Training `SettingsScreen` 接 location rename與 user-pref reset；reset成功reload unit/bodyweight/MET/locations/online flags並呼叫 root `onUnit(KG)`。
8. Run Compose tests、full JVM/build/assembly至 GREEN。不得修改 picker、Health Connect或 settings-worker-owned `ui/AppUi.kt`。

## Task 7：Manual CRUD acceptance matrix

在 clean emulator安裝 debug APK，使用全新 app data與一份重啟後資料。每格記錄 PASS/FAIL、測試時間、相關自動 test；不可用「看起來有」代替操作證據。

| Resource | Create | Read | Update | Delete / reset | Lifecycle / refresh evidence |
|---|---|---|---|---|---|
| Workout | 指定日期、名稱、六色建立 | Calendar→Day→Detail可讀 | 修改 subject/color/date，同步 name/subject且 preserve note/time/children，calendar/detail同名 | cancel不刪；confirm整筆 cascade；active/finished都固定 export-not-recalled warning | 重啟仍是 update/delete後狀態；無孤兒 Action/Set |
| Action | 同 workout加三卡，含重複 exercise | Detail依 actionIndex顯示 | N/A（reorder/replace out of scope） | 刪中間卡，Sets cascade，index `1..N` | finished card無 add/delete；stale DAO call回 FinishedWorkout；picker `+N` reopen正確 |
| Set | 每 Action加三組 | rows/stat/history可讀 | issue #27 direct input持續可用 | 刪中間組，index `1..N`，其他卡不變 | finished row不可 click/edit/delete；tonnage與歷史立即更新且重啟一致 |
| Locations | add trimmed unique | settings reload可讀 | rename trimmed unique | delete existing；invalid/cancel no write | create/edit workout naming surface重新進入後讀新清單 |
| Training prefs | 各 scalar/flag/location可設定 | settings reopen可讀 | 改 unit/bodyweight/MET/online | reset回 defaults | `exercise_library_version`不變，重啟不 reseed |
| SMB settings | save完整 host/share/dir/domain/user/password | reopen load metadata/password | save replacement values | checked password commit + metadata clear；failure不清 UI success state | settle後 daily/forced work cancelled；null/finishing worker不 re-arm；already-started remote write不召回；save new settings才重排 |
| Exercise catalog | N/A system-owned bundled reference | picker/search regression read | N/A | N/A | 873 library/version sentinel regression only |
| Health Connect readings/sync state | N/A external/system-owned | existing status regression read | N/A | N/A | 不把 reset延伸成 HC data delete |

額外 destructive matrix：每一種 Workout/Action/Set delete都各測 dialog cancel與confirm；wrong/stale IDs以 instrumented test驗 `NotFound`，UI以 generic failure feedback驗不消 row。

### 2026-07-15 integration evidence

- 自動驗證：JVM `96/96`、clean emulator `test34` / `emulator-5554` instrumented `75/75`，`assembleDebug` 與 `assembleDebugAndroidTest` 全綠；Data focused CRUD `11/11`、UI focused Compose `19/19`。
- 使用者 smoke：clean app data 建立 `2026-07-15` workout，metadata subject/color更新後 Calendar/Day/Detail 同步；Action 與 Set create/read/update/delete皆在畫面立即反映，三種刪除 cancel均保留、confirm均移除。force-stop/relaunch後 subject、Set `12 reps / 1 kg / 30 sec / 7–8 Hard` 仍存在。
- lifecycle：workout結束後 child add/edit/delete controls消失並顯示「訓練已結束」；finished workout整筆刪除仍可用，且 dialog固定顯示本機限定與既有 SMB/Garmin export不召回警告。
- settings：Location add/read/rename/delete、training prefs LB/online flag → confirmed reset → KG/defaults/custom location cleared，及 SMB完整 save/reopen read、reset cancel保留、confirm後五欄清空與 success feedback皆通過。
- scope：`AppDatabase`、Room entities、`VERSION`、`ExercisePicker`、Health Connect與 export payload diff皆為空；exercise catalog與Health Connect data lifecycle維持 intentionally N/A。
- migration limitation：升級前已建立且沒有 unique name/tag的 forced SMB work無法在不誤取消無關工作的前提下精準定位；本版本建立的 daily/forced requests皆帶 `SMB_SYNC_TAG` 並受 awaited reset cancellation保護。

## Task 8：Integration、scope diff、full gates

1. 依 Data → Settings → UI cherry-pick/merge；每個 worker commit先看 `git show --stat` 與 ownership表，跨界檔案退回 worker重新切分，不在 integration偷偷擴 scope。
2. 合併後先跑：

   ```bash
   source ~/android-dev/env.sh
   ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
   ./gradlew :app:connectedDebugAndroidTest --stacktrace
   ```

3. 執行 Task 7 manual matrix；保存 failed test/steps，修完後重跑 focused + full suite。
4. Scope audit：

   ```bash
   git diff --name-status 03c32ce...HEAD
   git diff 03c32ce...HEAD -- app/src/main/java/com/hamanpaul/healthintegrator/data/db/AppDatabase.kt \
     app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutEntity.kt \
     app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutExerciseEntity.kt \
     app/src/main/java/com/hamanpaul/healthintegrator/data/db/WorkoutSetEntity.kt \
     app/src/main/java/com/hamanpaul/healthintegrator/ui/training/ExercisePicker.kt
   ```

   預期第二段空 diff；另以 name/status確認無 Health Connect、export payload、`VERSION`、Flow/ViewModel/nav framework新增。
5. 更新 `CHANGELOG.md [Unreleased]`，列 CRUD/lifecycle/refresh/reset與 issues #26/#30；OpenSpec與 CHANGELOG只有 integration修改。
6. 勾完 active tasks後依序：

   ```bash
   openspec validate complete-training-crud --strict
   openspec status --change complete-training-crud --json
   openspec archive complete-training-crud -y
   openspec validate --specs --strict
   git diff --check
   python3 -m policy_check --repo .
   ```

7. Self-review `git diff 03c32ce...HEAD`，再 adversarial review至少攻擊：ownership bypass、finished race、transaction partial compaction、unrelated-row damage、reset password residue、cancel race/null re-arm、false refresh、export warning conditionality。Critical/Important finding必須 fix + focused tests + full re-review。
8. 確認 PR template checklist可實證全勾；本 repo的 shared `preflight-ci` 不適用時，以上 Android-aware local gates + pinned PR-context policy由 integration/master記錄。
9. 實作完成建議 commit：`fix(training): 完成重訓 CRUD 與設定重置`，body以 zh-TW說明 lifecycle/refresh/reset與驗證，footer用兩條完整 issue URL。是否 push/PR依使用者後續指示；本 planning commit本身不 push/PR。

## Planning-only handoff criteria

本文件與 active OpenSpec change提交前只跑 docs/spec gates，不跑 implementation tests，也不修改 CHANGELOG：

```bash
openspec validate complete-training-crud --strict
openspec status --change complete-training-crud --json
openspec diff complete-training-crud  # 若目前 CLI 無 diff command，改用 openspec show --json + git diff
openspec validate --specs --strict
git diff --check
python3 -m policy_check --repo .
```

Planning commit只含：

- `openspec/changes/complete-training-crud/**`
- `docs/superpowers/plans/2026-07-15-complete-training-crud.md`

不含 production/test/CHANGELOG；commit message：`docs(training): 規劃重訓 CRUD 完整化`。完成後回報 commit SHA、OpenSpec apply-ready status、gate結果與三 worker handoff table，不 push、不開 PR。
