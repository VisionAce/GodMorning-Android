package com.cxd.godmorning

import androidx.compose.animation.*
import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.UUID
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleView(
    read: ReadData_v2,
    currentThemeColor: Color,
    fontSize: Double,
    lineSpacing: Double,
    initialSection: String = "綱要",
    onBack: (() -> Unit)? = null,
    viewModel: ReadViewModel = viewModel(),
    weekSelector: (@Composable () -> Unit)? = null
) {
    val accentText = currentThemeColor.forTextOn(MaterialTheme.colorScheme.background)
    val reads by viewModel.allReads.collectAsState()
    val notes by viewModel.notes.collectAsState()
    val highlights by viewModel.highlights.collectAsState()
    val identity = remember(read, reads) { read.readingIdentity(reads.orEmpty()) }

    val days = remember(read) { listOf("綱要") + read.day_messages.map { it.day }.distinct() }
    var selectedDay by rememberSaveable(read.id, initialSection) { mutableStateOf(initialSection) }
    val currentDayPicker = selectedDay.takeIf { it in days } ?: "綱要"

    var showNotes by rememberSaveable(read.id) { mutableStateOf(false) }
    var editing by rememberSaveable(read.id) { mutableStateOf(false) }
    var noteID by rememberSaveable(read.id) { mutableStateOf<String?>(null) }
    var excerpt by rememberSaveable(read.id) { mutableStateOf<String?>(null) }
    val sectionNotes = notes.filter { it.messageID in identity.ids && it.section == currentDayPicker }
    val sectionHighlights = highlights.filter { it.messageID in identity.ids && it.section == currentDayPicker }

    val context = LocalContext.current.applicationContext
    val positions = remember(context) {
        context.getSharedPreferences("reading_positions", Context.MODE_PRIVATE)
    }
    val positionKey = "${read.id.length}:${read.id}:$currentDayPicker"
    val scrollState = remember(positionKey) { ScrollState(positions.getInt(positionKey, 0)) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(scrollState) {
        snapshotFlow { if (scrollState.isScrollInProgress) null else scrollState.value }
            .collect { position ->
                if (position != null) positions.edit().putInt(positionKey, position).apply()
            }
    }
    DisposableEffect(scrollState) {
        onDispose { positions.edit().putInt(positionKey, scrollState.value).apply() }
    }

    val showScrollToTopButton by remember(scrollState) {
        derivedStateOf { scrollState.value > 0 && scrollState.lastScrolledBackward }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
                Box(Modifier.weight(1f)) {
                    if (weekSelector != null) {
                        weekSelector()
                    } else {
                        Text(
                            text = read.section_number,
                            modifier = Modifier.padding(horizontal = 8.dp),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(onClick = { showNotes = true }) {
                    Text("筆記（${sectionNotes.size}）", color = accentText)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                days.forEach { day ->
                    FilterChip(
                        selected = day == currentDayPicker,
                        onClick = { selectedDay = day },
                        label = { Text(day.removePrefix("週"), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = currentThemeColor,
                            selectedLabelColor = Color.White.forTextOn(currentThemeColor)
                        ),
                        modifier = Modifier.widthIn(min = 48.dp).semantics { contentDescription = day }
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // 🌟 修正：將外層傳進來的現成參數，一股腦餵給 DayMessageView，杜絕它內部的二次閃爍！
            DayMessageView(
                read = read,
                dayPicker = currentDayPicker,
                modifier = Modifier.weight(1f),
                scrollState = scrollState,
                highlights = sectionHighlights,
                fontSize = fontSize,
                lineSpacing = lineSpacing,
                header = { ArticleTitle(read, currentThemeColor) },
                onAddNote = {
                    noteID = null
                    excerpt = it
                    editing = true
                },
                onToggleHighlight = { paragraph, start, end, overlapping ->
                    if (overlapping.isNotEmpty()) {
                        viewModel.deleteHighlights(overlapping)
                    } else {
                        viewModel.saveHighlight(
                            ReadingHighlight(
                                UUID.randomUUID().toString(), identity.messageID, read.id,
                                currentDayPicker, paragraph.page, paragraph.pageIndex, paragraph.paragraphIndex,
                                paragraph.text, paragraph.text.substring(start, end), start, end - start,
                                System.currentTimeMillis()
                            )
                        )
                    }
                }
            )
        }

        // 回到頂部按鈕 (FAB)
        AnimatedVisibility(
            visible = showScrollToTopButton,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        ) {
            FloatingActionButton(
                onClick = {
                    coroutineScope.launch {
                        scrollState.animateScrollTo(0)
                    }
                },
                shape = CircleShape,
                // FAB 背景色套用主題色
                containerColor = currentThemeColor,
                contentColor = Color.White.forTextOn(currentThemeColor),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowUp,
                    contentDescription = "回到頂部"
                )
            }
        }
    }

    if (showNotes && !editing) {
        ModalBottomSheet(onDismissRequest = { showNotes = false }) {
            Text(currentDayPicker + "筆記", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = {
                noteID = null
                excerpt = null
                editing = true
            }) { Text("新增筆記") }
            ReadingNotesView(
                notes = sectionNotes,
                onEdit = {
                    noteID = it.id
                    excerpt = it.excerpt
                    editing = true
                },
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
            )
        }
    }

    if (editing) {
        val note = sectionNotes.firstOrNull { it.id == noteID }
        NoteEditor(
            note = note,
            excerpt = excerpt,
            heading = noteHeading(read.section_number, read.section_name),
            section = currentDayPicker,
            onDismiss = { editing = false },
            onSave = { text ->
                if (noteID == null) {
                    viewModel.saveNote(read.newNote(identity, currentDayPicker, text, excerpt))
                } else if (note != null) {
                    viewModel.saveNote(note.copy(text = text, modifiedAt = System.currentTimeMillis()))
                }
                editing = false
            },
            onDelete = note?.let { { viewModel.deleteNote(it.id); editing = false } }
        )
    }
}

@Composable
private fun ArticleTitle(
    read: ReadData_v2,
    currentThemeColor: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = read.training_topic,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = read.section_name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = currentThemeColor.forTextOn(MaterialTheme.colorScheme.surfaceVariant),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
}
