## 1. 動作庫繁中化 + 歸系（先寫測試）

- [ ] 1.1 (test) 歸系規則 unit test：muscle → 系（腸→腿/胸/背/肩/臂/核心/其他），含多 primaryMuscles 優先序與 fallback
- [ ] 1.2 實作純函式歸系（`FamilyClassifier`）使測試通過
- [ ] 1.3 產生繁中庫 generated asset：讀既有 free-exercise-db → 加 `nameZh`（常用 §6 ~33 手工精修為 `器材-動作(變體)`，長尾盡力翻）+ `family`（套歸系規則），保留 `id`，寫回 `assets/exercises.json`
- [ ] 1.4 (test) 繁中庫解析 unit test：`nameZh`/`family` 欄位、id 不變、全部動作有歸系

## 2. 疲勞度 ↔ RIR（先寫測試）

- [ ] 2.1 (test) `Fatigue` enum unit test：五級順序 + RIR 對應（暖身4/普通3/保留次數2/疲累1/嫑嫑0）+ 中文標籤
- [ ] 2.2 實作 `Fatigue` 使測試通過

## 3. KCAL 估算（先寫測試）

- [ ] 3.1 (test) KCAL 公式 unit test：`MET×體重×時長小時`，含時長由 started/finished 求得、邊界（0 時長）
- [ ] 3.2 實作純函式使測試通過

## 4. session 命名 + 地點清單（先寫測試）

- [ ] 4.1 (test) `name` 組成 unit test：`{地點}-{部位串接}-{YYYY-MM-DD}`，單/雙/三系、手動覆寫
- [ ] 4.2 (test) 地點清單 CRUD 邏輯 unit test：預設種子、增/改/刪、去重
- [ ] 4.3 實作純函式（命名 + 地點清單模型）使測試通過

## 5. MOHOT 摘要字串 + 參數回顧聚合（先寫測試）

- [ ] 5.1 (test) 動作卡摘要字串 unit test：`N sets/ X~Y kg/ A~B reps/ r W~V sec`（單值不顯示範圍、缺休息容錯）
- [ ] 5.2 (test) 參數回顧聚合 unit test：依日期分組、每日該動作 sets 摘要
- [ ] 5.3 實作純函式使測試通過

## 6. 資料模型 + Room

- [ ] 6.1 `WorkoutSet.fatigue`、`Exercise.nameZh/family`、`Workout.name` domain 欄位
- [ ] 6.2 `ExerciseEntity`/`WorkoutEntity`/`WorkoutSetEntity` + Converters 同步新欄位；Room 版本 bump（`fallbackToDestructiveMigration`，`exportSchema=false`）
- [ ] 6.3 DAO/Repository：動作依 family 分組查詢、參數回顧查詢、session+name 寫讀
- [ ] 6.4 地點清單 + 體重/MET 存 DataStore（`TrainingPrefs` 擴充或新 store）
- [ ] 6.5 `ExerciseSeeder` 改讀新繁中庫（seeded flag/版本控制不重複）

## 7. UI（Compose，取代現有 TrainingUi 結構）

- [ ] 7.1 首頁 session 列表（名稱 + 日期 + 摘要）+ `+` 開新
- [ ] 7.2 開新 session：地點 chip（含「+ 新增地點」）+ 部位多選 chip + 日期 → 自動組 `name`（可改）
- [ ] 7.3 session 明細：標題 name、統計列（總動作數/總訓練量KG/總消耗量KCAL）、動作卡 + 可展開 set 表（reps|kg|休息|疲勞度，加組帶上組值，疲勞度 5 chip）
- [ ] 7.4 動作 picker：按 7 系分組（可展開）+ 搜尋，點選加入 session
- [ ] 7.5 浮動橘 `+` 加動作；每卡「參數回顧」連結 → 單一動作歷史頁
- [ ] 7.6 結束 → 自動匯出 `garmin-strength/v1`（沿用既有，疲勞度不進 payload）
- [ ] 7.7 設定/手填頁：體重、MET、地點 CRUD、kg↔lb、自動倒數（預設關）
- [ ] 7.8 趨勢：tonnage 隨時間（沿用）

## 8. 驗證

- [ ] 8.1 `./gradlew :app:testDebugUnitTest` 全綠（新核心測試 + 既有回歸）
- [ ] 8.2 `./gradlew :app:assembleDebug` 綠
- [ ] 8.3 模擬器 instrumented：Room 新 schema seed（全部動作有 nameZh/family）+ session+name+fatigue round-trip
- [ ] 8.4 `CHANGELOG.md [Unreleased]` 同步、`python3 -m policy_check --repo .` 通過、PR template 全勾
