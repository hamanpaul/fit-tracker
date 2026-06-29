# MoHot Training-List Redesign — Stage P2 (Calendar home + create-on-day) Plan

> REQUIRED SUB-SKILL: superpowers:subagent-driven-development. Steps use `- [ ]`.

**Goal:** Replace the flat session-list home with a MoHot-style month calendar; tapping a day opens a day-view; an empty/any day's "+" creates a workout (subject + color + that date) which lands in the existing SessionDetail. Builds on P1's `scheduledDate`/`colorLabel`/`subject` columns + `repo.createWorkout`.

**Architecture:** Compose, no ViewModel/no nav lib — all in `TrainingRoot` via `remember`/`mutableStateOf` (existing pattern). Calendar grid + workout→day mapping are PURE Kotlin (JVM-tested); the 3 new composables are build + emulator-screenshot verified.

## Global Constraints
- compileSdk 36 / minSdk 26 / targetSdk 34 unchanged. Before gradle: `source ~/android-dev/env.sh && cd /home/paul_chen/prj_pri/health-integrator`.
- JVM test: `./gradlew :app:testDebugUnitTest`. Instrumented: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=<FQCN>` (emulator `emulator-5554` is booted). `--tests` is NOT supported for connectedDebugAndroidTest — use the `-P...class=` form.
- JVM tests: plain class, `org.junit.Test`, `org.junit.Assert.assertEquals`. Instrumented: `@RunWith(AndroidJUnit4::class)`, in-memory Room `allowMainThreadQueries()`.
- Calendar is **Sunday-first** (matches MoHot). Existing UI color accent `Orange = Color(0xFFFF9800)`.
- Branch `feature/mohot-training-list-p2`, never `main`. Update `CHANGELOG.md [Unreleased]`.
- Do NOT change the `Fatigue` enum, KCAL, the set-logging UI, or `ExercisePicker` — those are P3.

---

### Task P2.1: Pure calendar logic + domain/mapper extension

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/model/WorkoutColor.kt`
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/calendar/CalendarWorkout.kt`
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/calendar/CalendarMapping.kt`
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/training/calendar/CalendarMonth.kt`
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/training/model/Workout.kt` (add 3 nullable fields)
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/data/TrainingRepository.kt` (extend `toWorkoutDomain` mapper)
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/calendar/CalendarMonthTest.kt`
- Test: `app/src/test/java/com/hamanpaul/healthintegrator/training/calendar/CalendarMappingTest.kt`
- Test: `app/src/androidTest/java/com/hamanpaul/healthintegrator/data/CreateWorkoutFieldsTest.kt`

**Interfaces (Produces):**
- `enum class WorkoutColor(val key: String) { YELLOW, PINK, RED, GREEN, TEAL, INDIGO; companion object { val DEFAULT = YELLOW; fun fromKey(key: String?): WorkoutColor } }`
- `data class CalendarWorkout(val id: Long, val date: LocalDate, val subject: String, val color: WorkoutColor)`
- `object CalendarMonth { fun weeks(month: YearMonth): List<List<LocalDate?>>; fun entriesByDate(workouts: List<CalendarWorkout>): Map<LocalDate, List<CalendarWorkout>> }`
- `object CalendarMapping { fun toCalendarWorkouts(workouts: List<Workout>, zone: ZoneId): List<CalendarWorkout> }`
- `Workout` gains `subject: String? = null`, `colorLabel: String? = null`, `scheduledDate: String? = null`.

- [ ] **Step 1: Write failing JVM tests**

