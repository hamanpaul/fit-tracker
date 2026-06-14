# Changelog

本專案版號依 hamanpaul project policy v1.0.0 `stage-driven` profile 管理。
格式採 `Keep a Changelog` 精神，結合本 repo policy。

## [Unreleased]

### Added
- 初始化 `health-integrator` repo：README、Android `.gitignore`、paulsha-conventions policy 檔（`.paul-project.yml`、`VERSION`、4 份 agent convention 檔、`.github/pull_request_template.md`）、OpenSpec scaffold。
- M1 設計 spec：`docs/superpowers/specs/2026-06-14-m1-bodycomp-sync-design.md`（Health Connect 體重體脂 → NAS notes via SMB drop；含 3 里程碑拆解與決策紀錄）。
- OpenSpec change `2026-06-14-add-bodycomp-sync-app`：M1 producer 端（Android App body-comp sync）proposal / tasks / `bodycomp-sync` spec delta（`openspec validate --strict` 通過）。
- M1 實作計畫：`docs/superpowers/plans/2026-06-14-bodycomp-sync-app.md`（13 tasks；Task 1–7 為純 JVM TDD 核心，Task 8–12 為 Health Connect / SMB / WorkManager / Compose 轉接層）。
