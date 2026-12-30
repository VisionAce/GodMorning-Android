package com.cxd.godmorning

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private val taipei = ZoneId.of("Asia/Taipei")
private val noteDate = DateTimeFormatter.ofPattern("yyyy年M月d日")
private val noteTimestamp = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm")
private val noteSections = listOf("綱要", "週一", "週二", "週三", "週四", "週五", "週六", "週日")
private val searchMarks = Regex("\\p{M}+")
private val searchWhitespace = Regex("[\\s\\p{Z}\\u0085]+")

private enum class NoteDateFilter(val label: String, val days: Long? = null) {
    All("全部日期"), LastWeek("最近 7 天", 7), LastMonth("最近 30 天", 30), Custom("自訂日期…")
}

internal fun noteHeading(week: String?, title: String?) =
    listOfNotNull(week?.takeIf { it.isNotBlank() }, title?.takeIf { it.isNotBlank() } ?: "找不到原訊息")
        .joinToString(" · ")

internal fun filterReadingNotes(
    notes: List<ReadingNote>,
    query: String,
    dates: ClosedRange<LocalDate>?,
    zone: ZoneId
): List<ReadingNote> {
    val terms = query.split(searchWhitespace).map { it.noteSearchText() }.filter { it.isNotEmpty() }
    return notes.filter { note ->
        if (dates != null && Instant.ofEpochMilli(note.modifiedAt).atZone(zone).toLocalDate() !in dates) {
            return@filter false
        }
        if (terms.isEmpty()) return@filter true
        val fields = listOf(note.text, note.excerpt.orEmpty(), noteHeading(note.week, note.title), note.section)
            .map { it.noteSearchText() }
        terms.all { term -> fields.any { term in it } }
    }
}

private fun String.noteSearchText() =
    Normalizer.normalize(this, Normalizer.Form.NFKD).replace(searchMarks, "").lowercase(Locale.ROOT)

