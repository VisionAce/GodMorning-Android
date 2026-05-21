package com.cxd.godmorning

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeveloperView(
    reads: List<ReadData_v2>,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember { SettingsManager(context) }
    val database = remember { AppDatabase.getDatabase(context) }

    // 讀取目前的本地版本
    val localVersion by settingsManager.localVersionFlow.collectAsState(initial = 0)

    // 控制顯示資料的狀態 (對應 SwiftUI 的 showdata)
    var showData by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "開發者工具",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // --- Section 1: 版本與數量 ---
        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("本地版本：$localVersion")
                Text("模型資料數：${reads.size}")
            }
        }

        // --- Section 2: 操作按鈕 ---
        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {

                // 刪除按鈕
                Button(
                    onClick = {
                        scope.launch {
                            // 1. 清除資料庫
                            database.readDataDao().deleteAllReadData()
                            // 2. 重置版本號為 0
                            settingsManager.saveLocalVersion(0)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("刪除模型與重置版本", color = MaterialTheme.colorScheme.onError)
                }

                // Read 切換按鈕
                OutlinedButton(
                    onClick = { showData = !showData },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (showData) "隱藏預覽" else "Read (資料預覽)")
                }

                // 預覽內容
                if (showData) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    if (reads.isEmpty()) {
                        Text("No Data", color = MaterialTheme.colorScheme.error)
                    } else {
                        val firstRead = reads[0]
                        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                        val nowString = sdf.format(Date())

                        Text("第一筆標題: ${firstRead.section_name}\n")

                        // 這裡為了防止 outline 或 day_messages 是空的導致 Crash，加上安全判斷
                        val sampleOutline = firstRead.outline.firstOrNull()?.context?.getOrNull(7) ?: "Outline 無法讀取"
                        val sampleMessage = firstRead.day_messages.firstOrNull()?.data?.firstOrNull()?.context?.getOrNull(0) ?: "訊息無法讀取"

                        Text("綱目取樣: $sampleOutline\n")
                        Text("內文取樣: $sampleMessage\n")
                        Text("現在時間： $nowString")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 關閉按鈕
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("關閉選單")
        }
    }
}