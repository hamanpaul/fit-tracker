# Garmin Strength Export (M3 producer) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** app 於 workout 結束時自動把準確的 set 資料匯出成 `garmin-strength/v1` JSON，經 SMB 原子寫入 NAS drop，供下游 garmin-corrector（NAS，另案）校正 Garmin 既有 activity。

**Architecture:** 沿用既有 clean-core：純 Kotlin `training/export`（payload + workout→payload 映射，JVM 單元測試）；SMB 寫入抽出 M1 的 `SmbDropWriter` 為通用 `SmbFileDropper`（atomic tmp→rename），bodycomp 與 garmin-strength 共用；匯出於 `finishWorkout` 後自動觸發。

**Tech Stack:** Kotlin、kotlinx.serialization、SMBJ（複用 M1）、Compose。沿用工具鏈（`source ~/android-dev/env.sh`）。

**Downstream（不在本 plan）：** NAS `garmin-corrector` service（homeclaw-builder，Python + python-garminconnect）+ Garmin 帳號 feasibility spike — 見 `docs/superpowers/specs/2026-06-15-m3-garmin-correction-design.md` §3/§4。

**Prerequisite:** 在 `feature/m3-garmin-correction` 分支（off main，含 M1+M2）。

---

## File Structure

```
training/export/GarminStrengthPayload.kt   garmin-strength/v1 model + Json + record_uid（純）
training/export/GarminStrengthExport.kt     workout(id,times)+sets → payload（純）
smb/SmbFileDropper.kt                        通用 atomic SMB 寫入（從 SmbDropWriter 抽出）
smb/SmbDropWriter.kt                         改為委派 SmbFileDropper（bodycomp 不變）
ui/training/TrainingUi.kt                    finishWorkout 後自動匯出 + 狀態（修改）
```

---

## Task 1: garmin-strength/v1 payload（TDD）

**Files:** Create `training/export/GarminStrengthPayload.kt`; Test `app/src/test/.../training/export/GarminStrengthPayloadTest.kt`

- [ ] **Step 1: 失敗測試**
```kotlin
package com.hamanpaul.healthintegrator.training.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GarminStrengthPayloadTest {
    @Test fun serializes_v1_with_sets() {
        val p = GarminStrengthPayload(
            recordUid = "workout-7-1750000000000",
            startedAt = 1750000000000,
            finishedAt = 1750003600000,
            sets = listOf(GarminSetDto("Barbell_Squat", 1, 100.0, 5)),
        )
        val s = GarminStrengthJson.encode(p)
        assertTrue(s.contains("\"schema\":\"garmin-strength/v1\""))
        assertTrue(s.contains("\"record_uid\":\"workout-7-1750000000000\""))
        assertTrue(s.contains("\"exercise_id\":\"Barbell_Squat\""))
        assertTrue(s.contains("\"weight_kg\":100.0"))
        assertTrue(s.contains("\"reps\":5"))
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — `./gradlew :app:testDebugUnitTest --tests "*GarminStrengthPayloadTest*"` → FAIL

- [ ] **Step 3: 實作**
```kotlin
package com.hamanpaul.healthintegrator.training.export

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GarminSetDto(
    @SerialName("exercise_id") val exerciseId: String,
    @SerialName("set_index") val setIndex: Int,
    @SerialName("weight_kg") val weightKg: Double,
    val reps: Int,
)

@Serializable
data class GarminStrengthPayload(
    val schema: String = "garmin-strength/v1",
    @SerialName("record_uid") val recordUid: String,
    @SerialName("started_at") val startedAt: Long,
    @SerialName("finished_at") val finishedAt: Long?,
    val sets: List<GarminSetDto>,
)

object GarminStrengthJson {
    private val json = Json { encodeDefaults = true; explicitNulls = false }
    fun encode(p: GarminStrengthPayload): String = json.encodeToString(GarminStrengthPayload.serializer(), p)
    fun bytes(p: GarminStrengthPayload): ByteArray = encode(p).toByteArray(Charsets.UTF_8)
}
```

- [ ] **Step 4: 跑測試確認通過** — PASS
- [ ] **Step 5: Commit** — `git commit -m "feat(export): garmin-strength/v1 payload"`

---

## Task 2: workout → payload 映射（TDD）

**Files:** Create `training/export/GarminStrengthExport.kt`; Test `.../export/GarminStrengthExportTest.kt`

- [ ] **Step 1: 失敗測試**
```kotlin
package com.hamanpaul.healthintegrator.training.export

