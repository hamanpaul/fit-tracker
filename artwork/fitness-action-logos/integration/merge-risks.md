# Fitness logo merge risks

| Risk | Classification | Guard | Rollback |
| --- | --- | --- | --- |
| Worker writes another batch or root-owned file | textual / scope | Reject paths outside the declared prefix and directories | Drop that worker delta and re-dispatch the bounded item |
| Raw exercise ID bypasses the original gate | interface | Deterministic `NN-<slug>` plus exact `source_exercise_id`; package validator must pass | Regenerate only the affected contract paths |
| Prompt and PNG depict different movement or equipment | behavioral | Worker actual-pixel audit plus independent root review and confusion test | Reject PNG/audit and re-render from the accepted spec |
| Stale audit survives an image edit | behavioral | Audit SHA must equal current PNG SHA; gate fails closed | Re-review and re-stamp the exact final bytes |
| Worker PASS is mistaken for root acceptance | behavioral | Asset builder requires final reviewer `Codex root` | Leave item unbuildable until root review |
| Binary volume hides missing/orphan assets | textual | 873-way set equality across metadata, series, PNGs, audits, WebPs, and APK manifest | Rebuild from reviewed PNG sources |
| Asset directory and manifest replacement fails mid-operation | interface | Staging plus same-filesystem rename and exception rollback | Restore the explicit backup paths; rerun `--check` |
| Generated source package makes repository/push too large | delivery | Keep only accepted PNGs; inspect Git object/push size before publication | Losslessly optimize accepted PNGs, then re-audit/re-stamp hashes |