private fun readingNoteOrigins(reads: List<ReadData_v2>): Map<String, Pair<ReadingIdentity, ReadData_v2>> {
    val byStart = reads.groupBy { it.started_day?.time?.div(1000) }
    val byExplicitID = reads.filter { it.noteMessageID != null }.groupBy { it.noteMessageID }
    return buildMap {
        for (read in reads.sortedWith(compareByDescending<ReadData_v2> { it.created_day }.thenByDescending { it.id })) {
            val sameStart = read.started_day?.let { byStart[it.time / 1000] }.orEmpty()
            val identity = read.readingIdentity(sameStart + byExplicitID[read.noteMessageID].orEmpty())
            for (id in identity.ids) {
                if (id !in this) put(id, identity to read)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadingNotesLibrary(
    notes: List<ReadingNote>,
    reads: List<ReadData_v2>,
    now: Instant,
    onReadThisWeek: () -> Unit,
    onEdit: (ReadingNote) -> Unit,
    onOpen: (ReadingNote) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var dateFilter by rememberSaveable { mutableStateOf(NoteDateFilter.All) }
    var customStart by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEnd by rememberSaveable { mutableStateOf<Long?>(null) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showDateMenu by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val zone = ZoneId.systemDefault()
    val today = now.atZone(zone).toLocalDate()
    val dates = when (dateFilter) {
        NoteDateFilter.All -> null
        NoteDateFilter.Custom -> requireNotNull(customStart).pickerDay()..requireNotNull(customEnd).pickerDay()
        else -> today.minusDays(requireNotNull(dateFilter.days) - 1)..today
    }
    val origins = remember(reads) { readingNoteOrigins(reads) }
    val resolvedNotes = remember(notes, origins) {
        notes.map { note ->
            val (identity, read) = origins[note.messageID] ?: return@map note
            note.copy(messageID = identity.messageID, title = read.section_name,
                week = read.section_number, date = read.started_day?.time)
        }
    }
    val groups = remember(resolvedNotes, query, dates, zone) {
        filterReadingNotes(resolvedNotes, query, dates, zone).groupBy { it.messageID }.values.sortedWith(
            compareByDescending<List<ReadingNote>> { it.first().date }
                .thenByDescending { it.first().modifiedAt }
                .thenByDescending { it.first().messageID }
        )
    }
    var groupID by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = groups.firstOrNull { it.first().messageID == groupID }
    BackHandler(enabled = selected != null) { groupID = null }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            title = { Text(selected?.first()?.week ?: "筆記") },
            actions = {
                if (selected == null) {
                    Box {
                        IconButton(onClick = {
                            focus.clearFocus()
                            showDateMenu = true
                        }) { Icon(Icons.Default.CalendarToday, "日期篩選") }
                        DropdownMenu(expanded = showDateMenu, onDismissRequest = { showDateMenu = false }) {
                            Text("依最後修改日期", Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium)
                            NoteDateFilter.entries.forEach { filter ->
                                DropdownMenuItem(text = { Text(filter.label) }, onClick = {
                                    showDateMenu = false
                                    if (filter == NoteDateFilter.Custom) showDatePicker = true
                                    else dateFilter = filter
                                })
                            }
                        }
                    }
                }
            },
            navigationIcon = {
                if (selected != null) {
                    IconButton(onClick = { groupID = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回筆記列表")
                    }
                }
            }
        )
        if (selected == null) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("搜尋心得、摘錄或訊息") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "清除關鍵字") }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() })
            )
            if (dates != null) {
                val label = if (dateFilter == NoteDateFilter.Custom) {
                    val start = noteDate.format(dates.start)
                    if (dates.start == dates.endInclusive) start else "$start – ${noteDate.format(dates.endInclusive)}"
                } else dateFilter.label
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f))
                    TextButton(onClick = { dateFilter = NoteDateFilter.All }) { Text("清除日期篩選") }
                }
            }
        }
        when {
            notes.isEmpty() -> Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("還沒有筆記", style = MaterialTheme.typography.titleMedium)
                Text("閱讀時長按正文並選取文字，即可新增筆記或畫重點。")
                Button(onClick = onReadThisWeek) { Text("前往本週閱讀") }
            }
            selected != null -> ReadingNotesView(
                notes = selected,
                onEdit = onEdit,
                onOpen = onOpen,
                modifier = Modifier.weight(1f),
                groupBySection = true
            )
            groups.isEmpty() -> Text("找不到符合的筆記，請試試其他關鍵字或日期。", Modifier.padding(16.dp))
            else -> LazyColumn {
                items(groups, key = { it.first().messageID }) { group ->
                    val latest = group.first()
                    ListItem(
                        modifier = Modifier.clickable {
                            focus.clearFocus()
                            groupID = latest.messageID
                        },
                        headlineContent = { Text(noteHeading(latest.week, latest.title)) },
                        supportingContent = latest.date?.let { date ->
                            { Text(noteDate.withZone(taipei).format(Instant.ofEpochMilli(date))) }
                        },
                        trailingContent = { Text("${group.size} 則") }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
    if (showDatePicker) {
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = (dates?.start ?: today).pickerMillis(),
            initialSelectedEndDateMillis = (dates?.endInclusive ?: today).pickerMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedStartDateMillis != null && state.selectedEndDateMillis != null,
                    onClick = {
                        customStart = state.selectedStartDateMillis
                        customEnd = state.selectedEndDateMillis
                        dateFilter = NoteDateFilter.Custom
                        showDatePicker = false
                    }
                ) { Text("套用") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } }
        ) {
            DateRangePicker(state = state, modifier = Modifier.heightIn(max = 460.dp))
        }
    }
}

