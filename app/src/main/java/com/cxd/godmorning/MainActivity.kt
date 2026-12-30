package com.cxd.godmorning

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cxd.godmorning.ui.theme.FirebaseGetDataTheme
import kotlinx.coroutines.delay
import java.time.Instant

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
            val appearance by settingsManager.readingAppearance.collectAsState(initial = ReadingAppearance())
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView)
                    .isAppearanceLightStatusBars = !appearance.darkMode
            }
            val fontSize by settingsManager.fontSizeFlow.collectAsState(initial = 18.0)
            val lineSpacing by settingsManager.lineSpacingSizeFlow.collectAsState(initial = 8.0)

            FirebaseGetDataTheme(
                darkTheme = appearance.darkMode,
                palette = appearance.palette,
                accent = appearance.accent
            ) {
                MainScreen(
                    selectedTab = selectedTab,
                    currentThemeColor = appearance.accent,
                    appearance = appearance,
                    settingsManager = settingsManager,
                    fontSize = fontSize,
                    lineSpacing = lineSpacing,
                    onTabSelected = { selectedTab = it }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ReadingCloudSync.requestAutomaticSync(applicationContext)
        // 🌟 3. 將 onResume 的防繞過機制交給管理器處理
        if (::forceUpdateManager.isInitialized) {
            forceUpdateManager.onResume()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    selectedTab: AppTab,
    currentThemeColor: Color,
    appearance: ReadingAppearance,
    settingsManager: SettingsManager,
    fontSize: Double,
    lineSpacing: Double,
    onTabSelected: (AppTab) -> Unit,
    viewModel: ReadViewModel = viewModel()
) {
    val cachedReads by viewModel.allReads.collectAsState()
    val reads = cachedReads.orEmpty()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncFailed by viewModel.syncFailed.collectAsState()
    val annotationError by viewModel.annotationError.collectAsState()
    val notes by viewModel.notes.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val tabState = rememberSaveableStateHolder()

    val now by produceState(Instant.now()) {
        while (true) {
            value = Instant.now()
            delay(60_000 - value.toEpochMilli() % 60_000)
        }
    }
    val readingWeek = remember(now) { ReadingWeek(now) }

    var pastTrainNamePicker by rememberSaveable { mutableStateOf("全部") }
    var pastYearPicker by rememberSaveable { mutableStateOf("全部") }
    var articleID by rememberSaveable { mutableStateOf<String?>(null) }
    var articleSection by rememberSaveable { mutableStateOf("綱要") }
    var noteID by rememberSaveable { mutableStateOf<String?>(null) }
    var hymnNumber by rememberSaveable { mutableStateOf<String?>(null) }
    var missingSource by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(annotationError) {
        if (annotationError) {
            snackbar.showSnackbar("無法儲存變更，請再試一次。")
            viewModel.clearAnnotationError()
        }
    }

    fun openNoteSource(note: ReadingNote) {
        val matching = reads.firstOrNull { read ->
            note.messageID in read.readingIdentity(reads).ids
        }
        noteID = null
        if (matching == null) {
            missingSource = true
        } else {
            articleSection = note.section
            articleID = matching.id
        }
    }

    val article = reads.firstOrNull { it.id == articleID }
    BackHandler(enabled = article != null) { articleID = null }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (selectedTab != AppTab.Hymns || hymnNumber == null) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp
                ) {
                    val accentText = currentThemeColor.forTextOn(MaterialTheme.colorScheme.surface)
                    AppTab.entries.forEach { tab ->
                        val isSelected = selectedTab == tab
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                articleID = null
                                noteID = null
                                onTabSelected(tab)
                            },
                            label = {
                                Text(
                                    text = tab.title,
                                    color = if (isSelected) accentText else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) accentText else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = currentThemeColor.copy(alpha = 0.1f),
                                selectedIconColor = accentText,
                                selectedTextColor = accentText,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            if (article != null) {
                ArticleView(
                    read = article, currentThemeColor = currentThemeColor, fontSize = fontSize,
                    lineSpacing = lineSpacing, initialSection = articleSection,
                    onBack = { articleID = null }, viewModel = viewModel
                )
            } else {
                tabState.SaveableStateProvider(selectedTab.name) {
                    when (selectedTab) {
                        AppTab.ThisWeek -> PullToRefreshBox(
                            isRefreshing = isSyncing, onRefresh = viewModel::refreshData
                        ) {
                            val currentReads = remember(reads, readingWeek) { readingWeek.current(reads) }
                            when {
                                currentReads.isNotEmpty() -> Column(Modifier.fillMaxSize()) {
                                    if (syncFailed) {
                                        TextButton(onClick = viewModel::refreshData) {
                                            Text("更新失敗，點此重試")
                                        }
                                    }
                                    MessageView(
                                        reads = currentReads,
                                        currentThemeColor = currentThemeColor,
                                        fontSize = fontSize,
                                        lineSpacing = lineSpacing,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                cachedReads == null || isSyncing -> LoadingView(color = currentThemeColor)
                                else -> ReadingEmptyState(
                                    if (syncFailed) "無法更新資料，請檢查網路連線。" else "目前沒有本週資料。",
                                    viewModel::refreshData
                                )
                            }
                        }
                        AppTab.PastWeek -> PullToRefreshBox(
                            isRefreshing = isSyncing, onRefresh = viewModel::refreshData
                        ) {
                            val archivedReads = remember(reads, readingWeek) { readingWeek.archived(reads) }
                            when {
                                archivedReads.isNotEmpty() -> PastMessageView(
                                    reads = archivedReads,
                                    currentThemeColor = currentThemeColor,
                                    trainNamePicker = pastTrainNamePicker,
                                    yearPicker = pastYearPicker,
                                    onTrainNameChange = { pastTrainNamePicker = it },
                                    onYearChange = { pastYearPicker = it },
                                    onOpen = {
                                        articleSection = "綱要"
                                        articleID = it.id
                                    }
                                )
                                cachedReads == null || isSyncing -> LoadingView(color = currentThemeColor)
                                else -> ReadingEmptyState(
                                    if (syncFailed) "無法更新資料，請檢查網路連線。" else "目前沒有已過訊息。",
                                    viewModel::refreshData
                                )
                            }
                        }
                        AppTab.Hymns -> HymnView(
                            fontSize, lineSpacing, currentThemeColor, hymnNumber,
                            onSelectedNumberChange = { hymnNumber = it }
                        )
                        AppTab.Notes -> ReadingNotesLibrary(
                            notes = notes,
                            reads = reads,
                            now = now,
                            onReadThisWeek = { onTabSelected(AppTab.ThisWeek) },
                            onEdit = { noteID = it.id },
                            onOpen = ::openNoteSource
                        )
                        AppTab.Setting -> SettingView(
                            reads = reads,
                            currentThemeColor = currentThemeColor,
                            appearance = appearance,
                            settingsManager = settingsManager
                        )
                    }
                }
            }
        }
    }

    notes.firstOrNull { it.id == noteID }?.let { note ->
        NoteEditor(
            note, note.excerpt,
            onOpen = { openNoteSource(note) },
            onDismiss = { noteID = null },
            onSave = {
                viewModel.saveNote(note.copy(text = it, modifiedAt = System.currentTimeMillis()))
                noteID = null
            },
            onDelete = {
                viewModel.deleteNote(note.id)
                noteID = null
            }
        )
    }
    if (missingSource) {
        AlertDialog(
            onDismissRequest = { missingSource = false },
            title = { Text("找不到原訊息") },
            text = { Text("原文目前未下載，筆記和摘錄仍可在此查看。") },
            confirmButton = { TextButton(onClick = { missingSource = false }) { Text("關閉") } }
        )
    }
}

@Composable
private fun ReadingEmptyState(message: String, refresh: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        Text(message, textAlign = TextAlign.Center)
        OutlinedButton(onClick = refresh) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("重新連線")
        }
    }
}