import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test

class GarminStrengthExportTest {
    @Test fun maps_workout_to_payload_with_stable_uid() {
        val sets = listOf(
            WorkoutSet("Barbell_Squat", 1, 100.0, 5, restSeconds = 90, completedAt = 1750000100000),
            WorkoutSet("Barbell_Squat", 2, 100.0, 5, restSeconds = 90, completedAt = 1750000300000),
        )
        val p = GarminStrengthExport.build(workoutId = 7, startedAt = 1750000000000, finishedAt = 1750003600000, sets = sets)
        assertEquals("workout-7-1750000000000", p.recordUid)
        assertEquals(2, p.sets.size)
        assertEquals("Barbell_Squat", p.sets[0].exerciseId)
        assertEquals(100.0, p.sets[0].weightKg, 0.0)
        assertEquals(2, p.sets[1].setIndex)
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — FAIL

- [ ] **Step 3: 實作**
```kotlin
package com.hamanpaul.healthintegrator.training.export

import com.hamanpaul.healthintegrator.training.model.WorkoutSet

object GarminStrengthExport {
    fun build(workoutId: Long, startedAt: Long, finishedAt: Long?, sets: List<WorkoutSet>): GarminStrengthPayload =
        GarminStrengthPayload(
            recordUid = "workout-$workoutId-$startedAt",
            startedAt = startedAt,
            finishedAt = finishedAt,
            sets = sets.map { GarminSetDto(it.exerciseId, it.setIndex, it.weightKg, it.reps) },
        )
}
```

- [ ] **Step 4: 跑測試確認通過** — PASS
- [ ] **Step 5: Commit** — `git commit -m "feat(export): workout -> garmin-strength payload mapping"`

---

## Task 3: 抽出通用 SmbFileDropper（複用 M1，含 Samba 整合測試回歸）

**Files:** Create `smb/SmbFileDropper.kt`; Modify `smb/SmbDropWriter.kt`; Test（複用既有）`app/src/test/.../smb/SmbDropWriterIntegrationTest.kt`

- [ ] **Step 1: 抽出 `SmbFileDropper`（把 SmbDropWriter 的 connect/auth/ensureDir/tmp→rename 泛化為 dir+fileName+bytes）**
```kotlin
package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.settings.SmbSettings
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.EnumSet

/** 通用 atomic SMB 落檔：寫 <dir>/<fileName>.tmp 再 rename 成 <dir>/<fileName>。 */
class SmbFileDropper(private val settings: SmbSettings) {
    suspend fun drop(dir: String, fileName: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val tmpPath = "$dir/$fileName.tmp"
        val finalPath = "$dir/$fileName"
        SMBClient().use { client ->
            client.connect(settings.host).use { conn ->
                val ac = AuthenticationContext(settings.user, settings.password.toCharArray(), settings.domain)
                (conn.authenticate(ac).connectShare(settings.share) as DiskShare).use { share ->
                    ensureDir(share, dir)
                    share.openFile(tmpPath, EnumSet.of(AccessMask.GENERIC_WRITE), null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OVERWRITE_IF, null)
                        .use { it.write(bytes, 0L) }
                    share.openFile(tmpPath, EnumSet.of(AccessMask.DELETE, AccessMask.FILE_READ_ATTRIBUTES), null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null)
                        .use { it.rename(finalPath, true) }
                }
            }
        }
        Unit
    }

    private fun ensureDir(share: DiskShare, dir: String) {
        var acc = ""
        for (p in dir.split('/').filter { it.isNotEmpty() }) {
            acc = if (acc.isEmpty()) p else "$acc/$p"
            if (!share.folderExists(acc)) share.mkdir(acc)
        }
    }
}
```

- [ ] **Step 2: `SmbDropWriter` 改為委派 `SmbFileDropper`（bodycomp 行為不變）**
```kotlin
package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.BodyCompJson
import com.hamanpaul.healthintegrator.bodycomp.DropPayload
import com.hamanpaul.healthintegrator.settings.SmbSettings

class SmbDropWriter(private val settings: SmbSettings) : DropWriter {
    private val dropper = SmbFileDropper(settings)
    override suspend fun write(payload: DropPayload) =
        dropper.drop(settings.dropDir, "${payload.recordUid}.json", BodyCompJson.bytes(payload))
}
```

- [ ] **Step 3: 回歸：對本地 Samba 跑 M1 既有整合測試** — Run: `./gradlew :app:testDebugUnitTest --tests "*SmbDropWriterIntegrationTest*"`（Samba 起著）→ PASS（確認抽出未破壞 bodycomp 原子落檔）

- [ ] **Step 4: Commit** — `git commit -m "refactor(smb): extract generic SmbFileDropper (bodycomp delegates)"`

---

## Task 4: finishWorkout 後自動匯出 garmin-strength（修改 UI）

**Files:** Modify `ui/training/TrainingUi.kt`（SessionTab 的「結束」流程）；可加 `data/TrainingRepository.kt` 一個讀 sets 的便利方法（已有 `setsFor`）

- [ ] **Step 1: 結束 workout 時自動匯出**

在 SessionTab「結束」按鈕的 `scope.launch { ... }` 內，`finishWorkout` 之後加入（用既有 `SettingsStore.load()` 取 SMB 設定、`SmbFileDropper` 寫入 `clawed/inbox/garmin-strength`）：
```kotlin
// finishWorkout 之後：
val exportSets = withContext(Dispatchers.IO) { repo.setsFor(id) }
if (exportSets.isNotEmpty()) {
    val payload = GarminStrengthExport.build(id, startedAt, System.currentTimeMillis(), exportSets)
    val smb = withContext(Dispatchers.IO) { SettingsStore(context).load() }
    if (smb != null) {
        try {
            withContext(Dispatchers.IO) {
                SmbFileDropper(smb).drop("clawed/inbox/garmin-strength", "${payload.recordUid}.json", GarminStrengthJson.bytes(payload))
            }
            exportStatus = "已匯出待 Garmin 校正"
        } catch (e: Exception) {
            exportStatus = "待匯出（SMB 連不上，可重試）"
        }
    } else exportStatus = "待匯出（未設定 SMB）"
}
workoutId = null; sets = emptyList(); restStartAt = null
```
（`exportStatus` 為 SessionTab 新增的 `var exportStatus by remember { mutableStateOf("") }`；imports：`GarminStrengthExport`、`GarminStrengthJson`、`SmbFileDropper`、`SettingsStore`。）

- [ ] **Step 2: 失敗不阻塞** — 匯出包在 try/catch，SMB 失敗只更新 `exportStatus`，不影響結束 workout（state 已重置）。

- [ ] **Step 3: build 驗證** — Run: `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL

- [ ] **Step 4: Commit** — `git commit -m "feat(training): auto-export finished workout to SMB (garmin-strength)"`

---

## Task 5: UI 狀態

**Files:** Modify `ui/training/TrainingUi.kt`

- [ ] **Step 1: 在 SessionTab 顯示 `exportStatus`** — 結束後若非空，顯示 `Text(exportStatus)`（例如在開始新 workout 的畫面上方）。
- [ ] **Step 2: build 驗證** — `./gradlew :app:assembleDebug` → SUCCESSFUL
- [ ] **Step 3: Commit** — `git commit -m "feat(ui): show garmin-strength export status"`

---

## Task 6: 收尾

- [ ] **Step 1: 全 JVM 測試** — `./gradlew :app:testDebugUnitTest` → 全綠（含 M1/M2 既有 + 本 plan Task 1/2 + SMB 整合）。
- [ ] **Step 2: README / 文件** 註明 M3 producer 與下游 garmin-corrector（homeclaw-builder，另案，需 Garmin 憑證 + spike）關係。
- [ ] **Step 3: `CHANGELOG.md [Unreleased]`** M3 producer entry。
- [ ] **Step 4: Commit** — `git commit -m "docs(m3): producer export docs + changelog"`

---

## Notes / 下游（NAS，另案）

- `garmin-corrector`（homeclaw-builder service，Python + python-garminconnect）：消費 `garmin-strength/` drop → 依 `started_at`/`finished_at` 配對 Garmin 既有 strength activity → 編輯其 set；消費 M1 既有 body-comp drop → `add_body_composition` 推 Garmin。需 NAS Garmin 憑證。
- **Feasibility spike（先行）**：讀 python-garminconnect 原始碼確認 edit-exercise-sets 方法/參數，對真實 Garmin 帳號實測一次。未過則先只做體脂（B）。
- 動作映射表（free-exercise-db → Garmin `exercise_category`/`exercise_name`）：見設計 spec §6 必備清單；spike 後依 Garmin 實際名稱定案。
