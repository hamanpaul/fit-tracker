# Body-Comp Sync App (M1 producer) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 一個 Android App 讀 Health Connect 的最新體重/體脂，打包成 `health-bodycomp/v1` JSON，每日 21:30（連不上 Samba 則當天補送一次）以 SMB 原子寫入 NAS `/volume4` inbox，並以穩定 `record_uid` 保證每日去重。

**Architecture:** 乾淨分層 — 純 Kotlin 核心（payload / 去重 / 排程計算 / syncer 編排）與 Android 框架轉接層（Health Connect reader、SMB writer、WorkManager、Compose UI）分離。核心以 fake 注入做 JVM 單元測試（TDD 落點）；轉接層做 instrumented / 手動驗證。consumer 端（homeclaw-builder `health-bodycomp-ingest`）為獨立 change，本 App 只負責 producer。

**Tech Stack:** Kotlin 2.x、Jetpack Compose（Material3）、androidx.health.connect:connect-client、com.hierynomus:smbj（SMB2/3）、androidx.work（WorkManager）、androidx.datastore + androidx.security:security-crypto（設定/密碼）、kotlinx.serialization、kotlinx.coroutines。

**Prerequisite（環境）：** 需 Android Studio 環境（JDK 17 + Android SDK + Gradle）。本 plan 的 `./gradlew` 指令在該環境執行；純 JVM 測試走 `./gradlew :app:testDebugUnitTest`，instrumented 走 `./gradlew :app:connectedDebugAndroidTest`（需裝置/模擬器）。

**Package：** `com.hamanpaul.healthintegrator`

---

## File Structure

```
settings.gradle.kts                     root settings + version catalog 啟用
build.gradle.kts                        root（plugins，apply false）
gradle/libs.versions.toml               version catalog
gradle.properties                       AndroidX + Kotlin code style
app/build.gradle.kts                    app module 設定 + 依賴
app/src/main/AndroidManifest.xml        權限 + Application/Activity 宣告
app/src/main/java/com/hamanpaul/healthintegrator/
  HealthIntegratorApp.kt                Application（manual DI 容器）
  MainActivity.kt                       Compose host
  bodycomp/
    DropPayload.kt                      health-bodycomp/v1 model + Json
    RecordUid.kt                        穩定 record_uid
    BodyCompReading.kt                  domain 讀數 + toDropPayload()
  health/
    BodyCompReader.kt                   interface（純）
    HealthConnectBodyCompReader.kt      Health Connect 實作（轉接）
  smb/
    DropWriter.kt                       interface（純）
    AtomicDrop.kt                       tmp→rename 檔名契約（純，可測）
    LocalFileDropWriter.kt              本地檔系統實作（純 JVM 可測）
    SmbDropWriter.kt                    SMBJ 實作（轉接）
  sync/
    SyncResult.kt                       sealed 結果
    LastSyncStore.kt                    去重持久化 interface（純）
    SyncGuard.kt                        每日去重邏輯（純）
    SyncSchedule.kt                     下一個 21:30 delay 計算（純）
    BodyCompSyncer.kt                   編排 read→payload→write→mark（純）
    BodyCompSyncWorker.kt               CoroutineWorker（轉接）
    DailySyncScheduler.kt               WorkManager 排程（轉接）
  settings/
    SmbSettings.kt                      設定 model（純）
    SettingsStore.kt                    DataStore + EncryptedSharedPreferences（轉接）
  ui/
    AppRoot.kt / StatusScreen.kt / SettingsScreen.kt   最小 Compose UI
app/src/test/java/com/hamanpaul/healthintegrator/      JVM 單元測試（TDD）
app/src/androidTest/java/com/hamanpaul/healthintegrator/  instrumented（HC/SMB/Worker）
```

核心純邏輯（`bodycomp/`、`sync/` 的 SyncGuard/SyncSchedule/BodyCompSyncer、`smb/AtomicDrop`+`LocalFileDropWriter`）不依賴 Android framework，放可被 `testDebugUnitTest` 直接跑。

---

## Task 0: Project scaffold

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/hamanpaul/healthintegrator/HealthIntegratorApp.kt`, `app/src/main/java/com/hamanpaul/healthintegrator/MainActivity.kt`

- [ ] **Step 1: 建立 version catalog** `gradle/libs.versions.toml`

```toml
[versions]
agp = "8.5.2"
kotlin = "2.0.20"
coreKtx = "1.13.1"
lifecycle = "2.8.6"
activityCompose = "1.9.2"
composeBom = "2024.09.02"
healthConnect = "1.1.0-rc02"
work = "2.9.1"
datastore = "1.1.1"
securityCrypto = "1.1.0-alpha06"
smbj = "0.13.0"
serialization = "1.7.1"
coroutines = "1.8.1"
junit = "4.13.2"

