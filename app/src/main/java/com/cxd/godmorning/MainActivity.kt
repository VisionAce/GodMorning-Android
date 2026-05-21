package com.cxd.godmorning

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cxd.godmorning.ui.theme.FirebaseGetDataTheme

class MainActivity : ComponentActivity() {

    // 🌟 1. 宣告獨立出去的強制更新管理器
    private lateinit var forceUpdateManager: ForceUpdateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 🌟 2. 初始化管理器並執行更新檢查
        forceUpdateManager = ForceUpdateManager(this)
        forceUpdateManager.checkForUpdate()

        setContent {
            val context = LocalContext.current
            val settingsManager = remember { SettingsManager(context) }

            var selectedTab by rememberSaveable { mutableStateOf(AppTab.ThisWeek) }
            val activateDarkMode by settingsManager.activateDarkModeFlow.collectAsState(initial = false)
            val fontSize by settingsManager.fontSizeFlow.collectAsState(initial = 18.0)
            val lineSpacing by settingsManager.lineSpacingSizeFlow.collectAsState(initial = 8.0)

            val themeColorHex by settingsManager.colorKeyFlow.collectAsState(initial = "#8B5A2B")
            val currentThemeColor = remember(themeColorHex) {
                ColorUtils.parseHexColor(themeColorHex)
            }

            Crossfade(
                targetState = activateDarkMode,
                animationSpec = tween(durationMillis = 500)
            ) { isDark ->
                FirebaseGetDataTheme(darkTheme = isDark) {
                    MainScreen(
                        selectedTab = selectedTab,
                        currentThemeColor = currentThemeColor,
                        themeColorHex = themeColorHex,
                        activateDarkMode = activateDarkMode,
                        settingsManager = settingsManager,
                        fontSize = fontSize,
                        lineSpacing = lineSpacing,
                        onTabSelected = { selectedTab = it }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 🌟 3. 將 onResume 的防繞過機制交給管理器處理
        if (::forceUpdateManager.isInitialized) {
            forceUpdateManager.onResume()
        }
    }
}

@Composable
fun MainScreen(
    selectedTab: AppTab,
    currentThemeColor: Color,
    themeColorHex: String,
    activateDarkMode: Boolean,
    settingsManager: SettingsManager,
    fontSize: Double,
    lineSpacing: Double,
    onTabSelected: (AppTab) -> Unit,
    viewModel: ReadViewModel = viewModel()
) {
    val reads by viewModel.allReads.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    var pastTrainNamePicker by rememberSaveable { mutableStateOf("全部") }
    var pastYearPicker by rememberSaveable { mutableStateOf("全部") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                AppTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { onTabSelected(tab) },
                        label = {
                            Text(
                                text = tab.title,
                                color = if (isSelected) currentThemeColor else Color.Gray
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = if (isSelected) currentThemeColor else Color.Gray
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = currentThemeColor.copy(alpha = 0.1f),
                            selectedIconColor = currentThemeColor,
                            selectedTextColor = currentThemeColor,
                            unselectedIconColor = Color.Gray,
                            unselectedTextColor = Color.Gray
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            if (isLoading) {
                LoadingView(color = currentThemeColor)
            } else if (reads.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "沒有資料\n\n1.請開啟網路後點擊下方按鈕更新\n2.重啟App\n3.若還沒有資料請耐心等待更新，謝謝～",
                        textAlign = TextAlign.Left,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.Gray
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = { viewModel.refreshData() },
                        colors = ButtonDefaults.buttonColors(containerColor = currentThemeColor)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "重新連線",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "重新連線")
                    }
                }
            } else {
                when (selectedTab) {
                    AppTab.ThisWeek -> {
                        MessageView(
                            reads = reads,
                            currentThemeColor = currentThemeColor,
                            fontSize = fontSize,
                            lineSpacing = lineSpacing,
                            isSyncing = isSyncing
                        )
                    }
                    AppTab.PastWeek -> {
                        PastMessageView(
                            reads = reads,
                            currentThemeColor = currentThemeColor,
                            fontSize = fontSize,
                            lineSpacing = lineSpacing,
                            trainNamePicker = pastTrainNamePicker,
                            yearPicker = pastYearPicker,
                            onTrainNameChange = { pastTrainNamePicker = it },
                            onYearChange = { pastYearPicker = it }
                        )
                    }
                    AppTab.Setting -> {
                        SettingView(
                            reads = reads,
                            currentThemeColor = currentThemeColor,
                            themeColorHex = themeColorHex,
                            activateDarkMode = activateDarkMode,
                            settingsManager = settingsManager
                        )
                    }
                }
            }
        }
    }
}