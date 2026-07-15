## 1. Pure catalog TDD

- [x] 1.1 先新增 `ExercisePickerCatalogTest`，以 RED 證明 ordered sections、recent 5 distinct、first-match dedupe、OTHER fallback 與完整可達性尚未實作
- [x] 1.2 先新增 `SuggestedExercisesTest`，以 RED 證明 M3 §6 stable IDs map 尚未實作
- [x] 1.3 實作 `ExercisePickerCatalog` 與 `SuggestedExercises` 使 pure-JVM tests 轉綠

## 2. Search adapter TDD

- [x] 2.1 擴充 `TrainingDaoTest`，以 RED 證明 `searchZh` 尚未容忍 query 前後空白，並覆蓋中英文名稱
- [x] 2.2 最小修改 `ExerciseDao.searchZh` 使用 trimmed query，使 adapter test 轉綠

## 3. Compose picker TDD

- [x] 3.1 加入 Compose UI test dependencies 與 `ExercisePickerSearchTest`，以 RED 證明非 SEARCH mode 看不到搜尋框／不能 global search
- [x] 3.2 最小修改 `ExercisePicker`：搜尋框永遠可見、query global override、空 query 預設 FAMILY、清空恢復 mode
- [x] 3.3 接入 pure family sections，保留 pattern/history/thumbnail/`+N`/duplicate-add/Done 行為

## 4. Review 與驗證

- [x] 4.1 執行 self-review 與 adversarial review，修復 Critical/Important findings 後重跑 review
- [x] 4.2 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:assembleDebugAndroidTest` 全綠
- [x] 4.3 在 emulator 執行 catalog DAO 與 Compose UI targeted tests，確認非 SEARCH mode global query 與 clear restore
- [x] 4.4 `openspec validate --all` 通過並以官方 `openspec archive improve-exercise-picker-discovery --yes` 封存
- [x] 4.5 更新 `CHANGELOG.md [Unreleased]`，確認未變更 DB schema/assets/VERSION，執行 local policy check 後提交 zh-TW conventional commit