[libraries]
androidx-core-ktx = { module = "androidx.core:core-ktx", version.ref = "coreKtx" }
androidx-lifecycle-runtime-ktx = { module = "androidx.lifecycle:lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-activity-compose = { module = "androidx.activity:activity-compose", version.ref = "activityCompose" }
androidx-compose-bom = { module = "androidx.compose:compose-bom", version.ref = "composeBom" }
androidx-ui = { module = "androidx.compose.ui:ui" }
androidx-material3 = { module = "androidx.compose.material3:material3" }
androidx-ui-tooling-preview = { module = "androidx.compose.ui:ui-tooling-preview" }
androidx-health-connect = { module = "androidx.health.connect:connect-client", version.ref = "healthConnect" }
androidx-work-runtime-ktx = { module = "androidx.work:work-runtime-ktx", version.ref = "work" }
androidx-datastore-preferences = { module = "androidx.datastore:datastore-preferences", version.ref = "datastore" }
androidx-security-crypto = { module = "androidx.security:security-crypto", version.ref = "securityCrypto" }
smbj = { module = "com.hierynomus:smbj", version.ref = "smbj" }
kotlinx-serialization-json = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "serialization" }
kotlinx-coroutines-android = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-android", version.ref = "coroutines" }
junit = { module = "junit:junit", version.ref = "junit" }
kotlinx-coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
```

> 版本為起點；於 Android Studio 用最新穩定版校正（特別是 `composeBom`、`healthConnect`、`agp`/`kotlin` 對齊）。

- [ ] **Step 2: root `settings.gradle.kts`**

```kotlin
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "health-integrator"
include(":app")
```

- [ ] **Step 3: root `build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
```

- [ ] **Step 4: `gradle.properties`**

```properties
org.gradle.jvmargs=-Xmx2048m
android.useAndroidX=true
kotlin.code.style=official
```

- [ ] **Step 5: `app/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.hamanpaul.healthintegrator"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.hamanpaul.healthintegrator"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.health.connect)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.security.crypto)
    implementation(libs.smbj)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.junit)
}
```

- [ ] **Step 6: `app/src/main/AndroidManifest.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.health.READ_WEIGHT" />
    <uses-permission android:name="android.permission.health.READ_BODY_FAT" />
    <uses-permission android:name="android.permission.health.READ_LEAN_BODY_MASS" />
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />

    <application
        android:name=".HealthIntegratorApp"
        android:label="health-integrator"
        android:theme="@style/Theme.Material3.DayNight.NoActionBar">

        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
            <!-- Health Connect 權限說明頁（Android 14+ rationale intent） -->
            <intent-filter>
                <action android:name="androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE" />
            </intent-filter>
        </activity>
        <!-- Android 13 及以下的 rationale activity alias 由 HC 套件處理；如需可後補。 -->
    </application>
</manifest>
```

- [ ] **Step 7: `HealthIntegratorApp.kt`（先放空容器，後續任務填）**

```kotlin
package com.hamanpaul.healthintegrator

import android.app.Application

class HealthIntegratorApp : Application()
```

- [ ] **Step 8: `MainActivity.kt`（先最小可啟動）**

```kotlin
package com.hamanpaul.healthintegrator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Surface { Text("health-integrator") } } }
    }
}
```

- [ ] **Step 9: 驗證可 build**

Run: `./gradlew :app:assembleDebug`
Expected: BUILD SUCCESSFUL

- [ ] **Step 10: Commit**

```bash
git add settings.gradle.kts build.gradle.kts gradle.properties gradle/ app/
git commit -m "feat(app): Android scaffold (Compose + version catalog)"
```

---

## Task 1: DropPayload model + JSON（JVM 單元測試）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/bodycomp/DropPayload.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/bodycomp/DropPayloadTest.kt`

- [ ] **Step 1: 寫失敗測試**

```kotlin
package com.hamanpaul.healthintegrator.bodycomp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DropPayloadTest {
    @Test fun serializes_required_fields_and_omits_nulls() {
        val p = DropPayload(
            recordUid = "bodycomp-2026-06-14",
            capturedAt = "2026-06-14T21:30:05+08:00",
            localDate = "2026-06-14",
            weightKg = 72.5,
            bodyFatPercent = 18.2,
        )
        val s = BodyCompJson.encode(p)
        assertTrue(s.contains("\"schema\":\"health-bodycomp/v1\""))
        assertTrue(s.contains("\"record_uid\":\"bodycomp-2026-06-14\""))
        assertTrue(s.contains("\"captured_at\":\"2026-06-14T21:30:05+08:00\""))
        assertTrue(s.contains("\"weight_kg\":72.5"))
        assertTrue(s.contains("\"body_fat_percent\":18.2"))
        assertFalse(s.contains("lean_mass_kg")) // null 省略
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejects_when_both_weight_and_fat_missing() {
        DropPayload(
            recordUid = "bodycomp-2026-06-14",
            capturedAt = "2026-06-14T21:30:05+08:00",
            localDate = "2026-06-14",
        )
    }
}
```

- [ ] **Step 2: 跑測試確認失敗**

Run: `./gradlew :app:testDebugUnitTest --tests "*DropPayloadTest*"`
Expected: FAIL（`DropPayload` / `BodyCompJson` 未定義）

- [ ] **Step 3: 實作**

```kotlin
package com.hamanpaul.healthintegrator.bodycomp

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class DropPayload(
    val schema: String = "health-bodycomp/v1",
    @SerialName("record_uid") val recordUid: String,
    @SerialName("captured_at") val capturedAt: String,
    @SerialName("local_date") val localDate: String,
    val source: String = "health-connect",
    @SerialName("source_app") val sourceApp: String? = null,
    @SerialName("weight_kg") val weightKg: Double? = null,
    @SerialName("body_fat_percent") val bodyFatPercent: Double? = null,
    @SerialName("lean_mass_kg") val leanMassKg: Double? = null,
    val bmi: Double? = null,
) {
    init {
        require(weightKg != null || bodyFatPercent != null) {
            "payload must have at least one of weight_kg / body_fat_percent"
        }
    }
}

object BodyCompJson {
    private val json = Json { encodeDefaults = true; explicitNulls = false }
    fun encode(p: DropPayload): String = json.encodeToString(DropPayload.serializer(), p)
    fun bytes(p: DropPayload): ByteArray = encode(p).toByteArray(Charsets.UTF_8)
}
```