`CalendarMonthTest.kt`:
```kotlin
package com.hamanpaul.healthintegrator.training.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalendarMonthTest {
    @Test fun june_2026_is_sunday_first_padded_5_weeks() {
        // June 1 2026 is a Monday (verified against MoHot calendar).
        val w = CalendarMonth.weeks(YearMonth.of(2026, 6))
        assertEquals(5, w.size)
        assertNull(w[0][0])                                    // Sunday slot before Jun 1 is padding
        assertEquals(LocalDate.of(2026, 6, 1), w[0][1])        // Monday = Jun 1
        assertEquals(LocalDate.of(2026, 6, 6), w[0][6])        // Saturday = Jun 6
        assertEquals(LocalDate.of(2026, 6, 28), w[4][0])       // last week Sunday = Jun 28
        assertEquals(LocalDate.of(2026, 6, 30), w[4][2])       // Jun 30 = Tuesday
        assertNull(w[4][3])                                    // trailing padding
        assertEquals(7, w[0].size)
    }

    @Test fun entries_group_by_date() {
        val a = CalendarWorkout(1, LocalDate.of(2026, 6, 13), "腿", WorkoutColor.YELLOW)
        val b = CalendarWorkout(2, LocalDate.of(2026, 6, 13), "胸", WorkoutColor.GREEN)
        val c = CalendarWorkout(3, LocalDate.of(2026, 6, 14), "背", WorkoutColor.RED)
        val m = CalendarMonth.entriesByDate(listOf(a, b, c))
        assertEquals(2, m[LocalDate.of(2026, 6, 13)]!!.size)
        assertEquals(1, m[LocalDate.of(2026, 6, 14)]!!.size)
    }
}
```

`CalendarMappingTest.kt`:
```kotlin
package com.hamanpaul.healthintegrator.training.calendar

import com.hamanpaul.healthintegrator.training.model.Workout
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CalendarMappingTest {
    private val utc = ZoneOffset.UTC

    @Test fun uses_scheduledDate_when_present() {
        val w = Workout(id = 1, startedAt = 0, scheduledDate = "2026-06-13", subject = "腿日", colorLabel = "GREEN")
        val cw = CalendarMapping.toCalendarWorkouts(listOf(w), utc).single()
        assertEquals(LocalDate.of(2026, 6, 13), cw.date)
        assertEquals("腿日", cw.subject)
        assertEquals(WorkoutColor.GREEN, cw.color)
    }

    @Test fun derives_date_from_startedAt_when_no_scheduledDate() {
        // 2026-06-15T00:00:00Z = 1781568000000 ms
        val w = Workout(id = 2, startedAt = 1781568000000L, scheduledDate = null, subject = null, name = "胸")
        val cw = CalendarMapping.toCalendarWorkouts(listOf(w), utc).single()
        assertEquals(LocalDate.of(2026, 6, 15), cw.date)
        assertEquals("胸", cw.subject)              // falls back to name
        assertEquals(WorkoutColor.YELLOW, cw.color) // null colorLabel -> default
    }

    @Test fun unnamed_when_no_subject_or_name() {
        val w = Workout(id = 3, startedAt = 0, scheduledDate = "2026-06-01", subject = null, name = null)
        assertEquals("(未命名)", CalendarMapping.toCalendarWorkouts(listOf(w), utc).single().subject)
    }
}
```

- [ ] **Step 2: Run JVM tests, confirm FAIL** — `./gradlew :app:testDebugUnitTest --tests "com.hamanpaul.healthintegrator.training.calendar.*"` → FAIL (unresolved).

- [ ] **Step 3: Implement** (verbatim)

`WorkoutColor.kt`:
```kotlin
package com.hamanpaul.healthintegrator.training.model

enum class WorkoutColor(val key: String) {
    YELLOW("YELLOW"), PINK("PINK"), RED("RED"), GREEN("GREEN"), TEAL("TEAL"), INDIGO("INDIGO");

    companion object {
        val DEFAULT = YELLOW
        fun fromKey(key: String?): WorkoutColor = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
```

`CalendarWorkout.kt`:
```kotlin
package com.hamanpaul.healthintegrator.training.calendar

import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import java.time.LocalDate

data class CalendarWorkout(
    val id: Long,
    val date: LocalDate,
    val subject: String,
    val color: WorkoutColor,
)
```

`CalendarMonth.kt`:
```kotlin
package com.hamanpaul.healthintegrator.training.calendar

import java.time.LocalDate
import java.time.YearMonth

/** Sunday-first month grid; null cells = padding outside the month. */
object CalendarMonth {
    fun weeks(month: YearMonth): List<List<LocalDate?>> {
        val leadPad = month.atDay(1).dayOfWeek.value % 7 // MON=1..SUN=7 -> SUN=0..SAT=6
        val cells = ArrayList<LocalDate?>()
        repeat(leadPad) { cells.add(null) }
        for (d in 1..month.lengthOfMonth()) cells.add(month.atDay(d))
        while (cells.size % 7 != 0) cells.add(null)
        return cells.chunked(7)
    }

    fun entriesByDate(workouts: List<CalendarWorkout>): Map<LocalDate, List<CalendarWorkout>> =
        workouts.groupBy { it.date }
}
```

