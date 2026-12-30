package com.cxd.godmorning

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ReadingBackupView(titleColor: Color) {
    val context = LocalContext.current
    val database = remember(context) { AppDatabase.getDatabase(context) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by rememberSaveable { mutableStateOf<String?>(null) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                val backup = ReadingBackup.snapshot(database)
                withContext(Dispatchers.IO) {
                    val bytes = backup.encode()
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                }
                result = "已匯出筆記與畫重點。"
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                result = "無法匯出備份，請確認儲存空間與檔案位置。"
            } finally {
                busy = false
            }
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                val backup = withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openInputStream(uri)).use { ReadingBackup.decode(it) }
                }
                val changes = backup.mergeInto(database)
                if (changes > 0) ReadingCloudSync.requestAutomaticSync(context)
                result = "已還原備份，新增或更新 $changes 筆。"
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                result = "無法還原，請選擇 64 MB 以內的 ReadFresh 筆記備份。"
            } finally {
                busy = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("檔案備份與還原", style = MaterialTheme.typography.titleSmall, color = titleColor)
        Text("可匯入或匯出App的筆記與畫重點的檔案。還原時會保留較新的資料。")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !busy, onClick = { export.launch("ReadFreshAnnotations.json") }) { Text("匯出備份") }
            OutlinedButton(enabled = !busy, onClick = { restore.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
                Text("還原備份")
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        result?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
