package com.cxd.godmorning

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun ReadingCloudSyncView(titleColor: Color) {
    val context = LocalContext.current.applicationContext
    val auth = remember(context) { Identity.getAuthorizationClient(context) }
    val settings by remember(context) { ReadingCloudSync.settings(context) }
        .collectAsState(initial = ReadingCloudSync.Settings())
    val runningPhase by ReadingDriveSync.runningPhase.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var awaitingConsent by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: ApiException) {
                message = when (error.statusCode) {
                    CommonStatusCodes.DEVELOPER_ERROR -> "請確認 Google OAuth 的套件名稱與簽章設定。"
                    CommonStatusCodes.NETWORK_ERROR -> "無法連線，請稍後再試。"
                    else -> "無法完成 Google 授權，請確認裝置已登入 Google 且可使用 Google Play 服務。"
                }
            } catch (error: DriveRequestException) {
                message = if (error.status == 403) "無法存取 Google Drive，請確認 Drive API 已啟用。"
                else "無法連線至 Google Drive，請稍後再試。"
            } catch (_: Exception) {
                message = "操作未完成，請稍後再試。"
            } finally {
                busy = false
            }
        }
    }

    suspend fun connect(result: AuthorizationResult) {
        val token = result.accessToken
        if (token.isNullOrBlank()) {
            message = "請授權存取 Google Drive 專用空間。"
            return
        }
        val account = withContext(Dispatchers.IO) { ReadingDriveClient(token).account() }
        if (!ReadingCloudSync.enable(context, account)) {
            message = "這台裝置已連結其他 Google 帳號，請選擇原本的帳號。"
            return
        }
        ReadingCloudSync.syncNow(context, authorizedToken = token)
    }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        awaitingConsent = false
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            perform { connect(auth.getAuthorizationResultFromIntent(data)) }
        } else {
            message = "已取消 Google Drive 授權。"
        }
    }

    fun authorize() = perform {
        val result = withTimeoutOrNull(30_000) {
            auth.authorize(driveAuthorization(selectAccount = true)).await()
        }
        if (result == null) {
            message = "Google Drive 授權逾時，請再試一次。"
            return@perform
        }
        val intent = result.pendingIntent
        if (result.hasResolution() && intent != null) {
            awaitingConsent = true
            try {
                consent.launch(IntentSenderRequest.Builder(intent).build())
            } catch (error: Exception) {
                awaitingConsent = false
                throw error
            }
        } else {
            connect(result)
        }
    }

    val controlsEnabled = !busy && !awaitingConsent
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Google Drive 備份與同步", style = MaterialTheme.typography.titleSmall, color = titleColor)
        Text("授權後，筆記和畫重點會自動同步到 Google Drive 的 App 專用空間。換機時請授權同一個 Google 帳號。")
        if (settings.owner == null) {
            Text("尚未連結", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(enabled = controlsEnabled, onClick = ::authorize) { Text("連結 Google Drive") }
        } else {
            settings.email?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            ListItem(
                headlineContent = { Text("自動備份與同步") },
                trailingContent = {
                    Switch(checked = settings.enabled, enabled = controlsEnabled, onCheckedChange = { enabled ->
                        if (enabled) authorize() else perform { ReadingCloudSync.disable(context) }
                    })
                }
            )
            if (settings.enabled) {
                Text(runningPhase ?: settings.status ?: "等待網路連線與同步")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = controlsEnabled, onClick = {
                        perform { ReadingCloudSync.syncNow(context) }
                    }) { Text("立即同步") }
                    TextButton(enabled = controlsEnabled, onClick = ::authorize) { Text("重新授權") }
                }
            } else {
                Text("自動同步已關閉", style = MaterialTheme.typography.bodyMedium)
            }
            val lastSync = settings.lastSync?.let { time ->
                val format = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm").withZone(ZoneId.systemDefault())
                format.format(Instant.ofEpochMilli(time))
            } ?: "尚未完成"
            Text("上次同步：$lastSync", style = MaterialTheme.typography.bodySmall)
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