`CalendarMapping.kt`:
```kotlin
package com.hamanpaul.healthintegrator.training.calendar

import com.hamanpaul.healthintegrator.training.model.Workout
import com.hamanpaul.healthintegrator.training.model.WorkoutColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object CalendarMapping {
    fun toCalendarWorkouts(workouts: List<Workout>, zone: ZoneId): List<CalendarWorkout> =
        workouts.map { w ->
            val date = w.scheduledDate?.takeIf { it.isNotBlank() }
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: Instant.ofEpochMilli(w.startedAt).atZone(zone).toLocalDate()
            CalendarWorkout(
                id = w.id,
                date = date,
                subject = w.subject?.takeIf { it.isNotBlank() }
                    ?: w.name?.takeIf { it.isNotBlank() } ?: "(未命名)",
                color = WorkoutColor.fromKey(w.colorLabel),
            )
        }
}
```

`Workout.kt` — add the three fields (keep existing ones + order):
```kotlin
data class Workout(
    val id: Long = 0,
    val name: String? = null,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val note: String? = null,
    val sets: List<WorkoutSet> = emptyList(),
    val subject: String? = null,
    val colorLabel: String? = null,
    val scheduledDate: String? = null,
)
```

`TrainingRepository.toWorkoutDomain()` — extend the existing private mapper to also copy `subject = subject, colorLabel = colorLabel, scheduledDate = scheduledDate` from the `WorkoutEntity` (the entity already has these from P1). Leave all other mapping unchanged.

- [ ] **Step 4: Run JVM tests, confirm PASS.**

- [ ] **Step 5: Instrumented mapper test** — `CreateWorkoutFieldsTest.kt`:
```kotlin
package com.hamanpaul.healthintegrator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CreateWorkoutFieldsTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TrainingRepository
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
    }

    @After fun close() = db.close()

    @Test fun createWorkout_fields_survive_to_domain() {
        repo.createWorkout(startedAt = 1000, scheduledDate = "2026-06-13", subject = "腿日", colorLabel = "GREEN")
        val w = repo.recentWorkouts().single()
        assertEquals("2026-06-13", w.scheduledDate)
        assertEquals("腿日", w.subject)
        assertEquals("GREEN", w.colorLabel)
    }
}
```
Run `-Pandroid.testInstrumentationRunnerArguments.class=com.hamanpaul.healthintegrator.data.CreateWorkoutFieldsTest` → PASS.

- [ ] **Step 6: Commit** — `feat(training): pure calendar logic + Workout calendar fields (P2)`.

---

