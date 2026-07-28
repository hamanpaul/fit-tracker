---
type: fix
scope: policy
---
修正 `changelog.d/48-project-policy-manifest.md` 的非法 `type: chore`（`chore` 不在 fragment 型別白名單內，導致 `collate` 直接以 `FragmentError` 擋下 release）為 `type: change`，內容不變。此缺陷早於本次 policy 1.0.15 升級即已存在（隨 #48 PR 併入 main），本次升級順手修正以讓 `collate` 乾跑通過。
