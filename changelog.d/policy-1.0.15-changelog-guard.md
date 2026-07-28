---
type: fix
scope: ci
---
`changelog-guard` 改為接受 `changelog.d/*.md` fragment，解除與 fragment 模型的衝突。

該 guard 原本只認 `CHANGELOG.md` 本身有變動，但 policy v1.0.9+ 的 fragment 模型明定
**不再直接編輯 `CHANGELOG.md [Unreleased]`**，改由 release 時
`policy-check-changelog collate` 將 `changelog.d/*.md` 併入。兩者衝突的結果是：任何
遵循現行 fragment 模型的 PR 都會被這個 repo-owned guard 擋下（本次 policy v1.0.15
升級 PR 即命中）。

改為「改了 `CHANGELOG.md` **或** 新增 `changelog.d/*.md` fragment」皆通過。此為既有
衝突，非本次升級引入。
