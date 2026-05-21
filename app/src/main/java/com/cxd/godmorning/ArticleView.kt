package com.cxd.godmorning

import androidx.compose.animation.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
    currentThemeColor: Color, // 🌟 升級：直接接收外部固定好的主題色，完美去閃爍！
    fontSize: Double,         // 🌟 新增：接收字級設定，往下傳遞給內文
    lineSpacing: Double       // 🌟 新增：接收行距設定，往下傳遞給內文
) {
    // 🌟 刪除原本內部的 settingsManager、themeColorHex 與變數解析，改由外部徹底掌控單一水源

    val days = remember(read) {
        val list = mutableListOf("綱要")
        list.addAll(read.day_messages.map { it.day })
        list
    }

    var selectedDayIndex by remember { mutableIntStateOf(0) }
    val currentDayPicker = days.getOrNull(selectedDayIndex) ?: "綱要"

    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    // 當切換標籤時，自動回到文章頂部
    LaunchedEffect(selectedDayIndex) {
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

            // 天數切換器 (晶片樣式)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // 「綱要」晶片
                FilterChip(
                    selected = selectedDayIndex == 0,
                    onClick = { selectedDayIndex = 0 },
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
                            onClick = { selectedDayIndex = actualIndex },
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
                currentThemeColor = currentThemeColor,
                fontSize = fontSize,
                lineSpacing = lineSpacing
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
}