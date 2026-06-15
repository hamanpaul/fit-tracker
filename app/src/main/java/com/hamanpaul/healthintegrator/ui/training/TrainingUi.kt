package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hamanpaul.healthintegrator.data.ExerciseSeeder
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.db.DatabaseProvider
import com.hamanpaul.healthintegrator.settings.SettingsStore
import com.hamanpaul.healthintegrator.settings.TrainingPrefs
import com.hamanpaul.healthintegrator.smb.SmbFileDropper
import com.hamanpaul.healthintegrator.training.export.GarminStrengthExport
import com.hamanpaul.healthintegrator.training.export.GarminStrengthJson
import com.hamanpaul.healthintegrator.training.export.GarminStrengthPayload
import com.hamanpaul.healthintegrator.training.calc.RestCountdown
import com.hamanpaul.healthintegrator.training.calc.Tonnage
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

private enum class TrainingTab(val label: String) { Library("動作庫"), Session("訓練"), Trends("趨勢") }

/** 把 garmin-strength payload 經 SMB 落檔；成功回 true，未設定/連不上回 false（可重試）。 */
private suspend fun exportGarminStrength(context: Context, payload: GarminStrengthPayload): Boolean = try {
    val smb = SettingsStore(context).load()
    if (smb == null) {
        false
    } else {
        SmbFileDropper(smb).drop(
            "clawed/inbox/garmin-strength",
            "${payload.recordUid}.json",
            GarminStrengthJson.bytes(payload),
        )
        true
    }
} catch (e: Exception) {
    android.util.Log.w("TrainingUi", "garmin-strength export failed", e)
    false
}

@Composable
fun TrainingRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember {
        val db = DatabaseProvider.get(context)
        TrainingRepository(db.exerciseDao(), db.workoutDao())
    }
    val prefs = remember { TrainingPrefs(context) }

    var tab by remember { mutableStateOf(TrainingTab.Library) }
    var unit by remember { mutableStateOf(WeightUnit.KG) }
    var autoCountdown by remember { mutableStateOf(false) }
    var defaultRest by remember { mutableStateOf(90) }
    var selected by remember { mutableStateOf<Exercise?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            ExerciseSeeder(context, DatabaseProvider.get(context).exerciseDao()).seedIfEmpty()
        }
        unit = prefs.weightUnit()
        autoCountdown = prefs.autoRestCountdownEnabled()
        defaultRest = prefs.defaultRestSeconds()
    }

    Scaffold(bottomBar = {
        NavigationBar {
            TrainingTab.entries.forEach { t ->
                NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = {}, label = { Text(t.label) })
            }
        }
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // 單位切換 + 自動倒數切換（#3 / #2 設定）
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeightUnit.entries.forEach { u ->
                    Button(
                        onClick = { scope.launch { prefs.setWeightUnit(u); unit = u } },
                        enabled = unit != u,
                    ) { Text(u.label) }
                }
                Button(onClick = {
                    scope.launch { val v = !autoCountdown; prefs.setAutoRestCountdown(v); autoCountdown = v }
                }) { Text(if (autoCountdown) "自動倒數:開" else "自動倒數:關") }
            }
            when (tab) {
                TrainingTab.Library -> LibraryTab(repo) { selected = it; tab = TrainingTab.Session }
                TrainingTab.Session -> SessionTab(repo, unit, autoCountdown, defaultRest, selected)
                TrainingTab.Trends -> TrendsTab(repo, unit, selected)
            }
        }
    }
}

@Composable
private fun LibraryTab(repo: TrainingRepository, onPick: (Exercise) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Exercise>>(emptyList()) }

    fun runSearch() = scope.launch {
        results = withContext(Dispatchers.IO) { repo.searchExercises(query) }
    }
    LaunchedEffect(Unit) { runSearch() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(query, { query = it; runSearch() }, label = { Text("搜尋動作") }, modifier = Modifier.fillMaxWidth())
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(results) { ex ->
                Button(onClick = { onPick(ex) }, modifier = Modifier.fillMaxWidth()) {
                    Text("${ex.name}  ·  ${ex.primaryMuscles.joinToString().ifEmpty { ex.category ?: "" }}")
                }
            }
        }
    }
}

