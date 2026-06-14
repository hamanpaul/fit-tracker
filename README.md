# health-integrator

Android-first 健康整合 App，`health-tracker` 生態的延伸。

## 目標

1. Google Health Connect 體重/體脂 → home-automation `health-tracker`（canonical Obsidian notes）。
2. 復刻 MOHOT 重訓記錄核心（動作記錄、組數、休息計時、訓練量趨勢），加入體脂自動校正（from Health Connect）、把重訓重量/組數對齊寫回 Garmin Connect。

## 里程碑

- **M1**（進行中）— 體重體脂 sync：見 [`docs/superpowers/specs/2026-06-14-m1-bodycomp-sync-design.md`](docs/superpowers/specs/2026-06-14-m1-bodycomp-sync-design.md)
- **M2** — MOHOT 重訓核心
- **M3** — Garmin + 體脂校正

## 相關 repo

- `home-server` — NAS home-automation 服務建置；M1 的 `health-bodycomp-ingest` ingester service 落點。
