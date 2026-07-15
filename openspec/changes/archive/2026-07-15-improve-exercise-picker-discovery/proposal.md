## Why

實機回饋 issue #28 與 #29 指出新增動作 picker 的探索成本過高：空白狀態沒有依系別整理的可掃描清單，且文字搜尋被藏在互斥的「搜尋」mode 內。現有資料已具備 family、equipment、已完課 history 與中英文名稱，本 change 將它們組成可預期且可測的探索順序。

## What Changes

- 搜尋框固定顯示在 picker 頂部；任何 browse mode 中只要 query 非空，立即顯示全動作庫的中英文搜尋結果，清空後恢復原 mode 與展開狀態。
- 空 query 預設顯示 7 個 family；每系展開後依「最近 5 個 distinct → 建議動作 → barbell → dumbbell → cable → machine → body only → 其他」分段。
- 分段採 first-match 去重；未列入主要器材類的動作仍落入「其他」，確保 bundled 873 動作全部可達。
- 建議動作以 M3 設計 §6 的常用動作為來源，固化成 stable exercise ID，並以 asset-backed unit test 驗證 ID 存在且 family 正確。
- 保留 movement-pattern/history、縮圖、`+N` seed/local merge、同動作重複加入與「完成」才返回等既有行為。
- 不變更 DB schema、bundled dataset、Workout/Action/Set model、ViewModel 架構或 VERSION。

## Capabilities

### New Capabilities

<!-- 無。 -->

### Modified Capabilities

- `training-core`：修改離線動作庫與 multi-add exercise picker 的搜尋可見性、family 分段排序及完整可達性要求。

## Impact

- 主要程式：`ExercisePicker.kt`，另新增 pure-JVM catalog section builder 與 curated ID map。
- 測試：catalog 排序/去重/完整性 unit tests、Room 中英文搜尋 instrumented test、Compose 文字輸入與 mode restore test。
- 無 Room migration、無 asset 重生、無匯出契約變更。
