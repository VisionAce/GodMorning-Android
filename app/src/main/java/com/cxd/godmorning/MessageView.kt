package com.cxd.godmorning

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageView(
    reads: List<ReadData_v2>,
    currentThemeColor: Color,
    fontSize: Double,
    lineSpacing: Double,
    isSyncing: Boolean = false // 🌟 新增：接收外部傳入的「是否正在背景同步網路」狀態
) {
    // 1. 完全對應 iOS 的 uniqueReads 邏輯
    val uniqueReads = remember(reads) {
        val currentDate = Date()
        val calendar = Calendar.getInstance().apply {
            time = currentDate
            add(Calendar.HOUR_OF_DAY, 12)
        }
        val updatedTime = calendar.time

        // A. 時間過濾
        val timeFilteredReads = reads.filter { read ->
            val startedDay = read.started_day ?: Date(0)
            val endedDay = read.ended_day ?: Date(Long.MAX_VALUE)
            endedDay > updatedTime && startedDay < updatedTime
        }

        // B. 去重邏輯
        val result = mutableListOf<ReadData_v2>()
        for (read in timeFilteredReads) {
            if (!(read.section_number.contains("第") || read.section_number.contains("週"))) continue
            if (read.section_number.contains(" ")) continue

            if (result.isEmpty()) {
                result.add(read)
            } else {
                var readExist = false
                val iterator = result.listIterator()
                while (iterator.hasNext()) {
                    val r = iterator.next()
                    if (read.section_number == r.section_number && read.training_topic == r.training_topic) {
                        readExist = true
                        if ((read.created_day ?: Date(0)) > (r.created_day ?: Date(0))) {
                            iterator.remove()
                            iterator.add(read)
                        }
                    }
                }
                if (!readExist) {
                    result.add(read)
                }
            }
        }
        result.toList()
    }

    val weeks = uniqueReads.map { it.section_number }
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (uniqueReads.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                // 🌟 核心修正：如果本週資料空了，但網路「還在同步中」，就繼續展示優雅的 Loading 動畫！
                if (isSyncing) {
                    LoadingView(color = currentThemeColor)
                } else {
                    // 只有當網路完全同步結束、塵埃落定後，依然沒有本週資料，才顯示提示文字
                    Text(
                        text = "沒有資料\n\n請耐心等待資料載入及更新，或開啟網路後重啟App，謝謝～",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(32.dp)
                    )
                }
            }
        } else {
            // 週次切換器
            SecondaryScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                edgePadding = 16.dp,
                modifier = Modifier.fillMaxWidth(),
                indicator = {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(selectedTabIndex),
                        color = currentThemeColor
                    )
                }
            ) {
                weeks.forEachIndexed { index: Int, weekText: String ->
                    val isSelected = selectedTabIndex == index
                    Tab(
                        selected = isSelected,
                        onClick = { selectedTabIndex = index },
                        text = {
                            Text(
                                text = weekText,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        selectedContentColor = currentThemeColor,
                        unselectedContentColor = Color.Gray
                    )
                }
            }

            // 下方顯示文章內容
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val currentRead = uniqueReads.getOrNull(selectedTabIndex)
                if (currentRead != null) {
                    ArticleView(
                        read = currentRead,
                        currentThemeColor = currentThemeColor,
                        fontSize = fontSize,
                        lineSpacing = lineSpacing
                    )
                }
            }
        }
    }
}