### Task P2.2: `CalendarHome` + `DayView` composables

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/components/WorkoutColorUi.kt`
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/CalendarHome.kt`
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/DayView.kt`

**Interfaces (Produces):**
- `object WorkoutColorUi { fun color(c: WorkoutColor): androidx.compose.ui.graphics.Color }` — map: YELLOW `0xFFFFC107`, PINK `0xFFEC407A`, RED `0xFFE53935`, GREEN `0xFF66BB6A`, TEAL `0xFF26A69A`, INDIGO `0xFF3F51B5`.
- `@Composable fun CalendarHome(repo: TrainingRepository, month: java.time.YearMonth, onPrevMonth: () -> Unit, onNextMonth: () -> Unit, onDay: (java.time.LocalDate) -> Unit)`
- `@Composable fun DayView(repo: TrainingRepository, date: java.time.LocalDate, onCreate: (java.time.LocalDate) -> Unit, onOpen: (Long) -> Unit)`

**Spec — CalendarHome:**
- `LaunchedEffect(month)`: `val cw = CalendarMapping.toCalendarWorkouts(repo.recentWorkouts(), java.time.ZoneId.systemDefault()); entries = CalendarMonth.entriesByDate(cw)` into a remembered `Map<LocalDate, List<CalendarWorkout>>` state. (repo calls on `Dispatchers.IO` inside `rememberCoroutineScope().launch` or a `LaunchedEffect` with `withContext(Dispatchers.IO)`.)
- Layout (Column, padding 12.dp): (1) month nav `Row` centered: `TextButton("<", onPrevMonth)` + `Text("%04d/%02d".format(month.year, month.monthValue), titleLarge)` + `TextButton(">", onNextMonth)`. (2) weekday header `Row`: `listOf("日","一","二","三","四","五","六")` each `Text(weight 1f, textAlign Center, color gray)`. (3) for each `week` in `CalendarMonth.weeks(month)`: a `Row(fillMaxWidth)`; for each `date: LocalDate?` a `Box(Modifier.weight(1f).aspectRatio(0.85f).clickable(enabled = date != null){ date?.let(onDay) }.padding(2.dp))`. If `date != null`: a `Column` with `Text("${date.dayOfMonth}", small)` then, for each entry in `entries[date].orEmpty().take(3)`, a colored bar `Box(Modifier.fillMaxWidth().height(5.dp).padding(top 2.dp).background(WorkoutColorUi.color(entry.color), RoundedCornerShape(2.dp)))`.
- Mirror existing Compose imports/idioms from `HomeScreen.kt`/`NewSessionScreen.kt`.

**Spec — DayView:**
- `LaunchedEffect(date)`: load `repo.recentWorkouts()` (IO), map via `CalendarMapping.toCalendarWorkouts(.., systemDefault())`, filter `it.date == date`, into a remembered `List<CalendarWorkout>`.
- `Scaffold(floatingActionButton = { FloatingActionButton(onClick = { onCreate(date) }) { Text("＋") } })`. Body Column: `Text(date.toString(), titleLarge)`. If list empty: centered `Text("這天還沒有訓練，按 ＋ 新增")`. Else `LazyColumn` of `items(list)`: each a clickable (`onOpen(it.id)`) `Row` with a leading colored dot `Box(8.dp, background WorkoutColorUi.color)` + `Text(it.subject)`.

**Steps:**
- [ ] Create `WorkoutColorUi.kt` with the 6-color map.
- [ ] Create `CalendarHome.kt` per spec.
- [ ] Create `DayView.kt` per spec.
- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL. (These composables aren't wired into nav yet — P2.3 wires them; assembleDebug only needs them to compile. They may show an "unused" warning — acceptable.)
- [ ] Commit — `feat(training-ui): CalendarHome + DayView composables (P2)`.

---

### Task P2.3: Wire nav — Calendar start, Day, Create; emulator verify

**Files:**
- Create: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/CreateWorkout.kt`
- Modify: `app/src/main/java/com/hamanpaul/healthintegrator/ui/training/TrainingRoot.kt`

**Interfaces (Produces):**
- `@Composable fun CreateWorkout(date: java.time.LocalDate, onCreate: (subject: String, color: WorkoutColor, date: java.time.LocalDate) -> Unit)`

**Spec — CreateWorkout:**
- State: `var subject by remember { mutableStateOf("") }`, `var color by remember { mutableStateOf(WorkoutColor.DEFAULT) }`.
- Column(padding 16.dp): `OutlinedTextField(subject, label = { Text("名稱 (例: 腿/Squat)") })`; `Text("顏色")` + a `Row` of the 6 `WorkoutColor.entries` as tappable swatches (`Box(28.dp, background WorkoutColorUi.color(it), border if selected).clickable { color = it }`); `Text("日期：$date")`; `Button(onClick = { onCreate(subject.ifBlank { date.toString() }, color, date) }) { Text("建立") }`.

