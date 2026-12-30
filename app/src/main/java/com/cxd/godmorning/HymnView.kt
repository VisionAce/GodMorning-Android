package com.cxd.godmorning

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class HymnMode(val label: String) { Number("點歌"), Directory("目錄"), Search("搜尋") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HymnView(
    fontSize: Double,
    lineSpacing: Double,
    accent: Color,
    selectedNumber: String?,
    onSelectedNumberChange: (String?) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val repository = remember(context) { HymnRepository(context) }
    var mode by rememberSaveable { mutableStateOf(HymnMode.Number) }
    var catalog by rememberSaveable { mutableStateOf(HymnCatalog.Main) }
    var searchCatalog by rememberSaveable { mutableStateOf<HymnCatalog?>(null) }
    var selectedBook by rememberSaveable { mutableStateOf(HymnCatalog.Main) }
    var number by rememberSaveable { mutableStateOf("") }
    var requestedNumber by rememberSaveable { mutableStateOf<String?>(null) }
    var dialAlert by rememberSaveable { mutableStateOf<String?>(null) }
    var term by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<Int?>(null) }
    var subgroup by rememberSaveable { mutableStateOf<Int?>(null) }
    val browsingState = rememberSaveableStateHolder()

    fun open(book: HymnCatalog, hymn: String) {
        selectedBook = book
        onSelectedNumberChange(hymn)
    }

    val request = requestedNumber
    if (request != null) {
        val exists by hymnQuery(catalog to request) { repository.hymns(catalog).any { it.number == request } }
        LaunchedEffect(exists) {
            val result = exists ?: return@LaunchedEffect
            requestedNumber = null
            when {
                result.isFailure -> dialAlert = "無法讀取詩歌資料。"
                result.getOrThrow() -> {
                    number = ""
                    open(catalog, request)
                }
                else -> dialAlert = "${catalog.label}沒有第 ${request} 首。"
            }
        }
    }

    BackHandler(enabled = selectedNumber != null || group != null) {
        when {
            selectedNumber != null -> onSelectedNumberChange(null)
            subgroup != null -> subgroup = null
            else -> group = null
        }
    }

    val hymnNumber = selectedNumber
    if (hymnNumber != null) {
        HymnDetailView(
            repository, selectedBook, hymnNumber, fontSize, lineSpacing,
            onBack = { onSelectedNumberChange(null) }
        )
        return
    }

    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val dialBackground = if (dark) colors.background else Color(0xFFFDFDFD)
    val controlColor = if (dark) colors.surfaceVariant else Color(0xFFEDEDED)

    Column(Modifier.fillMaxSize().background(dialBackground)) {
        HymnSegments(
            options = HymnMode.entries,
            selected = mode,
            label = { it.label },
            accent = accent,
            track = controlColor,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp)
        ) {
            mode = it
            group = null
            subgroup = null
            requestedNumber = null
        }
        if (mode != HymnMode.Search) {
            HymnSegments(
                options = HymnCatalog.entries,
                selected = catalog,
                label = { it.label },
                accent = accent,
                track = controlColor,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)
            ) {
                if (catalog != it) {
                    catalog = it
                    number = ""
                    requestedNumber = null
                    group = null
                    subgroup = null
                }
            }
        }
        HorizontalDivider()
        val browsingKey = when (mode) {
            HymnMode.Number -> "dial"
            HymnMode.Directory -> "directory:${catalog.name}:$group:$subgroup"
            HymnMode.Search -> "search"
        }
        browsingState.SaveableStateProvider(browsingKey) {
            when (mode) {
                HymnMode.Number -> HymnNumberInput(
                    catalog = catalog,
                    number = number,
                    accent = accent,
                    controlColor = controlColor,
                    displayColor = if (dark) colors.surface else Color(0xFFF2F2F7),
                    keyColor = if (dark) Color(0xFF64B5FF) else Color(0xFF006DCC),
                    isRequesting = request != null,
                    onNumber = {
                        number = it
                        requestedNumber = null
                    },
                    onSearch = { mode = HymnMode.Search },
                    onSubmit = {
                        val normalized = catalog.normalizeDialNumber(number)
                        if (normalized == null) {
                            dialAlert = "${catalog.label}沒有第 ${number} 首。"
                        } else {
                            requestedNumber = normalized
                        }
                    }
                )
                HymnMode.Directory -> HymnDirectoryView(
                    repository, catalog, group, subgroup, { group = it }, { subgroup = it }, ::open
                )
                HymnMode.Search -> HymnSearch(
                    repository, term, searchCatalog,
                    onTerm = { term = it }, onCatalog = { searchCatalog = it }, onOpen = ::open
                )
            }
        }
    }

    dialAlert?.let { message ->
        AlertDialog(
            onDismissRequest = { dialAlert = null },
            title = { Text("點歌") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { dialAlert = null }) { Text("確定") } }
        )
    }
}

