package com.cxd.godmorning

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.widget.TextView
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt

@Composable
internal fun DayMessageView(
    read: ReadData_v2,
    dayPicker: String,
    highlights: List<ReadingHighlight>,
    modifier: Modifier,
    scrollState: ScrollState,
    fontSize: Double,
    lineSpacing: Double,
    onAddNote: (String) -> Unit,
    onToggleHighlight: (ReadingParagraph, Int, Int, List<String>) -> Unit,
    header: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsManager(context) }
    var currentFontSize by remember(fontSize) { mutableDoubleStateOf(fontSize) }
    val transform = rememberTransformableState { zoom, _, _ ->
        if (zoom != 1f) {
            currentFontSize = (currentFontSize * zoom).coerceIn(18.0, 50.0)
        }
    }
    LaunchedEffect(transform.isTransformInProgress) {
        if (!transform.isTransformInProgress && currentFontSize != fontSize) {
            settings.saveFontSize(currentFontSize)
        }
    }

    val paragraphs = remember(read, dayPicker) { read.paragraphs(dayPicker) }
    val marks = remember(read.id, paragraphs, highlights) {
        highlights.mapNotNull { it.resolve(paragraphs, read.id) }.groupBy { it.paragraph }
    }
    val paragraphSpacing = with(LocalDensity.current) {
        currentFontSize.toFloat().sp.toDp() + lineSpacing.toFloat().sp.toDp()
    }

    Column(
        modifier.fillMaxSize().transformable(transform, canPan = { false })
            .verticalScroll(scrollState).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(paragraphSpacing)
    ) {
        header?.invoke()
        if (paragraphs.isEmpty()) Text("這個段落目前沒有內容。")
        paragraphs.forEach { paragraph ->
            key(paragraph.pageIndex, paragraph.paragraphIndex) {
                val paragraphMarks = marks[paragraph].orEmpty()
                SelectableParagraph(
                    paragraph, paragraphMarks, currentFontSize, lineSpacing, onAddNote
                ) { start, end ->
                    val overlapping = paragraphMarks.filter { it.start < end && start < it.end }
                    onToggleHighlight(paragraph, start, end, overlapping.map { it.highlight.id })
                }
            }
        }
    }
}

@Composable
private fun SelectableParagraph(
    paragraph: ReadingParagraph,
    marks: List<ResolvedHighlight>,
    fontSize: Double,
    lineSpacing: Double,
    onAddNote: (String) -> Unit,
    onHighlight: (Int, Int) -> Unit
) {
    val noteAction by rememberUpdatedState(onAddNote)
    val highlightAction by rememberUpdatedState(onHighlight)
    val color = MaterialTheme.colorScheme.onBackground.toArgb()
    val highlightColor = MaterialTheme.colorScheme.tertiaryContainer.toArgb()
    val highlightTextColor = MaterialTheme.colorScheme.onTertiaryContainer.toArgb()
    val renderedText = remember(paragraph, marks, highlightColor, highlightTextColor) {
        // The source includes a trailing newline for compatibility with Swift's UTF-16 ranges.
        SpannableString(paragraph.text.removeSuffix("\n")).apply {
            marks.forEach { mark ->
                val end = mark.end.coerceAtMost(length)
                if (mark.start < end) {
                    setSpan(BackgroundColorSpan(highlightColor), mark.start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(ForegroundColorSpan(highlightTextColor), mark.start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
    }
    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { context ->
            ParagraphTextView(context).apply {
                includeFontPadding = false
                setTextIsSelectable(true)
                customSelectionActionModeCallback = object : ActionMode.Callback {
                    override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
                        menu.add(Menu.NONE, ADD_NOTE, Menu.NONE, "新增筆記")
                        menu.add(Menu.NONE, HIGHLIGHT, Menu.NONE, highlightMenuTitle())
                        selectionMode = mode
                        return true
                    }

                    override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
                        val item = menu.findItem(HIGHLIGHT) ?: return false
                        val title = highlightMenuTitle()
                        if (item.title == title) return false
                        item.title = title
                        return true
                    }

                    override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
                        if (item.itemId != ADD_NOTE && item.itemId != HIGHLIGHT) return false
                        val start = minOf(selectionStart, selectionEnd)
                        val end = maxOf(selectionStart, selectionEnd)
                        if (start >= 0 && start < end && end <= text.length) {
                            val excerpt = text.subSequence(start, end).toString()
                            if (excerpt.isNotBlank()) {
                                mode.finish()
                                if (item.itemId == ADD_NOTE) noteAction(excerpt) else highlightAction(start, end)
                            }
                        }
                        return true
                    }

                    override fun onDestroyActionMode(mode: ActionMode) {
                        if (selectionMode === mode) selectionMode = null
                    }
                }
            }
        },
        update = { view ->
            if (view.tag !== renderedText) {
                view.text = renderedText
                view.tag = renderedText
            }
            view.setTextColor(color)
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize.toFloat())
            val spacing = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, lineSpacing.toFloat(), view.resources.displayMetrics
            ).roundToInt()
            view.setLineSpacing(spacing.toFloat(), 1f)
        }
    )
}

private class ParagraphTextView(context: Context) : TextView(context) {
    var selectionMode: ActionMode? = null

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        val mode = selectionMode ?: return
        val item = mode.menu.findItem(HIGHLIGHT) ?: return
        if (item.title != highlightMenuTitle()) mode.invalidate()
    }

    fun highlightMenuTitle(): String {
        val start = minOf(selectionStart, selectionEnd)
        val end = maxOf(selectionStart, selectionEnd)
        val spans = text as? Spanned
        val hasHighlight = start >= 0 && start < end && spans != null && end <= spans.length &&
            spans.getSpans(start, end, BackgroundColorSpan::class.java).isNotEmpty()
        return if (hasHighlight) "取消畫重點" else "畫重點"
    }
}

private const val ADD_NOTE = 1
private const val HIGHLIGHT = 2
