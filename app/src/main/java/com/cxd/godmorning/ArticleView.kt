package com.cxd.godmorning

import androidx.compose.animation.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    viewModel: ReadViewModel = viewModel()
) {
    val reads by viewModel.allReads.collectAsState()
    val notes by viewModel.notes.collectAsState()
    val highlights by viewModel.highlights.collectAsState()
    val identity = remember(read, reads) { read.readingIdentity(reads.orEmpty()) }

    val days = remember(read) { listOf("綱要") + read.day_messages.map { it.day }.distinct() }
    var selectedDay by rememberSaveable(read.id, initialSection) { mutableStateOf(initialSection) }
    val currentDayPicker = selectedDay.takeIf { it in days } ?: "綱要"
    val selectedDayIndex = days.indexOf(currentDayPicker)

    var showNotes by rememberSaveable(read.id) { mutableStateOf(false) }
    var editing by rememberSaveable(read.id) { mutableStateOf(false) }
    var noteID by rememberSaveable(read.id) { mutableStateOf<String?>(null) }
    var excerpt by rememberSaveable(read.id) { mutableStateOf<String?>(null) }
    val sectionNotes = notes.filter { it.messageID in identity.ids && it.section == currentDayPicker }
    val sectionHighlights = highlights.filter { it.messageID in identity.ids && it.section == currentDayPicker }

    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    // 當切換標籤時，自動回到文章頂部
    LaunchedEffect(currentDayPicker) {
        scrollState.scrollTo(0)
    }

    val isHeaderVisible by remember {
        derivedStateOf { scrollState.value < 50 }
    }
    val showScrollToTopButton by remember {
        derivedStateOf { scrollState.value > 0 }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            // 標題卡片
            AnimatedVisibility(
                visible = isHeaderVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    // 🌟 修正：使用固定的 surfaceVariant 背景，移除透明度抖動隱患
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
                            color = currentThemeColor, // 標題套用主題色
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                TextButton(onClick = { showNotes = true }) {
                    Text("筆記（${sectionNotes.size}）", color = currentThemeColor)
                }
            }

            // 天數切換器 (晶片樣式)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // 「綱要」晶片
                FilterChip(
                    selected = selectedDayIndex == 0,
                    onClick = { selectedDay = "綱要" },
                    label = {
                        Text("綱要", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    },
                    // 設定選中時的背景與文字顏色
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = currentThemeColor,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                val weekDays = days.drop(1)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    weekDays.forEachIndexed { index, day ->
                        val actualIndex = index + 1
                        FilterChip(
                            selected = selectedDayIndex == actualIndex,
                            onClick = { selectedDay = day },
                            label = {
                                val shortDay = day.replace("週", "")
                                Text(
                                    text = shortDay,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center,
                                    fontSize = 14.sp
                                )
                            },
                            // 同步主題色到週一至週六晶片
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = currentThemeColor,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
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
                contentColor = Color.White,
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