@Composable
private fun <T> HymnSegments(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    accent: Color,
    track: Color,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit
) {
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(track).padding(2.dp).selectableGroup()
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(CircleShape)
                    .background(if (active) accent else Color.Transparent)
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(option) })
                    .padding(horizontal = 3.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label(option), fontSize = 14.sp,
                    color = if (active) contentOnAccent(accent) else MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun HymnNumberInput(
    catalog: HymnCatalog,
    number: String,
    accent: Color,
    controlColor: Color,
    displayColor: Color,
    keyColor: Color,
    isRequesting: Boolean,
    onNumber: (String) -> Unit,
    onSearch: () -> Unit,
    onSubmit: () -> Unit
) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 440.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val secondary = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.LibraryBooks, contentDescription = null, Modifier.size(18.dp), tint = secondary)
                Text(catalog.label, color = secondary, style = MaterialTheme.typography.bodyMedium)
            }
            TextButton(onClick = onSearch) { Text("用歌名或歌詞搜尋") }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 64.dp)
                    .clip(RoundedCornerShape(10.dp)).background(displayColor)
                    .semantics { contentDescription = if (number.isEmpty()) "詩歌編號，尚未輸入" else "詩歌編號，$number" },
                contentAlignment = Alignment.Center
            ) {
                Text(number, fontSize = 42.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            Spacer(Modifier.height(4.dp))
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("附", "0", "退格"))
                .forEach { keys ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        keys.forEach { key ->
                            HymnKey(
                                modifier = Modifier.weight(1f),
                                enabled = key != "附" || catalog == HymnCatalog.Main,
                                container = controlColor, content = keyColor,
                                onClick = { onNumber(applyDialKey(number, key)) }
                            ) {
                                if (key == "退格") {
                                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "退格", Modifier.size(24.dp))
                                } else {
                                    Text(key, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HymnKey(Modifier.weight(1f), container = controlColor, content = keyColor, onClick = { onNumber("") }) {
                    Icon(Icons.Default.Cancel, contentDescription = null, Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("清除")
                }
                HymnKey(
                    Modifier.weight(1f), enabled = number.isNotEmpty() && !isRequesting,
                    container = accent, content = contentOnAccent(accent), disabledContainer = controlColor, onClick = onSubmit
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("點歌")
                }
            }
        }
    }
}

@Composable
private fun HymnKey(
    modifier: Modifier,
    enabled: Boolean = true,
    container: Color,
    content: Color,
    disabledContainer: Color = container,
    onClick: () -> Unit,
    label: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 60.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = disabledContainer,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.36f)
        ),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        content = label
    )
}

private fun contentOnAccent(accent: Color) = if (accent.luminance() > 0.179f) Color.Black else Color.White

private fun applyDialKey(number: String, key: String): String = when (key) {
    "退格" -> number.dropLast(1)
    "附" -> if (number.startsWith("附")) number.drop(1) else "附" + number.take(1)
    else -> (number + key).take(if (number.startsWith("附")) 2 else 4)
}

