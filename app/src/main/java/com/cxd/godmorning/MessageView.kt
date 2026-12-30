package com.cxd.godmorning

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.text.style.TextOverflow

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

    val currentRead = reads.getOrNull(selectedTabIndex) ?: return
    val weekState = rememberSaveableStateHolder()
    val weekScroll = rememberScrollState()
    Box(modifier.fillMaxSize()) {
        weekState.SaveableStateProvider(currentRead.id) {
            ArticleView(
                read = currentRead,
                currentThemeColor = currentThemeColor,
                fontSize = fontSize,
                lineSpacing = lineSpacing,
                weekSelector = {
                    SecondaryScrollableTabRow(
                        selectedTabIndex = selectedTabIndex,
                        edgePadding = 16.dp,
                        scrollState = weekScroll,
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
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                selectedContentColor = currentThemeColor.forTextOn(MaterialTheme.colorScheme.surface),
                                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        }
    }
}
