package com.cxd.godmorning

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageView(
    reads: List<ReadData_v2>,
    currentThemeColor: Color,
    fontSize: Double,
    lineSpacing: Double,
    modifier: Modifier = Modifier
) {
    var selectedWeek by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedTabIndex = reads.indexOfFirst { it.id == selectedWeek }.coerceAtLeast(0)

    Column(modifier.fillMaxSize()) {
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
            reads.forEachIndexed { index, read ->
                val isSelected = selectedTabIndex == index
                Tab(
                    selected = isSelected,
                    onClick = { selectedWeek = read.id },
                    text = {
                        Text(
                            text = read.section_number,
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
            val currentRead = reads.getOrNull(selectedTabIndex)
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
