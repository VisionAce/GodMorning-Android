package com.cxd.godmorning

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer // 🌟 1. 導入關鍵的選取容器
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun DayMessageView(
    read: ReadData_v2,
    dayPicker: String,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    currentThemeColor: Color,
    fontSize: Double,
    lineSpacing: Double
) {
    val context = LocalContext.current
    val settingsManager = remember { SettingsManager(context) }
    val coroutineScope = rememberCoroutineScope()

    // 本地暫存的字體大小 (手勢縮放即時反應)
    var currentFontSize by remember(fontSize) { mutableDoubleStateOf(fontSize) }

    // 實作雙指縮放手勢
    val transformableState = rememberTransformableState { zoomChange, _, _ ->
        val newSize = (currentFontSize * zoomChange).coerceIn(18.0, 50.0)
        currentFontSize = newSize
        coroutineScope.launch { settingsManager.saveFontSize(newSize) }
    }

    // 將內容組合成一段長字串
    val contentText = remember(read, dayPicker) {
        val builder = StringBuilder()
        if (dayPicker == "綱要") {
            read.outline.forEach { data ->
                val startIndex = data.context.indexOfFirst { it.contains("詩歌：") }.takeIf { it >= 0 } ?: 0
                for (i in startIndex until data.context.size) {
                    builder.append(data.context[i]).append("\n\n")
                }
            }
        } else {
            read.day_messages.find { it.day == dayPicker }?.data?.forEach { page ->
                val startIndex = page.context.indexOfFirst { it.contains("晨興餧養") }.takeIf { it >= 0 } ?: 0
                for (i in startIndex until page.context.size) {
                    builder.append(page.context[i]).append("\n\n")
                }
            }
        }
        builder.toString()
    }

    // 可以滾動的內文區塊
    Column(
        modifier = modifier
            .fillMaxSize()
            .transformable(state = transformableState)
            .verticalScroll(state = scrollState)
            .padding(16.dp)
    ) {
        // 🌟 2. 核心修正：用 SelectionContainer 包裹 Text
        // 這樣裡面的文字就會自動獲得「長按選取」與「複製」的能力！
        SelectionContainer {
            Text(
                text = contentText,
                fontSize = currentFontSize.sp,
                lineHeight = (currentFontSize + lineSpacing).sp
            )
        }
    }
}