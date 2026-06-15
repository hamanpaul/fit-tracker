## 1. garmin-strength/v1 匯出 payload（先寫測試）

- [x] 1.1 (test) 為 workout → `garmin-strength/v1` 序列化寫 unit test：含 `schema`、穩定 `record_uid`（`workout-<id>-<startedAt>`）、`started_at`/`finished_at`、`sets[]`（`exercise_id`/`set_index`/`weight_kg`/`reps`）
- [x] 1.2 實作 `GarminStrengthExport`（純 Kotlin：domain workout/sets → JSON）使測試通過

## 2. 匯出觸發 + SMB 寫入

- [x] 2.1 在 `finishWorkout` 流程後自動匯出：讀該 workout 的 sets → 產生 payload → 經既有 SMBJ writer 寫 `clawed/inbox/garmin-strength/<record_uid>.json`（複用 M1 的 `SmbDropWriter` 抽象 / `AtomicDrop` tmp→rename）
- [x] 2.2 失敗（SMB 不可達）標記為待匯出、可重試，不阻塞結束 workout

## 3. UI 狀態

- [x] 3.1 session/趨勢顯示該 workout「已匯出待 Garmin 校正 / 待匯出」狀態

## 4. 測試

- [x] 4.1 純匯出序列化 → JVM 單元（schema、record_uid 穩定、欄位映射）
- [ ] 4.2 （可選，未做）（可選）匯出→SMB 的 instrumented / 對本地 Samba 整合（複用 M1 模式）

## 5. Docs & changelog

- [x] 5.1 README / 文件註明 M3 producer 與下游 garmin-corrector（homeclaw-builder，另案）關係
- [x] 5.2 `CHANGELOG.md [Unreleased]` entry