private fun LocalDate.pickerMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.pickerDay() = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
internal fun ReadingNotesView(
    notes: List<ReadingNote>,
    onEdit: (ReadingNote) -> Unit,
    onOpen: ((ReadingNote) -> Unit)? = null,
    modifier: Modifier = Modifier,
    groupBySection: Boolean = false
) {
    if (notes.isEmpty()) {
        Text("目前沒有筆記", modifier.padding(16.dp))
        return
    }
    val sections = remember(notes, groupBySection) {
        if (groupBySection) {
            notes.groupBy { it.section }.entries.sortedWith(
                compareBy({ noteSections.indexOf(it.key).takeIf { index -> index >= 0 } ?: noteSections.size }, { it.key })
            ).map { it.key to it.value }
        } else {
            listOf(null to notes)
        }
    }
    LazyColumn(modifier) {
        if (groupBySection) {
            val origin = notes.first()
            item {
                ListItem(
                    headlineContent = { Text(noteHeading(origin.week, origin.title), style = MaterialTheme.typography.titleMedium) },
                    supportingContent = origin.date?.let { date ->
                        { Text(noteDate.withZone(taipei).format(Instant.ofEpochMilli(date))) }
                    }
                )
            }
        }
        sections.forEach { (section, entries) ->
            if (section != null) {
                item {
                    Text(section, Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            items(entries, key = { it.id }) { note ->
                ListItem(
                    modifier = Modifier.clickable { onEdit(note) },
                    headlineContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (note.text.isNotBlank()) NotePreview("心得", note.text)
                            note.excerpt?.takeIf { it.isNotBlank() }?.let { NotePreview("摘錄", it) }
                            Text(noteDate.withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(note.modifiedAt)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    trailingContent = onOpen?.let { open -> { TextButton(onClick = { open(note) }) { Text("原文") } } }
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun NotePreview(label: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NoteEditor(
    note: ReadingNote?,
    excerpt: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: (() -> Unit)? = null,
    heading: String = noteHeading(note?.week, note?.title),
    section: String = note?.section.orEmpty(),
    onOpen: (() -> Unit)? = null
) {
    var text by rememberSaveable(note?.id, excerpt) { mutableStateOf(note?.text.orEmpty()) }
    var editing by rememberSaveable(note?.id) { mutableStateOf(note == null) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    fun closePage() {
        if (note != null && editing) {
            text = note.text
            editing = false
        } else {
            onDismiss()
        }
    }

    Dialog(onDismissRequest = ::closePage, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            modifier = Modifier.fillMaxSize().imePadding(),
            topBar = {
                TopAppBar(
                    title = { Text(when {
                        note == null -> "新增筆記"
                        editing -> "編輯筆記"
                        else -> "筆記詳情"
                    }) },
                    navigationIcon = {
                        TextButton(onClick = ::closePage) { Text(if (editing) "取消" else "返回") }
                    },
                    actions = {
                        if (editing) {
                            TextButton(
                                enabled = text.isNotBlank() || !excerpt.isNullOrBlank(),
                                onClick = { onSave(text.trim()) }
                            ) { Text("儲存") }
                        } else {
                            TextButton(onClick = { editing = true }) { Text("編輯") }
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (editing) {
                    excerpt?.takeIf { it.isNotBlank() }?.let { NoteContent("原文摘錄", it) }
                    Text(listOf(heading, section).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = text, onValueChange = { text = it }, label = { Text("心得") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp)
                    )
                } else if (note != null) {
                    NoteContent("最後修改", "$heading\n$section\n${noteTimestamp.withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(note.modifiedAt))}")
                    if (note.text.isNotBlank()) NoteContent("心得", note.text)
                    excerpt?.takeIf { it.isNotBlank() }?.let { NoteContent("原文摘錄", it) }
                    onOpen?.let { TextButton(onClick = it) { Text("原文") } }
                    if (onDelete != null) {
                        TextButton(onClick = { confirmingDelete = true }) {
                            Text("刪除筆記", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text("刪除這則筆記？") },
            confirmButton = { TextButton(onClick = { onDelete?.invoke() }) { Text("刪除") } },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun NoteContent(label: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(Modifier.fillMaxWidth()) {
            SelectionContainer {
                Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

internal fun ReadData_v2.newNote(identity: ReadingIdentity, section: String, text: String, excerpt: String?) =
    ReadingNote(
        UUID.randomUUID().toString(), identity.messageID, section, text, excerpt,
        System.currentTimeMillis(), section_name, section_number, started_day?.time
    )