- [ ] **Step 4: 跑測試確認通過**

Run: `./gradlew :app:testDebugUnitTest --tests "*DropPayloadTest*"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/bodycomp/DropPayload.kt app/src/test/java/com/hamanpaul/healthintegrator/bodycomp/DropPayloadTest.kt
git commit -m "feat(bodycomp): health-bodycomp/v1 payload + JSON"
```

---

## Task 2: RecordUid（JVM 單元測試）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/bodycomp/RecordUid.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/bodycomp/RecordUidTest.kt`

- [ ] **Step 1: 寫失敗測試**

```kotlin
package com.hamanpaul.healthintegrator.bodycomp

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RecordUidTest {
    @Test fun stable_uid_per_local_date() {
        assertEquals("bodycomp-2026-06-14", RecordUid.forDate(LocalDate.of(2026, 6, 14)))
        // 同日同源穩定：再呼叫一次結果相同
        assertEquals(
            RecordUid.forDate(LocalDate.of(2026, 6, 14)),
            RecordUid.forDate(LocalDate.of(2026, 6, 14)),
        )
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** — Run: `./gradlew :app:testDebugUnitTest --tests "*RecordUidTest*"` → FAIL

- [ ] **Step 3: 實作**

```kotlin
package com.hamanpaul.healthintegrator.bodycomp

import java.time.LocalDate

object RecordUid {
    fun forDate(localDate: LocalDate): String = "bodycomp-$localDate"
}
```

- [ ] **Step 4: 跑測試確認通過** — Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/bodycomp/RecordUid.kt app/src/test/java/com/hamanpaul/healthintegrator/bodycomp/RecordUidTest.kt
git commit -m "feat(bodycomp): stable record_uid per local date"
```

---

## Task 3: BodyCompReading + toDropPayload（JVM 單元測試）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/bodycomp/BodyCompReading.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/bodycomp/BodyCompReadingTest.kt`

- [ ] **Step 1: 寫失敗測試**

```kotlin
package com.hamanpaul.healthintegrator.bodycomp

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class BodyCompReadingTest {
    private val tpe = ZoneId.of("Asia/Taipei")

    @Test fun maps_to_payload_with_offset_and_local_date() {
        // 2026-06-14T21:30:05+08:00 == 2026-06-14T13:30:05Z
        val reading = BodyCompReading(
            capturedAt = Instant.parse("2026-06-14T13:30:05Z"),
            zone = tpe,
            weightKg = 72.5,
            bodyFatPercent = 18.2,
            leanMassKg = 58.1,
            sourceApp = "小米運動",
        )
        val p = reading.toDropPayload()
        assertEquals("2026-06-14", p.localDate)
        assertEquals("bodycomp-2026-06-14", p.recordUid)
        assertEquals("2026-06-14T21:30:05+08:00", p.capturedAt)
        assertEquals(72.5, p.weightKg!!, 0.0)
        assertEquals(18.2, p.bodyFatPercent!!, 0.0)
        assertEquals(58.1, p.leanMassKg!!, 0.0)
        assertEquals("小米運動", p.sourceApp)
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** → FAIL

- [ ] **Step 3: 實作**

```kotlin
package com.hamanpaul.healthintegrator.bodycomp

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class BodyCompReading(
    val capturedAt: Instant,
    val zone: ZoneId,
    val weightKg: Double?,
    val bodyFatPercent: Double?,
    val leanMassKg: Double?,
    val sourceApp: String?,
) {
    val localDate: LocalDate get() = capturedAt.atZone(zone).toLocalDate()

    fun toDropPayload(bmi: Double? = null): DropPayload = DropPayload(
        recordUid = RecordUid.forDate(localDate),
        capturedAt = capturedAt.atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
        localDate = localDate.toString(),
        sourceApp = sourceApp,
        weightKg = weightKg,
        bodyFatPercent = bodyFatPercent,
        leanMassKg = leanMassKg,
        bmi = bmi,
    )
}
```

- [ ] **Step 4: 跑測試確認通過** → PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/bodycomp/BodyCompReading.kt app/src/test/java/com/hamanpaul/healthintegrator/bodycomp/BodyCompReadingTest.kt
git commit -m "feat(bodycomp): reading domain + payload mapping"
```

---

## Task 4: SyncGuard 每日去重（JVM 單元測試）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/sync/LastSyncStore.kt`, `app/src/main/java/com/hamanpaul/healthintegrator/sync/SyncGuard.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/sync/SyncGuardTest.kt`

- [ ] **Step 1: 寫失敗測試（含 fake store）**

```kotlin
package com.hamanpaul.healthintegrator.sync

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

private class FakeLastSyncStore(var date: LocalDate? = null) : LastSyncStore {
    override suspend fun lastSyncedDate(): LocalDate? = date
    override suspend fun setLastSyncedDate(d: LocalDate) { date = d }
}

class SyncGuardTest {
    private val today = LocalDate.of(2026, 6, 14)

    @Test fun syncs_when_not_synced_today() = runTest {
        val g = SyncGuard(FakeLastSyncStore(date = null))
        assertTrue(g.shouldSync(today, force = false))
    }

    @Test fun skips_when_already_synced_today() = runTest {
        val g = SyncGuard(FakeLastSyncStore(date = today))
        assertFalse(g.shouldSync(today, force = false))
    }

    @Test fun force_overrides_guard() = runTest {
        val g = SyncGuard(FakeLastSyncStore(date = today))
        assertTrue(g.shouldSync(today, force = true))
    }

    @Test fun mark_persists_date() = runTest {
        val store = FakeLastSyncStore()
        SyncGuard(store).markSynced(today)
        assertTrue(store.date == today)
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** → FAIL

- [ ] **Step 3: 實作**

```kotlin
// LastSyncStore.kt
package com.hamanpaul.healthintegrator.sync

