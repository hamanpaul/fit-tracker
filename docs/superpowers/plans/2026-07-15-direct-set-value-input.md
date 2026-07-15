# Issue 27：組數數值直接輸入 Implementation Plan

**Goal:** 讓 `EditValue` 的 reps、顯示單位 weight、rest 可直接以數字鍵盤輸入，保留 `+/-`，並安全處理輸入中的空白與無效草稿。

**Issue:** https://github.com/hamanpaul/health-integrator/issues/27

**Architecture:** 保留 `TrainingRoot -> EditValue -> TrainingRepository.updateSet -> WorkoutDao.updateSetValues`。新增不依賴 Android 的字串 draft 作 UI single source of truth；只有有效 draft 能在確認邊界轉成 typed value，weight 在該邊界由顯示單位轉 kg 一次。

**Constraints:** 不改 Room schema、navigation/ViewModel、picker、CRUD delete、`VERSION`；只在需要 Compose interaction coverage 時補官方最小測試依賴。

## Task 1：RED 純草稿測試

**Files:**

- Create: `app/src/test/java/com/hamanpaul/healthintegrator/training/input/SetValueDraftTest.kt`
- Create later: `app/src/main/java/com/hamanpaul/healthintegrator/training/input/SetValueDraft.kt`

1. 測試 initial kg/lb display draft、合法 reps/weight/rest。
2. 測試 reps/rest 負數、非整數、overflow；weight 負數、非十進位、非有限值；空白 reps/weight。
3. 測試 rest `"" -> null`、`"0" -> 0`。
4. 測試 `+/-` 從合法、空白與無效 draft 皆不 crash 且 clamp 到非負。
5. 測試 `confirmed(WeightUnit.LB)` 對 100 lb 僅呼叫單一顯示值→kg 邊界，結果約 45.36 kg。
6. Run: `./gradlew :app:testDebugUnitTest --tests '*SetValueDraftTest*'`；production class 尚不存在或行為未實作，必須保存正確 RED 輸出。

## Task 2：最小純實作

**Files:**

- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/input/SetValueDraft.kt`

1. 建立 `SetValueDraft(repsText, weightText, restText)` 與 typed confirmed value。
2. 整數使用 digits-only + `toIntOrNull`；weight 使用明確十進位 grammar + `toDoubleOrNull` + `isFinite`。
3. rest 僅空字串代表 null；字面零保持零。
4. 提供 reps ±1、weight ±1、rest ±5 step functions，以 0 作 invalid fallback 並避免 overflow。
5. Run 同一 focused test，確認 GREEN；再跑完整 JVM suite。

## Task 3：RED Compose interaction tests

**Files:**

- Modify: `gradle/libs.versions.toml`
- Modify: `app/build.gradle.kts`
- Create: `app/src/androidTest/java/com/hamanpaul/healthintegrator/ui/training/EditValueTest.kt`

1. 僅加入 Compose BOM 對應的 `ui-test-junit4` 與 debug `ui-test-manifest`。
2. 直接 render `EditValue`，測試三欄可清除/輸入、confirm callback typed 值、invalid/empty disables confirm、clear rest=null、rest 0=0、lb 100→約 45.36 kg、cancel 不呼叫 confirm。
3. Run: `./gradlew :app:assembleDebugAndroidTest`，在 production UI 尚無 text fields/test tags 時 capture RED。

## Task 4：EditValue wiring

**Files:**

- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/EditValue.kt`

1. 以 `remember(initialReps, initialWeightKg, initialRest, unit)` 建立 `SetValueDraft.fromInitial`。
2. 把三個中央 `Text` 換成單行 `OutlinedTextField`；reps/rest 使用 Number、weight 使用 Decimal keyboard。
3. 欄位顯示具體 validation error；confirm `enabled = draft.isValid`。
4. `+/-` 使用 draft step functions；fatigue state與 cancel callback保持原樣。
5. Confirm 僅取一次 `draft.confirmed(unit)`，回傳既有 callback。
6. 編譯並執行 Compose tests。

## Task 5：Room persistence integration

**Files:**

- Modify: `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/UpdateSetTest.kt`

1. 建立 workout/action/set。
2. 以直接輸入 draft 的 confirmed result 呼叫既有 `repo.updateSet`。
3. 讀回驗證 lb→kg、rest null 與後續明確 zero 均未混淆。
4. 不修改 DAO、entity、database version。

## Task 6：Review、全量驗證與 archive

1. 對 `git diff d40c710...HEAD` 做 self-review；再做 skeptical adversarial review，針對 Critical/Important finding 補測試修復並 re-review。
2. Run:
   - `./gradlew :app:testDebugUnitTest :app:assembleDebug`
   - `./gradlew :app:assembleDebugAndroidTest`
   - `:app:connectedDebugAndroidTest`（實際 AVD）
   - emulator 手動 smoke：有效輸入、invalid、clear、0、lb、+/-、cancel。
3. 更新 `CHANGELOG.md [Unreleased]`。
4. `openspec validate direct-set-value-input --strict`，勾完 tasks 後 `openspec archive direct-set-value-input -y`，再 `openspec validate --specs --strict`。
5. `python3 -m policy_check --repo .`；確認 scope、branch、status。
6. 以 zh-TW `fix(training): 支援組數數值直接輸入` 建立單一 Conventional Commit，不 push/PR。
