---
type: security
scope: ci
---
新增 `dependency-graph` workflow：`main` 更新後把 Gradle 實際解析的套件清單送給 GitHub，Dependabot 才能對 App 使用的套件發出漏洞通知。App 本身沒有變動。