import java.time.LocalDate

interface LastSyncStore {
    suspend fun lastSyncedDate(): LocalDate?
    suspend fun setLastSyncedDate(date: LocalDate)
}
```

```kotlin
// SyncGuard.kt
package com.hamanpaul.healthintegrator.sync

import java.time.LocalDate

class SyncGuard(private val store: LastSyncStore) {
    suspend fun shouldSync(today: LocalDate, force: Boolean): Boolean =
        force || store.lastSyncedDate() != today

    suspend fun markSynced(date: LocalDate) = store.setLastSyncedDate(date)
}
```

- [ ] **Step 4: 跑測試確認通過** → PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/sync/LastSyncStore.kt app/src/main/java/com/hamanpaul/healthintegrator/sync/SyncGuard.kt app/src/test/java/com/hamanpaul/healthintegrator/sync/SyncGuardTest.kt
git commit -m "feat(sync): per-day dedup guard"
```

---

## Task 5: SyncSchedule 下一個 21:30（JVM 單元測試）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/sync/SyncSchedule.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/sync/SyncScheduleTest.kt`

- [ ] **Step 1: 寫失敗測試**

```kotlin
package com.hamanpaul.healthintegrator.sync

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class SyncScheduleTest {
    private val tpe = ZoneId.of("Asia/Taipei")

    @Test fun before_2130_runs_same_day() {
        val now = LocalDateTime.of(2026, 6, 14, 20, 0).atZone(tpe)
        val delay = SyncSchedule.nextRunDelayMillis(now)
        assertEquals(90L * 60 * 1000, delay) // 90 分鐘到 21:30
    }

    @Test fun after_2130_runs_next_day() {
        val now = LocalDateTime.of(2026, 6, 14, 22, 0).atZone(tpe)
        val delay = SyncSchedule.nextRunDelayMillis(now)
        assertEquals((23L * 60 + 30) * 60 * 1000, delay) // 隔日 21:30
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** → FAIL

- [ ] **Step 3: 實作**

```kotlin
package com.hamanpaul.healthintegrator.sync

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

object SyncSchedule {
    val SYNC_TIME: LocalTime = LocalTime.of(21, 30)

