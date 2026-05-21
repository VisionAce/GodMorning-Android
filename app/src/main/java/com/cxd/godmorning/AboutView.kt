package com.cxd.godmorning

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutView(
    currentThemeColor: Color, // 直接接收外部傳入的固定顏色，完全防止閃爍
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    Scaffold(
        // 🌟 修正：強制背景套用 Theme 的護眼米色 / 沉靜暗黑，對齊全 App 質感
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("關於", fontWeight = FontWeight.Bold) },
                // 🌟 讓頂部導覽列的底色也跟背景完美交融
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = currentThemeColor // 讓返回按鈕也帶上主題色，細節加分！
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // --- 版本資訊 ---
            Text("版本資訊", style = MaterialTheme.typography.titleSmall, color = currentThemeColor)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Android 系統版本: ${Build.VERSION.RELEASE}")
                    Text("App 版本: 1.0.0")
                }
            }

            // --- 資料來源 ---
            Text("資料來源", style = MaterialTheme.typography.titleSmall, color = currentThemeColor)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ListItem(
                        headlineContent = { Text("部落格") },
                        modifier = Modifier.clickable { uriHandler.openUri("https://blog.udn.com/ymch130/article") }
                    )
                    HorizontalDivider()
                    ListItem(
                        headlineContent = { Text("新北市召會淡水會所") },
                        modifier = Modifier.clickable { uriHandler.openUri("https://churchintamsui.wixsite.com/index/morning-revival") }
                    )
                }
            }

            // --- 聯絡方式 ---
            Text("聯絡方式", style = MaterialTheme.typography.titleSmall, color = currentThemeColor)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    // 電子郵件
                    ListItem(
                        leadingContent = { Icon(Icons.Default.Email, null, tint = currentThemeColor) },
                        headlineContent = { Text("開發者信箱") },
                        supportingContent = { Text("ambitious4728@gmail.com") },
                        modifier = Modifier.clickable {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:ambitious4728@gmail.com")
                                putExtra(Intent.EXTRA_SUBJECT, "App問題回報")
                                putExtra(Intent.EXTRA_TEXT, "請在以下描述您的問題\n\n--- 系統資訊 ---\nDevice: ${Build.MODEL}\nOS: Android ${Build.VERSION.RELEASE}")
                            }
                            context.startActivity(Intent.createChooser(intent, "發送郵件..."))
                        }
                    )
                    HorizontalDivider()

                    // Line 官方
                    ListItem(
                        leadingContent = {
                            Icon(
                                painter = painterResource(id = R.drawable.line_icon),
                                contentDescription = null,
                                tint = Color.Unspecified, // 🌟 這裡保持 Unspecified，就會顯示出我們在第一步改好的標準 LINE 綠色！
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        headlineContent = { Text("Line 官方") },
                        modifier = Modifier.clickable { uriHandler.openUri("https://lin.ee/hqPBXDu") }
                    )
                    HorizontalDivider()

                    // Github
                    ListItem(
                        leadingContent = {
                            Icon(
                                painter = painterResource(id = R.drawable.github_icon),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        headlineContent = { Text("Github 原始碼") },
                        modifier = Modifier.clickable { uriHandler.openUri("https://github.com/VisionAce/ReadFresh") }
                    )
                }
            }
        }
    }
}