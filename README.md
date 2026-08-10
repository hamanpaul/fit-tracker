# health-integrator

Android-first 健康整合 App，`health-tracker` 生態的延伸。

## 目標

1. Google Health Connect 體重/體脂 → openclaw `health-tracker`（canonical Obsidian notes）。
2. 復刻 MOHOT 重訓記錄核心（動作記錄、組數、休息計時、訓練量趨勢），加入體脂自動校正（from Health Connect）、把重訓重量/組數對齊寫回 Garmin Connect。

## 里程碑

- **M1** ✅ — 體重體脂 sync（Health Connect → SMB → notes）：見 [`docs/superpowers/specs/2026-06-14-m1-bodycomp-sync-design.md`](docs/superpowers/specs/2026-06-14-m1-bodycomp-sync-design.md)
- **M2** ✅ — MOHOT 重訓核心（動作庫 / session 記錄 / 趨勢）：見 [`docs/superpowers/specs/2026-06-14-m2-training-core-design.md`](docs/superpowers/specs/2026-06-14-m2-training-core-design.md)
- **M3**（進行中）— Garmin 校正：見 [`docs/superpowers/specs/2026-06-15-m3-garmin-correction-design.md`](docs/superpowers/specs/2026-06-15-m3-garmin-correction-design.md)。app 端為 producer（workout 結束匯出 `garmin-strength` → SMB）；實際 Garmin activity set 校正與體脂推送由 `homeclaw-builder` 的 `garmin-corrector` service（另案，需 Garmin 憑證 + feasibility spike）負責。

## Install

開發前置：Android Studio、JDK 17、Android SDK（`minSdk` 對齊 Health Connect 需求）。

完整 build / 安裝說明於 M1 app scaffold 落地後補。

## Usage

M1 目標行為：App 每日 21:30（連不上 Samba 時當天補送一次）讀 Health Connect 體重/體脂，經 SMB 寫入 NAS `/volume4`，由 `homeclaw-builder` 的 `health-bodycomp-ingest` service 寫進 canonical notes。

實際操作說明待 app 實作後補。

## Version

`VERSION` 為版號 single source of truth；profile：`stage-driven`（policy v1.0.15）。

目前：`0.0.1`（骨架建立中）。

## 相關 repo

- `homeclaw-builder` — NAS OpenClaw 服務建置；M1 的 `health-bodycomp-ingest` ingester service 落點。

## 資料來源

- 動作 metadata：[free-exercise-db](https://github.com/yuhonas/free-exercise-db) revision `b0eed061e1c832b3ed815fbaa4b45b3cdc14df49` 的 [dist/exercises.json](https://github.com/yuhonas/free-exercise-db/blob/b0eed061e1c832b3ed815fbaa4b45b3cdc14df49/dist/exercises.json)（The Unlicense），內建 873 筆於 `app/src/main/assets/exercises.json`。來源 bytes、revision、license 與 checksum 詳見 [`docs/exercise-asset-provenance.md`](docs/exercise-asset-provenance.md)；metadata 的 `images` 欄位不會觸發下載或顯示上游照片。
- 動作圖示：每個動作各一張專案生成的黑白火柴人／pictogram，僅離線打包為 256×256 lossless WebP；不包含或載入 free-exercise-db 照片。movement contracts、英文 prompts、actual-pixel audits、來源 PNG 與 APK assets 由 [`app/src/main/assets/exercise_logo_manifest.json`](app/src/main/assets/exercise_logo_manifest.json) 以 SHA-256 綁定。