@Composable
private fun SessionTab(
    repo: TrainingRepository,
    unit: WeightUnit,
    autoCountdown: Boolean,
    defaultRest: Int,
    selected: Exercise?,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var workoutId by remember { mutableStateOf<Long?>(null) }
    var exportStatus by remember { mutableStateOf("") }
    var pendingExport by remember { mutableStateOf<GarminStrengthPayload?>(null) }
    var startedAt by remember { mutableStateOf(0L) }
    var sets by remember { mutableStateOf<List<WorkoutSet>>(emptyList()) }
    var weightText by remember { mutableStateOf("") }
    var repsText by remember { mutableStateOf("") }
    var restText by remember { mutableStateOf("") }
    // 自動倒數狀態（#2）
    var restStartAt by remember { mutableStateOf<Long?>(null) }
    var restTotal by remember { mutableStateOf(0) }
    var remaining by remember { mutableStateOf(0) }

    LaunchedEffect(restStartAt) {
        val start = restStartAt ?: return@LaunchedEffect
        while (true) {
            remaining = RestCountdown.remainingSeconds(start, restTotal, System.currentTimeMillis())
            if (remaining <= 0) break
            delay(500)
        }
    }

    fun refresh(id: Long) = scope.launch { sets = withContext(Dispatchers.IO) { repo.setsFor(id) } }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val id = workoutId
        if (id == null) {
            if (exportStatus.isNotEmpty()) Text(exportStatus)
            if (pendingExport != null) {
                Button(onClick = {
                    scope.launch {
                        val ok = exportGarminStrength(context, pendingExport!!)
                        exportStatus = if (ok) "已匯出待 Garmin 校正" else "待匯出（設定/連上 SMB 後可重新匯出）"
                        if (ok) pendingExport = null
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("重新匯出待校正") }
            }
            Button(onClick = {
                scope.launch {
                    val now = System.currentTimeMillis()
                    val newId = withContext(Dispatchers.IO) { repo.startWorkout(now) }
                    workoutId = newId; startedAt = now; sets = emptyList(); exportStatus = ""
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("開始 workout") }
        } else {
            Text("進行中 workout #$id ·單位 ${unit.label}")
            Text("選中動作：${selected?.name ?: "（去動作庫選一個）"}")
            if (restStartAt != null && remaining > 0) Text("休息中：${remaining}s")
            OutlinedTextField(weightText, { weightText = it }, label = { Text("重量(${unit.label})") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(repsText, { repsText = it }, label = { Text("次數") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(restText, { restText = it }, label = { Text("休息秒數(可空)") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val ex = selected ?: return@Button
                    val w = weightText.toDoubleOrNull() ?: return@Button
                    val reps = repsText.toIntOrNull() ?: return@Button
                    val rest = restText.toIntOrNull()
                    scope.launch {
                        val set = WorkoutSet(
                            exerciseId = ex.id,
                            setIndex = sets.count { it.exerciseId == ex.id } + 1,
                            weightKg = unit.toKg(w),
                            reps = reps,
                            restSeconds = rest,
                            completedAt = System.currentTimeMillis(),
                        )
                        withContext(Dispatchers.IO) { repo.addSet(id, set) }
                        weightText = ""; repsText = ""; restText = ""
                        refresh(id)
                        if (autoCountdown) { // #2：開啟時記完一組起倒數
                            restTotal = rest ?: defaultRest
                            restStartAt = System.currentTimeMillis()
                        }
                    }
                }) { Text("加組") }
                Button(onClick = {
                    scope.launch {
                        val finishedAt = System.currentTimeMillis()
                        withContext(Dispatchers.IO) { repo.finishWorkout(id, startedAt, finishedAt) }
                        // M3：結束自動匯出 garmin-strength（供下游 garmin-corrector 校正 Garmin）
                        val exportSets = withContext(Dispatchers.IO) { repo.setsFor(id) }
                        val payload = if (exportSets.isNotEmpty())
                            GarminStrengthExport.build(id, startedAt, finishedAt, exportSets) else null
                        workoutId = null; sets = emptyList(); restStartAt = null // 立即回首頁，不等 SMB
                        if (payload != null) {
                            val ok = exportGarminStrength(context, payload)
                            exportStatus = if (ok) "已匯出待 Garmin 校正" else "待匯出（設定/連上 SMB 後可重新匯出）"
                            pendingExport = if (ok) null else payload
                        }
                    }
                }) { Text("結束") }
            }
            Text("本次 tonnage：${Tonnage.session(sets)} kg")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(sets) { s ->
                    Text("· ${s.exerciseId}  ${unit.displayFromKg(s.weightKg)}${unit.label} × ${s.reps}" + (s.restSeconds?.let { "  休息${it}s" } ?: ""))
                }
            }
        }
    }
}

@Composable
private fun TrendsTab(repo: TrainingRepository, unit: WeightUnit, selected: Exercise?) {
    var sessions by remember { mutableStateOf<List<Pair<Long, Double>>>(emptyList()) }
    var exerciseSummary by remember { mutableStateOf("（在動作庫選一個動作看 PR）") }

    LaunchedEffect(Unit) {
        sessions = withContext(Dispatchers.IO) { repo.recentSessionTonnages() }
    }
    LaunchedEffect(selected) {
        val ex = selected ?: return@LaunchedEffect
        val pr = withContext(Dispatchers.IO) { repo.exercisePr(ex.id) }
        val n = withContext(Dispatchers.IO) { repo.exerciseHistory(ex.id).size }
        exerciseSummary = "${ex.name}：PR 最大 ${unit.displayFromKg(pr.maxWeightKg)}${unit.label}" +
            " / est-1RM ${unit.displayFromKg(pr.maxOneRmKg)}${unit.label}（歷史 $n 組）"
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("各次訓練量（tonnage）：")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(sessions) { (startedAt, tonnage) ->
                val date = Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                Text("· $date　${tonnage} kg")
            }
        }
        Text(exerciseSummary)
    }
}