    fun nextRunDelayMillis(now: ZonedDateTime, at: LocalTime = SYNC_TIME): Long {
        var next = now.toLocalDate().atTime(at).atZone(now.zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis()
    }
}
```

- [ ] **Step 4: 跑測試確認通過** → PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/sync/SyncSchedule.kt app/src/test/java/com/hamanpaul/healthintegrator/sync/SyncScheduleTest.kt
git commit -m "feat(sync): next-2130 delay calc"
```

---

## Task 6: BodyCompSyncer 編排（JVM 單元測試）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/sync/SyncResult.kt`, `app/src/main/java/com/hamanpaul/healthintegrator/health/BodyCompReader.kt`, `app/src/main/java/com/hamanpaul/healthintegrator/smb/DropWriter.kt`, `app/src/main/java/com/hamanpaul/healthintegrator/sync/BodyCompSyncer.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/sync/BodyCompSyncerTest.kt`

- [ ] **Step 1: 寫失敗測試（fake reader/writer/store）**

```kotlin
package com.hamanpaul.healthintegrator.sync

import com.hamanpaul.healthintegrator.bodycomp.BodyCompReading
import com.hamanpaul.healthintegrator.bodycomp.DropPayload
import com.hamanpaul.healthintegrator.health.BodyCompReader
import com.hamanpaul.healthintegrator.smb.DropWriter
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

private class FakeReader(val reading: BodyCompReading?) : BodyCompReader {
    override suspend fun latest(): BodyCompReading? = reading
}
private class FakeWriter(var written: DropPayload? = null, val fail: Boolean = false) : DropWriter {
    override suspend fun write(payload: DropPayload) {
        if (fail) throw RuntimeException("smb down")
        written = payload
    }
}
private class MutStore(var d: java.time.LocalDate? = null) : LastSyncStore {
    override suspend fun lastSyncedDate() = d
    override suspend fun setLastSyncedDate(date: java.time.LocalDate) { d = date }
}

class BodyCompSyncerTest {
    private val tpe = ZoneId.of("Asia/Taipei")
    // 固定「今天」= 2026-06-14（台北）
    private val clock = Clock.fixed(Instant.parse("2026-06-14T13:30:05Z"), tpe)
    private fun reading() = BodyCompReading(
        capturedAt = Instant.parse("2026-06-14T13:30:05Z"), zone = tpe,
        weightKg = 72.5, bodyFatPercent = 18.2, leanMassKg = null, sourceApp = "小米運動",
    )

    @Test fun happy_path_writes_and_marks() = runTest {
        val writer = FakeWriter(); val store = MutStore()
        val syncer = BodyCompSyncer(FakeReader(reading()), writer, SyncGuard(store), clock, tpe)
        val r = syncer.sync(force = false)
        assertTrue(r is SyncResult.Synced)
        assertEquals("bodycomp-2026-06-14", writer.written!!.recordUid)
        assertEquals(java.time.LocalDate.of(2026, 6, 14), store.d)
    }

    @Test fun skips_when_already_synced_today() = runTest {
        val writer = FakeWriter(); val store = MutStore(d = java.time.LocalDate.of(2026, 6, 14))
        val syncer = BodyCompSyncer(FakeReader(reading()), writer, SyncGuard(store), clock, tpe)
        assertTrue(syncer.sync(force = false) is SyncResult.Skipped)
        assertNull(writer.written)
    }

    @Test fun no_reading_returns_noreading() = runTest {
        val writer = FakeWriter(); val store = MutStore()
        val syncer = BodyCompSyncer(FakeReader(null), writer, SyncGuard(store), clock, tpe)
        assertTrue(syncer.sync(force = false) is SyncResult.NoReading)
        assertNull(store.d) // 沒讀數不標記
    }

    @Test fun writer_failure_does_not_mark() = runTest {
        val writer = FakeWriter(fail = true); val store = MutStore()
        val syncer = BodyCompSyncer(FakeReader(reading()), writer, SyncGuard(store), clock, tpe)
        var threw = false
        try { syncer.sync(force = false) } catch (e: Exception) { threw = true }
        assertTrue(threw)
        assertNull(store.d) // 失敗不標記 → 可重試
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** → FAIL

- [ ] **Step 3: 實作 interfaces + syncer**

```kotlin
// SyncResult.kt
package com.hamanpaul.healthintegrator.sync

import com.hamanpaul.healthintegrator.bodycomp.DropPayload

sealed interface SyncResult {
    data class Synced(val payload: DropPayload) : SyncResult
    data object Skipped : SyncResult
    data object NoReading : SyncResult
}
```

```kotlin
// health/BodyCompReader.kt
package com.hamanpaul.healthintegrator.health

import com.hamanpaul.healthintegrator.bodycomp.BodyCompReading

interface BodyCompReader { suspend fun latest(): BodyCompReading? }
```

```kotlin
// smb/DropWriter.kt
package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.DropPayload

interface DropWriter { suspend fun write(payload: DropPayload) }
```

```kotlin
// sync/BodyCompSyncer.kt
package com.hamanpaul.healthintegrator.sync

import com.hamanpaul.healthintegrator.health.BodyCompReader
import com.hamanpaul.healthintegrator.smb.DropWriter
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

class BodyCompSyncer(
    private val reader: BodyCompReader,
    private val writer: DropWriter,
    private val guard: SyncGuard,
    private val clock: Clock,
    private val zone: ZoneId,
) {
    /** @throws Exception 當寫入失敗時往上拋，讓 Worker 觸發重試（不標記已同步）。 */
    suspend fun sync(force: Boolean): SyncResult {
        val today = LocalDate.now(clock.withZone(zone))
        if (!guard.shouldSync(today, force)) return SyncResult.Skipped
        val reading = reader.latest() ?: return SyncResult.NoReading
        val payload = reading.toDropPayload()
        writer.write(payload)
        guard.markSynced(today)
        return SyncResult.Synced(payload)
    }
}
```

- [ ] **Step 4: 跑測試確認通過** → PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/sync/SyncResult.kt app/src/main/java/com/hamanpaul/healthintegrator/health/BodyCompReader.kt app/src/main/java/com/hamanpaul/healthintegrator/smb/DropWriter.kt app/src/main/java/com/hamanpaul/healthintegrator/sync/BodyCompSyncer.kt app/src/test/java/com/hamanpaul/healthintegrator/sync/BodyCompSyncerTest.kt
git commit -m "feat(sync): BodyCompSyncer orchestration (read→payload→write→mark)"
```

---

## Task 7: Atomic drop 檔名契約 + LocalFileDropWriter（JVM 單元測試）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/smb/AtomicDrop.kt`, `app/src/main/java/com/hamanpaul/healthintegrator/smb/LocalFileDropWriter.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/smb/LocalFileDropWriterTest.kt`

- [ ] **Step 1: 寫失敗測試（用 java.nio 臨時目錄驗證 tmp→rename、只留 *.json）**

```kotlin
package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.DropPayload
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalFileDropWriterTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun payload() = DropPayload(
        recordUid = "bodycomp-2026-06-14",
        capturedAt = "2026-06-14T21:30:05+08:00",
        localDate = "2026-06-14",
        weightKg = 72.5,
    )

    @Test fun writes_only_final_json_no_tmp_left() = runTest {
        val dir = tmp.newFolder("inbox")
        LocalFileDropWriter(dir.toPath()).write(payload())
        val names = dir.list()!!.toList()
        assertTrue(names.contains("bodycomp-2026-06-14.json"))
        assertTrue(names.none { it.endsWith(".tmp") })
    }

    @Test fun resend_same_day_overwrites_not_duplicates() = runTest {
        val dir = tmp.newFolder("inbox")
        val w = LocalFileDropWriter(dir.toPath())
        w.write(payload()); w.write(payload())
        assertEquals(1, dir.list()!!.count { it == "bodycomp-2026-06-14.json" })
    }
}
```

- [ ] **Step 2: 跑測試確認失敗** → FAIL

- [ ] **Step 3: 實作契約 + 本地 writer**

```kotlin
// AtomicDrop.kt — 單一來源的檔名契約（SMB 與本地共用）
package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.DropPayload

object AtomicDrop {
    fun tmpName(p: DropPayload) = "${p.recordUid}.json.tmp"
    fun finalName(p: DropPayload) = "${p.recordUid}.json"
}
```

```kotlin
// LocalFileDropWriter.kt
package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.BodyCompJson
import com.hamanpaul.healthintegrator.bodycomp.DropPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class LocalFileDropWriter(private val dir: Path) : DropWriter {
    override suspend fun write(payload: DropPayload) = withContext(Dispatchers.IO) {
        Files.createDirectories(dir)
        val tmp = dir.resolve(AtomicDrop.tmpName(payload))
        val fin = dir.resolve(AtomicDrop.finalName(payload))
        Files.write(tmp, BodyCompJson.bytes(payload))
        try {
            Files.move(tmp, fin, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(tmp, fin, StandardCopyOption.REPLACE_EXISTING)
        }
        Unit
    }
}
```

- [ ] **Step 4: 跑測試確認通過** → PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/smb/AtomicDrop.kt app/src/main/java/com/hamanpaul/healthintegrator/smb/LocalFileDropWriter.kt app/src/test/java/com/hamanpaul/healthintegrator/smb/LocalFileDropWriterTest.kt
git commit -m "feat(smb): atomic drop contract + local-file writer (tested)"
```

---

## Task 8: SmbDropWriter（SMBJ 轉接，instrumented/手動驗證）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/settings/SmbSettings.kt`, `app/src/main/java/com/hamanpaul/healthintegrator/smb/SmbDropWriter.kt`
- Test（instrumented，需可達 SMB）: `app/src/androidTest/java/com/hamanpaul/healthintegrator/smb/SmbDropWriterAndroidTest.kt`

- [ ] **Step 1: SmbSettings model**

```kotlin
package com.hamanpaul.healthintegrator.settings

data class SmbSettings(
    val host: String,        // 192.168.10.10 或 PaulPrivate
    val share: String,       // 1T-CLAW
    val dropDir: String,     // clawed/inbox/health-bodycomp
    val domain: String = "",
    val user: String,
    val password: String,
)
```

- [ ] **Step 2: SmbDropWriter（SMBJ，沿用 AtomicDrop 契約）**

```kotlin
package com.hamanpaul.healthintegrator.smb

import com.hamanpaul.healthintegrator.bodycomp.BodyCompJson
import com.hamanpaul.healthintegrator.bodycomp.DropPayload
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

class SmbDropWriter(private val settings: SmbSettings) : DropWriter {
    override suspend fun write(payload: DropPayload) = withContext(Dispatchers.IO) {
        val bytes = BodyCompJson.bytes(payload)
        val tmpPath = "${settings.dropDir}/${AtomicDrop.tmpName(payload)}"
        val finalPath = "${settings.dropDir}/${AtomicDrop.finalName(payload)}"
        SMBClient().use { client ->
            client.connect(settings.host).use { conn ->
                val ac = AuthenticationContext(
                    settings.user, settings.password.toCharArray(), settings.domain,
                )
                val session = conn.authenticate(ac)
                (session.connectShare(settings.share) as DiskShare).use { share ->
                    ensureDir(share, settings.dropDir)
                    // 寫 tmp（OVERWRITE_IF）
                    share.openFile(
                        tmpPath,
                        EnumSet.of(AccessMask.GENERIC_WRITE),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OVERWRITE_IF,
                        null,
                    ).use { f -> f.write(bytes, 0L) }
                    // rename → final（replaceIfExists=true）
                    if (share.fileExists(finalPath)) share.rm(finalPath)
                    share.openFile(
                        tmpPath,
                        EnumSet.of(AccessMask.GENERIC_ALL),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OPEN,
                        null,
                    ).use { f -> f.rename(finalPath, true) }
                }
            }
        }
        Unit
    }

    private fun ensureDir(share: DiskShare, dir: String) {
        val parts = dir.split('/').filter { it.isNotEmpty() }
        var acc = ""
        for (p in parts) {
            acc = if (acc.isEmpty()) p else "$acc/$p"
            if (!share.folderExists(acc)) share.mkdir(acc)
        }
    }
}
```

- [ ] **Step 3: instrumented 測試（CI 不跑；需設可達 SMB 環境變數/常數）**

```kotlin
package com.hamanpaul.healthintegrator.smb

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.bodycomp.DropPayload
import com.hamanpaul.healthintegrator.settings.SmbSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SmbDropWriterAndroidTest {
    // 僅在提供測試 SMB 時執行（否則 assume 跳過）。請填入測試用分享，勿用正式帳密。
    private val host = System.getProperty("SMB_TEST_HOST") ?: ""

    @Test fun writes_json_to_share() = runBlocking {
        assumeTrue("set -DSMB_TEST_HOST to run", host.isNotEmpty())
        val s = SmbSettings(
            host = host, share = "test", dropDir = "inbox/health-bodycomp",
            user = "test", password = "test",
        )
        SmbDropWriter(s).write(
            DropPayload(
                recordUid = "bodycomp-2026-06-14",
                capturedAt = "2026-06-14T21:30:05+08:00",
                localDate = "2026-06-14", weightKg = 72.5,
            ),
        )
        // 人工或後續以 SMB list 斷言 bodycomp-2026-06-14.json 存在、無 .tmp 殘留
    }
}
```

- [ ] **Step 4: 驗證**

Run（有裝置 + 測試 SMB 時）: `./gradlew :app:connectedDebugAndroidTest --tests "*SmbDropWriterAndroidTest*" -PtestSmbHost=...`
否則：手動 e2e（Task 12）。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/settings/SmbSettings.kt app/src/main/java/com/hamanpaul/healthintegrator/smb/SmbDropWriter.kt app/src/androidTest/java/com/hamanpaul/healthintegrator/smb/SmbDropWriterAndroidTest.kt
git commit -m "feat(smb): SMBJ drop writer (atomic tmp→rename)"
```

---

## Task 9: Health Connect reader（轉接，instrumented/手動）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/health/HealthConnectBodyCompReader.kt`, `app/src/main/java/com/hamanpaul/healthintegrator/health/HealthPermissions.kt`

- [ ] **Step 1: 權限集合**

```kotlin
package com.hamanpaul.healthintegrator.health

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.WeightRecord

object HealthPermissions {
    val READ: Set<String> = setOf(
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class),
        HealthPermission.getReadPermission(LeanBodyMassRecord::class),
    )
}
```

- [ ] **Step 2: reader 實作**

```kotlin
package com.hamanpaul.healthintegrator.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.hamanpaul.healthintegrator.bodycomp.BodyCompReading
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class HealthConnectBodyCompReader(
    private val client: HealthConnectClient,
    private val zone: ZoneId,
    private val lookback: Duration = Duration.ofDays(7),
) : BodyCompReader {

    override suspend fun latest(): BodyCompReading? {
        val now = Instant.now()
        val range = TimeRangeFilter.between(now.minus(lookback), now)

        val weight = client.readRecords(ReadRecordsRequest(WeightRecord::class, range))
            .records.maxByOrNull { it.time }
        val fat = client.readRecords(ReadRecordsRequest(BodyFatRecord::class, range))
            .records.maxByOrNull { it.time }
        val lean = client.readRecords(ReadRecordsRequest(LeanBodyMassRecord::class, range))
            .records.maxByOrNull { it.time }

        if (weight == null && fat == null) return null
        val capturedAt = listOfNotNull(weight?.time, fat?.time).max()

        return BodyCompReading(
            capturedAt = capturedAt,
            zone = zone,
            weightKg = weight?.weight?.inKilograms,
            bodyFatPercent = fat?.percentage?.value,
            leanMassKg = lean?.mass?.inKilograms,
            sourceApp = weight?.metadata?.dataOrigin?.packageName
                ?: fat?.metadata?.dataOrigin?.packageName,
        )
    }
}
```

- [ ] **Step 3: 驗證** — 由 Task 12 手動 e2e（讀真實 Health Connect 讀數）涵蓋；HC 無法 JVM 單元測試。

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/health/HealthPermissions.kt app/src/main/java/com/hamanpaul/healthintegrator/health/HealthConnectBodyCompReader.kt
git commit -m "feat(health): Health Connect body-comp reader"
```

---

## Task 10: SettingsStore（DataStore + 加密密碼，轉接）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/settings/SettingsStore.kt`

- [ ] **Step 1: 實作（非密碼欄位走 DataStore；password 走 EncryptedSharedPreferences）**

```kotlin
package com.hamanpaul.healthintegrator.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "smb_settings")

class SettingsStore(private val context: Context) {
    private val kHost = stringPreferencesKey("host")
    private val kShare = stringPreferencesKey("share")
    private val kDir = stringPreferencesKey("dropDir")
    private val kDomain = stringPreferencesKey("domain")
    private val kUser = stringPreferencesKey("user")

    private val securePrefs by lazy {
        val master = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context, "smb_secure", master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    suspend fun load(): SmbSettings? {
        val p = context.dataStore.data.first()
        val host = p[kHost] ?: return null
        val pwd = securePrefs.getString("password", null) ?: return null
        return SmbSettings(
            host = host,
            share = p[kShare] ?: "1T-CLAW",
            dropDir = p[kDir] ?: "clawed/inbox/health-bodycomp",
            domain = p[kDomain] ?: "",
            user = p[kUser] ?: "",
            password = pwd,
        )
    }

    suspend fun save(s: SmbSettings) {
        context.dataStore.edit {
            it[kHost] = s.host; it[kShare] = s.share; it[kDir] = s.dropDir
            it[kDomain] = s.domain; it[kUser] = s.user
        }
        securePrefs.edit().putString("password", s.password).apply()
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/settings/SettingsStore.kt
git commit -m "feat(settings): SMB settings store (encrypted password)"
```

---

## Task 11: Worker + WorkManager 排程（轉接）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/sync/SyncStores.kt`（DataStore-backed LastSyncStore）、`app/src/main/java/com/hamanpaul/healthintegrator/sync/BodyCompSyncWorker.kt`、`app/src/main/java/com/hamanpaul/healthintegrator/sync/DailySyncScheduler.kt`

- [ ] **Step 1: DataStore-backed LastSyncStore**

```kotlin
package com.hamanpaul.healthintegrator.sync

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.time.LocalDate

private val Context.syncStore by preferencesDataStore(name = "sync_state")

class DataStoreLastSyncStore(private val context: Context) : LastSyncStore {
    private val key = stringPreferencesKey("last_synced_local_date")
    override suspend fun lastSyncedDate(): LocalDate? =
        context.syncStore.data.first()[key]?.let(LocalDate::parse)
    override suspend fun setLastSyncedDate(date: LocalDate) {
        context.syncStore.edit { it[key] = date.toString() }
    }
}
```

- [ ] **Step 2: CoroutineWorker（組裝 syncer；失敗→retry）**

```kotlin
package com.hamanpaul.healthintegrator.sync

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hamanpaul.healthintegrator.health.HealthConnectBodyCompReader
import com.hamanpaul.healthintegrator.settings.SettingsStore
import com.hamanpaul.healthintegrator.smb.SmbDropWriter
import java.time.Clock
import java.time.ZoneId

class BodyCompSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val force = inputData.getBoolean(KEY_FORCE, false)
        val settings = SettingsStore(applicationContext).load()
            ?: return Result.failure() // 未設定 SMB
        val zone = ZoneId.systemDefault()
        val syncer = BodyCompSyncer(
            reader = HealthConnectBodyCompReader(
                HealthConnectClient.getOrCreate(applicationContext), zone,
            ),
            writer = SmbDropWriter(settings),
            guard = SyncGuard(DataStoreLastSyncStore(applicationContext)),
            clock = Clock.system(zone),
            zone = zone,
        )
        return try {
            syncer.sync(force); Result.success()
        } catch (e: Exception) {
            Result.retry() // 連不上 → 連線恢復/backoff 後重試（當天補送）
        } finally {
            if (!force) DailySyncScheduler(applicationContext).scheduleNext()
        }
    }

    companion object { const val KEY_FORCE = "force" }
}
```

- [ ] **Step 3: 排程器（21:30 OneTimeWork + 連線 constraint + backoff；完成後排下一天）**

```kotlin
package com.hamanpaul.healthintegrator.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class DailySyncScheduler(private val context: Context) {

    fun scheduleNext() {
        val delay = SyncSchedule.nextRunDelayMillis(ZonedDateTime.now())
        val req = OneTimeWorkRequestBuilder<BodyCompSyncWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(DAILY, ExistingWorkPolicy.REPLACE, req)
    }

    fun syncNow() {
        val req = OneTimeWorkRequestBuilder<BodyCompSyncWorker>()
            .setInputData(Data.Builder().putBoolean(BodyCompSyncWorker.KEY_FORCE, true).build())
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueue(req)
    }

    companion object { const val DAILY = "daily-bodycomp-sync" }
}
```

> 註：WorkManager 失敗 `Result.retry()` + `CONNECTED` constraint 即達成「連不上→當天連線恢復後補送一次」；`SyncGuard` 保證當天只成功送一次。`scheduleNext()` 於每次跑完排下一個 21:30。

- [ ] **Step 4: 驗證** — 排程時間算式已於 Task 5 單元測試；Worker 行為由 Task 12 手動 e2e 驗證（WorkManager 可用 `androidx.work:work-testing` 寫 instrumented，列為後續強化）。

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/sync/SyncStores.kt app/src/main/java/com/hamanpaul/healthintegrator/sync/BodyCompSyncWorker.kt app/src/main/java/com/hamanpaul/healthintegrator/sync/DailySyncScheduler.kt
git commit -m "feat(sync): WorkManager daily 21:30 worker + scheduler"
```

---

## Task 12: 最小 UI + 權限 + 啟動排程（轉接）

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/ui/AppRoot.kt`, `app/src/main/java/com/hamanpaul/healthintegrator/ui/StatusScreen.kt`, `app/src/main/java/com/hamanpaul/healthintegrator/ui/SettingsScreen.kt`
- Modify: `MainActivity.kt`、`HealthIntegratorApp.kt`

- [ ] **Step 1: 權限請求 + 狀態頁 + 設定頁 + 手動鈕（Compose）**

> 內容：`AppRoot` 用 `rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract())` 請求 `HealthPermissions.READ`；授權後顯示 `StatusScreen`（最近讀數 via `HealthConnectBodyCompReader.latest()`、`SettingsStore` 的上次同步狀態、「重新同步」鈕呼叫 `DailySyncScheduler(ctx).syncNow()`）；`SettingsScreen` 編輯 `SmbSettings` 存進 `SettingsStore`。`MainActivity` 於有設定時呼叫 `DailySyncScheduler(ctx).scheduleNext()` 啟動每日排程。完整 composable 由實作者依 Material3 撰寫；UI 細節非 M1 驗收重點，驗收以「手動鈕→NAS 出現正確 json」為準。

- [ ] **Step 2: 手動 e2e 驗證（M1 驗收）**

1. 安裝 debug APK 到實機；於 Health Connect 確認有體重/體脂（由體脂計 app 同步）。
2. App 內授權 HC、填 SMB 設定（host `192.168.10.10`、share `1T-CLAW`、dir `clawed/inbox/health-bodycomp`、帳密）。
3. 按「重新同步」。
4. 在 NAS 確認 `\\PaulPrivate\1T-CLAW\clawed\inbox\health-bodycomp\bodycomp-YYYY-MM-DD.json` 出現、內容正確、無 `.tmp` 殘留。
5. 再按一次→確認同檔被覆蓋（不產生第二檔）。

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/hamanpaul/healthintegrator/ui/ app/src/main/java/com/hamanpaul/healthintegrator/MainActivity.kt app/src/main/java/com/hamanpaul/healthintegrator/HealthIntegratorApp.kt
git commit -m "feat(ui): permission flow + status/settings + manual resync"
```

---

## Task 13: 收尾（防護 + docs + changelog）

- [ ] **Step 1: secret guardrail** — 確認 `secrets.properties` / 加密儲存皆已 `.gitignore`；`git grep -nE "password|PaulPrivate"` 在 committed 檔（排除 docs/plan）無帳密值。

- [ ] **Step 2: 全測試**

Run: `./gradlew :app:testDebugUnitTest`
Expected: 所有 JVM 單元測試 PASS（Task 1–7 核心）。

- [ ] **Step 3: README / module 文件** 反映實際 build/run（`./gradlew assembleDebug`、安裝、設定）。

- [ ] **Step 4: `CHANGELOG.md [Unreleased]`** 補一條：M1 producer app（Health Connect → SMB drop）實作完成。

- [ ] **Step 5: Commit**

```bash
git add -A
git commit -m "docs(app): M1 producer build/run docs + changelog"
```

---

## Notes / 後續

- consumer 端 `health-bodycomp-ingest`（homeclaw-builder）為獨立 change，依賴本 `health-bodycomp/v1` 契約；M1 端到端需兩者皆落地。
- WorkManager / HC / SMB 的 instrumented 測試（`work-testing`、真實 HC、測試 SMB）列為驗收後強化，不阻擋 M1 手動 e2e 驗收。
- 版本號於 Android Studio 用最新穩定版校正。
