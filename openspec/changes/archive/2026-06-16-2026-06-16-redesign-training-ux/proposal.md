## Why

真機試用 M2 重訓後的回饋：動作庫初始空白、動作全英文、整體介面與 MOHOT 差異大。本案重做 `training-core` 的 UX 與動作庫（v2），忠實復刻 MOHOT 重訓核心，並把動作庫全面繁中化。

完整設計見 `docs/superpowers/specs/2026-06-16-training-ux-mohot-redesign-design.md`。

> Health Connect 授權無反應（#4）為 M1 體脂路徑的獨立 bug，**不在本案範圍**（另開 debugging，需裝置資訊）。

## What Changes

- **動作庫保留 free-exercise-db 全部動作**，全部翻成 zh-tw（`nameZh`），並依 `primaryMuscles` 歸入 7 大系（腿/胸/背/肩/臂/核心/其他）。動作 `id`（slug）維持不變（= `garmin-strength/v1` 的 `exercise_id`）。
- **每組記疲勞度**（MOHOT 五級：暖身/普通/保留次數/疲累/嫑嫑，對應 RIR 4→0），可不填，**只存本地**（不進 `garmin-strength/v1`）。
- **session 命名** `{地點}-{部位}-{日期}`，全用選的、組後可改；**地點清單可增改刪**（預設：稻妻/新竹家/基隆家/基隆公設/健身房）。
- **總消耗量 KCAL**：由手填體重 + MET 估算（`KCAL = MET × 體重kg × 時長小時`）；體重日後可由 HC 撈。
- **UI 以 MOHOT session 明細為核心重做**：首頁 session 列表 → 明細（統計列：總動作數/總訓練量KG/總消耗量KCAL；動作卡 + 可展開 set 表 `reps|kg|休息|疲勞度`；加組帶上組值）→ 動作 picker（按 7 系分組 + 搜尋）→ 參數回顧（單一動作歷史）。
- 資料模型：`WorkoutSet.fatigue`、`Exercise.nameZh/family`、`Workout.name`；Room 版本 bump（pre-release，destructive）。

## Out of Scope

- Health Connect 授權 bug（#4，另案）。
- MOHOT 平台功能（教練/學員、行事曆、課程範本、留言板、相片、評估）。
- 動作示範圖（沿用 deferred）、雲端同步。
- Garmin 推送與下游 garmin-corrector（homeclaw-builder 另案，契約不變）。

## Capabilities

### Modified Capabilities
- `training-core`：動作庫全繁中化 + 7 系分組（保留全部動作、id 不變）；session 加名稱、每組加疲勞度（對應 RIR、只存本地）；選擇式命名 + 可增改刪地點；手填體重/MET 估 KCAL；單一動作參數回顧。

### New Capabilities
（無；皆為 `training-core` 既有能力之擴充/重做。）
