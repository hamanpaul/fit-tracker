package com.hamanpaul.healthintegrator.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import com.hamanpaul.healthintegrator.health.HealthConnectBodyCompReader
import com.hamanpaul.healthintegrator.health.HealthPermissions
import com.hamanpaul.healthintegrator.settings.SettingsStore
import com.hamanpaul.healthintegrator.settings.SmbSettings
import com.hamanpaul.healthintegrator.settings.isComplete
import com.hamanpaul.healthintegrator.sync.DailySyncScheduler
import com.hamanpaul.healthintegrator.sync.DataStoreLastSyncStore
import com.hamanpaul.healthintegrator.sync.evaluateSyncTrigger
import com.hamanpaul.healthintegrator.sync.getToastMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.ZoneId

private enum class Screen { Status, Settings }

@Composable
fun AppRoot() {
    val context = LocalContext.current
    var screen by remember { mutableStateOf(Screen.Status) }

    BackHandler(enabled = screen == Screen.Settings) {
        screen = Screen.Status
    }
    var granted by remember { mutableStateOf(false) }

    val available = remember {
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    }
    val client = remember(available) {
        if (available) HealthConnectClient.getOrCreate(context) else null
    }

    val permLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { grantedSet -> granted = grantedSet.containsAll(HealthPermissions.READ) }

    LaunchedEffect(client) {
        granted = client?.permissionController?.getGrantedPermissions()
            ?.containsAll(HealthPermissions.READ) ?: false
        if (SettingsStore(context).load() != null) {
            DailySyncScheduler(context).scheduleNext()
        }
    }

    if (!available) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Text(HealthPermissions.getUnavailableText())
        }
        return
    }

    when (screen) {
        Screen.Settings -> SettingsScreen(onDone = { screen = Screen.Status })
        Screen.Status -> StatusScreen(
            client = client,
            granted = granted,
            onRequestPermissions = { permLauncher.launch(HealthPermissions.READ) },
            onOpenSettings = { screen = Screen.Settings },
        )
    }
}

@Composable
private fun StatusScreen(
    client: HealthConnectClient?,
    granted: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onReportBug: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var latest by remember { mutableStateOf("—") }
    var lastSync by remember { mutableStateOf("—") }

    LaunchedEffect(Unit) {
        lastSync = DataStoreLastSyncStore(context).lastSyncedDate()?.toString() ?: "（尚未同步）"
    }

    LaunchedEffect(granted, client) {
        if (granted && client != null) {
            val r = HealthConnectBodyCompReader(client, ZoneId.systemDefault()).latest()
            latest = if (r == null) "（無讀數）"
            else "體重 ${r.weightKg ?: "—"} kg ・ 體脂 ${r.bodyFatPercent ?: "—"} % ・ @${r.localDate}"
        }
    }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("health-integrator")
        Text(HealthPermissions.getPermissionStatusText(granted))
        Text("最近讀數：$latest")
        Text("上次成功同步日期：$lastSync")
        if (!granted) {
            Button(onClick = onRequestPermissions, modifier = Modifier.fillMaxWidth()) {
                Text(HealthPermissions.getGrantButtonText())
            }
        }
        Button(
            onClick = {
                scope.launch {
                    val res = evaluateSyncTrigger(
                        loadSettings = { SettingsStore(context).load() },
                        onSyncNow = { DailySyncScheduler(context).syncNow() },
                    )
                    Toast.makeText(context, res.getToastMessage(), Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("重新同步")
        }
        Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
            Text("SMB 設定")
        }
        Button(
            onClick = {
                if (onReportBug != null) {
                    onReportBug()
                } else {
                    scope.launch {
                        val smbSettings = SettingsStore(context).load()
                        val info = BugReportInfo(
                            version = APP_VERSION,
                            smbStatus = formatSmbStatus(smbSettings),
                            lastSync = lastSync,
                            permissionStatus = formatPermissionStatus(granted),
                        )
                        val url = buildGitHubIssueUrl(info = info)
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            Toast.makeText(context, "無法開啟 GitHub Issue 頁面", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("問題回報")
        }
    }
}

@Composable
private fun SettingsScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { SettingsStore(context) }
    val scheduler = remember(context) { DailySyncScheduler(context) }
    var host by remember { mutableStateOf("192.168.10.10") }
    var share by remember { mutableStateOf("1T-CLAW") }
    var dir by remember { mutableStateOf("clawed/inbox/health-bodycomp") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showResetConfirmation by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        store.load()?.let {
            host = it.host; share = it.share; dir = it.dropDir; user = it.user; password = it.password
        }
    }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(host, { host = it }, label = { Text("SMB host") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(share, { share = it }, label = { Text("Share") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(dir, { dir = it }, label = { Text("Drop dir") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(user, { user = it }, label = { Text("User") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            password, { password = it }, label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                scope.launch {
                    try {
                        val settings = SmbSettings(
                            host = host,
                            share = share,
                            dropDir = dir,
                            user = user,
                            password = password,
                        )
                        if (!settings.isComplete()) {
                            feedback = "儲存失敗，請稍後再試"
                            return@launch
                        }
                        store.save(settings)
                        scheduler.scheduleNext()
                        onDone()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        feedback = "儲存失敗，請稍後再試"
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("儲存") }
        Button(
            onClick = { showResetConfirmation = true },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("重設 SMB") }
        feedback?.let { Text(it) }
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("返回") }
    }

    if (showResetConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!resetting) showResetConfirmation = false },
            title = { Text("重設 SMB 設定？") },
            text = { Text("這會清除本機 SMB 設定並取消後續同步；已開始的遠端寫入不會被召回。") },
            confirmButton = {
                TextButton(
                    enabled = !resetting,
                    onClick = {
                        if (!resetting) {
                            resetting = true
                            scope.launch {
                                try {
                                    store.clear()
                                    scheduler.cancelAll()
                                    host = ""
                                    share = ""
                                    dir = ""
                                    user = ""
                                    password = ""
                                    feedback = "SMB 設定已重設"
                                    showResetConfirmation = false
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    feedback = "重設失敗，請稍後再試"
                                } finally {
                                    resetting = false
                                }
                            }
                        }
                    },
                ) { Text("確認重設") }
            },
            dismissButton = {
                TextButton(
                    enabled = !resetting,
                    onClick = { showResetConfirmation = false },
                ) { Text("取消") }
            },
        )
    }
}