private fun HymnCatalog.normalizeDialNumber(number: String): String? {
    val appendix = number.startsWith("附")
    val value = number.removePrefix("附").toIntOrNull() ?: return null
    if (appendix) return if (this == HymnCatalog.Main && value in 1..6) "附$value" else null
    val limit = when (this) {
        HymnCatalog.Main -> 780
        HymnCatalog.Supplement -> 1005
        HymnCatalog.Children -> 1232
    }
    return value.takeIf { it in 1..limit }?.toString()
}

@Composable
private fun HymnDirectoryView(
    repository: HymnRepository,
    catalog: HymnCatalog,
    group: Int?,
    subgroup: Int?,
    onGroup: (Int?) -> Unit,
    onSubgroup: (Int?) -> Unit,
    onOpen: (HymnCatalog, String) -> Unit
) {
    val directory by hymnQuery(catalog) { repository.directory(catalog) }
    val hymns by hymnQuery(catalog) { repository.hymns(catalog) }
    val categories = directory?.getOrNull()
    val book = hymns?.getOrNull()
    val category = categories?.firstOrNull { it.group == group }
    if (directory == null || hymns == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    if (categories == null || book == null) {
        Text("無法讀取詩歌目錄。", Modifier.padding(16.dp))
        return
    }
    if (group == null) {
        LazyColumn {
            items(categories, key = { it.group }) { item ->
                ListItem(
                    headlineContent = { Text(item.title) },
                    modifier = Modifier.clickable { onGroup(item.group) }
                )
            }
            if (catalog == HymnCatalog.Main) {
                item { ListItem(headlineContent = { Text("附錄") }, modifier = Modifier.clickable { onGroup(-1) }) }
            }
        }
        return
    }
    if (category == null) {
        TextButton(onClick = { onGroup(null) }) { Text("返回目錄 · 附錄") }
        HymnResults(book.filter { it.number.startsWith("附") }, onOpen)
        return
    }

    val sectionQuery by hymnQuery(catalog to group) { repository.directory(catalog, group) }
    val sections = sectionQuery?.getOrNull()
    val section = sections?.getOrNull(subgroup ?: -1)
    TextButton(onClick = { if (section == null) onGroup(null) else onSubgroup(null) }) {
        Text(if (section == null) "返回目錄 · ${category.title}" else "返回${category.title} · ${section.title}")
    }
    when {
        sectionQuery == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        sections == null -> Text("無法讀取分類。", Modifier.padding(16.dp))
        section == null -> LazyColumn {
            items(sections.size) { index ->
                val item = sections[index]
                ListItem(
                    headlineContent = { Text(item.title) },
                    supportingContent = { Text(if (item.first == item.last) "${item.first}" else "${item.first}–${item.last}") },
                    modifier = Modifier.clickable { onSubgroup(index) }
                )
            }
        }
        else -> HymnResults(
            book.filter { it.number.toIntOrNull()?.let { number -> number in section.first..section.last } == true },
            onOpen
        )
    }
}

@Composable
private fun HymnSearch(
    repository: HymnRepository,
    term: String,
    catalog: HymnCatalog?,
    onTerm: (String) -> Unit,
    onCatalog: (HymnCatalog?) -> Unit,
    onOpen: (HymnCatalog, String) -> Unit
) {
    val listState = rememberLazyListState()
    val results by hymnQuery(term.trim() to catalog) {
        delay(250)
        if (term.isBlank()) emptyList() else repository.search(term.trim(), catalog)
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = term,
            onValueChange = {
                onTerm(it)
                listState.requestScrollToItem(0)
            },
            label = { Text("歌名、歌詞或副歌") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        FilterDropdown("詩歌本", listOf("全部") + HymnCatalog.entries.map { it.label }, catalog?.label ?: "全部") { label ->
            onCatalog(HymnCatalog.entries.firstOrNull { it.label == label })
            listState.requestScrollToItem(0)
        }
    }
    val matches = results?.getOrNull()
    when {
        term.isBlank() -> Text("輸入關鍵字以搜尋詩歌。", Modifier.padding(16.dp))
        results == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        matches == null -> Text("無法搜尋詩歌。", Modifier.padding(16.dp))
        matches.isEmpty() -> Text("沒有符合的詩歌。", Modifier.padding(16.dp))
        else -> HymnResults(matches, onOpen, listState)
    }
}

@Composable
private fun HymnResults(
    results: List<HymnSummary>,
    onOpen: (HymnCatalog, String) -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    LazyColumn(state = listState) {
        items(results, key = { it.key }) { hymn ->
            ListItem(
                headlineContent = { Text("${hymn.number} · ${hymn.title}") },
                supportingContent = { Text(hymn.excerpt ?: hymn.catalog.label) },
                modifier = Modifier.clickable { onOpen(hymn.catalog, hymn.number) }
            )
            HorizontalDivider()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HymnDetailView(
    repository: HymnRepository,
    catalog: HymnCatalog,
    number: String,
    fontSize: Double,
    lineSpacing: Double,
    onBack: () -> Unit
) {
    val result by hymnQuery(catalog to number) { repository.detail(catalog, number) }
    val detail = result?.getOrNull()
    var showScore by rememberSaveable { mutableStateOf(true) }
    var zoomed by rememberSaveable(catalog, number) { mutableStateOf(false) }
    val viewingScore = showScore && detail?.pages?.isNotEmpty() == true

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            title = { Text("${catalog.label} $number") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
            actions = {
                if (viewingScore) {
                    IconButton(onClick = { zoomed = !zoomed }) {
                        Icon(if (zoomed) Icons.Default.ZoomOut else Icons.Default.ZoomIn, if (zoomed) "回到整頁" else "放大譜頁")
                    }
                }
            }
        )
        when {
            result == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            result?.isFailure == true -> Text("無法讀取詩歌資料。", Modifier.padding(16.dp))
            detail == null -> Text("找不到這首詩歌。", Modifier.padding(16.dp))
            else -> {
                if (detail.pages.isNotEmpty()) {
                    SecondaryTabRow(selectedTabIndex = if (showScore) 0 else 1) {
                        Tab(selected = showScore, onClick = { showScore = true }, text = { Text("譜頁") })
                        Tab(selected = !showScore, onClick = {
                            showScore = false
                            zoomed = false
                        }, text = { Text("歌詞") })
                    }
                }
                val pager = rememberPagerState { detail.pages.size }
                if (viewingScore) {
                    HymnScorePager(
                        repository = repository,
                        pages = detail.pages,
                        pager = pager,
                        zoomed = zoomed,
                        modifier = Modifier.weight(1f)
                    )
                    if (detail.pages.size > 1) {
                        val scope = rememberCoroutineScope()
                        val page = pager.currentPage
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                enabled = page > 0 && !pager.isScrollInProgress,
                                onClick = {
                                    scope.launch {
                                        if (zoomed) pager.scrollToPage(page - 1)
                                        else pager.animateScrollToPage(page - 1)
                                    }
                                }
                            ) { Text("上一頁") }
                            Text(
                                "${page + 1} / ${detail.pages.size}", Modifier.weight(1f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            TextButton(
                                enabled = page < detail.pages.lastIndex && !pager.isScrollInProgress,
                                onClick = {
                                    scope.launch {
                                        if (zoomed) pager.scrollToPage(page + 1)
                                        else pager.animateScrollToPage(page + 1)
                                    }
                                }
                            ) { Text("下一頁") }
                        }
                    }
                } else {
                    key(catalog, number) {
                        SelectionContainer(Modifier.weight(1f)) {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item { Text(detail.title, style = MaterialTheme.typography.titleLarge) }
                                items(detail.lyrics) { text ->
                                    Text(text, fontSize = fontSize.sp, lineHeight = (fontSize + lineSpacing).sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun <T> hymnQuery(key: Any, query: suspend () -> T): State<Result<T>?> =
    key(key) {
        produceState<Result<T>?>(null) {
            value = try {
                Result.success(withContext(Dispatchers.IO) { query() })
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }
