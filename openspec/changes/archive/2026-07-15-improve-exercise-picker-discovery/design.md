## Context

`ExercisePicker` 目前直接持有 Compose state 並呼叫 `TrainingRepository`：搜尋是互斥的 `BrowseMode.SEARCH`，空 query 因而顯示空清單；family mode 只依 `nameZh` 排序；history 已由 `ExerciseUsageAgg.recentFirst` 提供已完課動作的最近使用順序。動作 domain 已有 `family` 與 `equipment`，所以本案不需要 schema 或 dataset 變更。

## Goals / Non-Goals

**Goals:**

- 讓搜尋在任何 browse mode 都可直接輸入，且清空後無損恢復原 mode/展開狀態。
- 讓空 query 的 family catalog 按固定 section 順序可掃描，且 873 動作無遺漏、無重複。
- 將 M3 §6 常用動作以 stable ID 固化並由 asset test 防 drift。
- 保留 picker 現有 history/pattern/thumbnail/`+N`/duplicate-add/Done 語意。

**Non-Goals:**

- 不新增 ViewModel 或重構全域 navigation/state architecture。
- 不改 Room schema、asset dataset、Workout/Action/Set model、Garmin export、VERSION。
- 不以本 change 解決 CI emulator job（issue #20）。

## Decisions

### 1. 搜尋是固定的 global override，不再是 browse mode

移除 `BrowseMode.SEARCH`，初始 mode 改為 `FAMILY`。搜尋框永遠顯示；query 非 blank 時，LazyColumn 只顯示 `repo.searchExercises(query.trim())` 的全庫結果，原 browseMode、expandedFamily、selectedPattern 不變。query 清空後自然回到先前 mode。

相較「每個 mode 各自搜尋」，global override 更符合 issue #29 的直接搜尋預期，也能重用既有中英文 Room query並保持最小 diff。DAO 對 query 使用 `TRIM`，讓前後空白不造成假零結果。

### 2. Pure catalog builder 負責 ordered partition

新增 `ExercisePickerCatalog.sectionsForFamily`，輸入 family exercises、全域 recent exercise IDs、該 family suggested IDs，輸出非空 sections。順序固定為：

1. `RECENT`：recent IDs 中屬於該 family 的前 5 個 distinct，保留最近使用順序。
2. `SUGGESTED`：curated IDs 順序，排除已被 recent 消耗者。
3. `BARBELL`、`DUMBBELL`、`CABLE`、`MACHINE`、`BODY_ONLY`：依 `equipment` exact value 分桶。
4. `OTHER`：所有剩餘值，包括 kettlebells、bands、medicine ball、exercise ball、foam roll、e-z curl bar、`other` 與 null。

每個 exercise ID 在第一個命中的 section 被消耗，之後不重複；equipment/other 以 `nameZh` 再 `id` 排序。builder 最後驗證輸出 ID 集合等於輸入 family ID 集合，測試同時 pin 完整可達性。

### 3. Suggested IDs 取自既有 curated source

新增 `SuggestedExercises.BY_FAMILY`。內容只選自 `docs/superpowers/specs/2026-06-15-m3-garmin-correction-design.md` §6 的常用動作概念，並轉成 bundled asset 中的 exact stable IDs。JVM test 直接解析 `assets/exercises.json`，要求所有 ID 存在、無重複、runtime `FamilyClassifier` 結果等於 map key。

M3 §6 未列核心/其他系常用動作，因此這兩系可沒有 suggested section；仍由 recent/equipment/other 完整呈現。

### 4. UI 維持現有 repository container

不引入 ViewModel。`ExercisePicker` 繼續負責 `LaunchedEffect` I/O；family section 是 `remember(familyItems, usedItems, expandedFamily)` 的 derived value，避免 history 較晚回來後不重新排序。Compose instrumented test 以 in-memory Room + 真 Repository 驗證非 SEARCH mode 仍可輸入 global query、清空後恢復原 pattern/family內容。

## Risks / Trade-offs

- [最近 5 個是固定 count，不是日期 window] → 由 spec 與 unit test明確 pin，避免「最近」隨時間產生歧義。
- [curated ID 隨 asset 更新失效] → asset-backed test 在 build 時失敗，不讓 drift 靜默發生。
- [未識別 equipment] → 一律進 OTHER，不隱藏動作。
- [blocking Room search 無 debounce] → `LaunchedEffect(query)` 會取消舊 effect；資料量僅 873 且既有 query limit 200，本案不新增 debounce 複雜度。
- [Compose UI test 增加 test dependencies] → 只新增 BOM 對齊的 `ui-test-junit4` 與 debug `ui-test-manifest`，不進 release APK。

## Migration Plan

無資料 migration。APK rollback 只會恢復舊 picker UI；Room、assets 與既有 workout/history 完全相容。

## Open Questions

無；最近清單固定為每系 5 個 distinct，已作為本 change 的產品契約。