**Spec — TrainingRoot edits** (current structure: `private sealed interface Screen { Home, New, Detail, Picker, History(exercise), Settings }`, start `Home`, state vars `screen`, `workoutId`, `startedAt`, `finishedAt`, `sessionName`, `sessionExercises`, `editable`; `onOpen(id)` loads a workout into Detail; `New` does `repo.startWorkout`):
- [ ] Replace `Home` and `New` in the `Screen` sealed interface with: `data object Calendar : Screen`, `data class Day(val date: java.time.LocalDate) : Screen`, `data class Create(val date: java.time.LocalDate) : Screen`. Keep `Detail`, `Picker`, `History`, `Settings`.
- [ ] Add state `var month by remember { mutableStateOf(java.time.YearMonth.now()) }`. Change start `screen` to `Screen.Calendar`.
- [ ] In the `when (screen)` body:
  - `Calendar ->` `CalendarHome(repo, month, onPrevMonth = { month = month.minusMonths(1) }, onNextMonth = { month = month.plusMonths(1) }, onDay = { d -> screen = Screen.Day(d) })`.
  - `is Day ->` `DayView(repo, s.date, onCreate = { d -> screen = Screen.Create(d) }, onOpen = { id -> /* reuse existing onOpen load coroutine, then screen = Detail */ })`. Extract the existing `onOpen(id)` load logic (workoutById + setsFor + exercisesByIds → set session vars → Detail) into a local `fun openWorkout(id: Long)` so both Day and any other caller use it.
  - `is Create ->` `CreateWorkout(s.date) { subject, color, date -> scope.launch { val id = withContext(Dispatchers.IO) { repo.createWorkout(System.currentTimeMillis(), date.toString(), subject, color.key) }; workoutId = id; startedAt = System.currentTimeMillis(); finishedAt = null; sessionName = subject; sessionExercises = emptyList(); editable = true; screen = Screen.Detail } }`.
  - Keep `Detail`/`Picker`/`is History`/`Settings` exactly as before.
- [ ] Top bar back button (`screen !is Screen.Calendar` shows `←`): targets — `Day -> Calendar`; `Create -> Day(that date)` (or Calendar); `Detail -> Calendar`; `Picker/History -> Detail`; `Settings -> Detail if workoutId != null else Calendar`. Title: `Calendar -> "重訓"`, else `sessionName.ifEmpty { "重訓" }`.
- [ ] `Detail`'s `onFinish` should set `screen = Screen.Calendar` (was `Home`).
- [ ] Remove now-unused imports/refs to the deleted `HomeScreen`/`NewSessionScreen` from TrainingRoot (the files may remain on disk unused — do NOT delete them in P2 to keep the diff focused; just stop referencing them).

**Verify (emulator):**
- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL.
- [ ] `adb install -r app/build/outputs/apk/debug/app-debug.apk`; launch `com.hamanpaul.healthintegrator/.MainActivity`; tap the 重訓 top tab.
- [ ] Capture screenshots to `/tmp/sdd-mohot/p2-calendar.png` (calendar home), then tap an empty day → `/tmp/sdd-mohot/p2-day.png`, then tap ＋ → `/tmp/sdd-mohot/p2-create.png`, fill subject + pick a color + 建立 → `/tmp/sdd-mohot/p2-detail.png` (lands in SessionDetail). Resize each with `ffmpeg -y -i X.png -vf scale=800:-1 X-s.png` and READ the `-s.png` to confirm: calendar grid renders with weekday header + day numbers; empty day shows the empty-state + FAB; create form shows subject + color swatches + 建立; after 建立 you land in the existing SessionDetail with the entered name. Report what each screenshot shows.
- [ ] Commit — `feat(training-ui): calendar-first navigation + CreateWorkout, wire P2 (P2)`.

---

### Task P2.4: CHANGELOG + openspec change (P2)

- [ ] Add `CHANGELOG.md [Unreleased] > Added` entry for P2 (calendar home, day view, create-on-day, calendar-first nav, WorkoutColor).
- [ ] Create openspec change `2026-06-29-redesign-training-list-calendar` (proposal + tasks all `[x]` + `training-core` spec delta: ADDED calendar-home/day-view/create-on-day requirements). `openspec validate --strict`.
- [ ] Commit — `docs(openspec): redesign-training-list P2 calendar change + changelog`.

---

## Self-Review
- Spec coverage: calendar home ✓ (P2.2), day view + empty-state + create-on-day ✓ (P2.2/P2.3), create form subject+color+date ✓ (P2.3), calendar-first nav replacing Home/New ✓ (P2.3), pure grid + day mapping ✓ (P2.1, JVM-tested), color palette ✓ (WorkoutColor + WorkoutColorUi). KCAL/RPE/picker/set-logging correctly deferred to P3.
- Types: `WorkoutColor`/`CalendarWorkout`/`CalendarMonth.weeks`/`entriesByDate`/`CalendarMapping.toCalendarWorkouts` consistent across P2.1→P2.2→P2.3; `CreateWorkout` onCreate signature matches the TrainingRoot caller; `repo.createWorkout` signature matches P1.
- June-2026 Sunday-first assertion cross-checked against the captured MoHot calendar (01 under Monday, 5 rows, 28 under Sunday).
