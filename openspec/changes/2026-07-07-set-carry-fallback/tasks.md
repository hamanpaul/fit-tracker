## 1. 純邏輯 fallback carry

- [ ] 1.1 `NewSetDefaultsTest` 擴充紅燈：空卡+fallback carry、空卡+空 fallback 預設、非空卡忽略 fallback、completedAt 同值 tie-break setIndex
- [ ] 1.2 `NewSetDefaults.forNextSet(existing, fallback)` overload 實作，單參數簽名委派保留

## 2. Repository 組裝層

- [ ] 2.1 instrumented 紅燈 `DraftForNextSetTest`：同 workout 第二張空卡 carry 前卡末組、跨 workout 歷史 fallback、全新動作預設
- [ ] 2.2 `TrainingRepository.draftForNextSet(actionId, workoutId, exerciseId)`（suspend、Dispatchers.IO）實作

## 3. UI 接線

- [ ] 3.1 `SessionDetailScreen` onAddSet 改呼叫 `repo.draftForNextSet`，移除 `NewSetDefaults` 直呼

## 4. 驗證

- [ ] 4.1 `./gradlew :app:testDebugUnitTest` 全綠
- [ ] 4.2 `./gradlew :app:assembleDebug` 與 `:app:assembleDebugAndroidTest` 綠
- [ ] 4.3 `openspec validate 2026-07-07-set-carry-fallback --strict` 通過
- [ ] 4.4 `CHANGELOG.md [Unreleased]` entry + `python3 -m policy_check --repo .` fail: 0
