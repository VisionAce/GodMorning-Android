package com.cxd.godmorning

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PastMessageView(
    reads: List<ReadData_v2>,
    currentThemeColor: Color,
    fontSize: Double,
    lineSpacing: Double,
    // 🌟 升級：新增這四個由最外層 MainScreen 統一管控的狀態與回呼
    trainNamePicker: String,
    yearPicker: String,
    onTrainNameChange: (String) -> Unit,
    onYearChange: (String) -> Unit
) {
    val context = LocalContext.current

    // 資料處理邏輯
    val filteredReads = remember(reads) {
        val currentDate = Date()
        val calendar = Calendar.getInstance().apply {
            time = currentDate
            add(Calendar.HOUR_OF_DAY, 12)
        }
        val updatedTime = calendar.time

        val pastReads = reads.filter { (it.ended_day ?: Date(0)) < updatedTime }

        val result = mutableListOf<ReadData_v2>()
        for (read in pastReads) {
            if (!(read.section_number.contains("第") || read.section_number.contains("週"))) continue
            if (read.section_number.contains(" ")) continue

            val existing = result.find { it.section_number == read.section_number && it.training_topic == read.training_topic }
            if (existing == null) {
                result.add(read)
            } else if ((read.created_day ?: Date(0)) > (existing.created_day ?: Date(0))) {
                result.remove(existing)
                result.add(read)
            }
        }
        result.sortedByDescending { it.created_day }
    }

    // 🌟 拔除原本寫在內部的 trainNamePicker 與 yearPicker，改由外部傳入

    var selectedRead by remember { mutableStateOf<ReadData_v2?>(null) }

    val topics = remember(filteredReads) { listOf("全部") + filteredReads.map { it.training_name }.distinct() }
    val years = remember(filteredReads) { listOf("全部") + filteredReads.map { it.training_year }.distinct() }

    val displayData = remember(trainNamePicker, yearPicker, filteredReads) {
        filteredReads.filter {
            (trainNamePicker == "全部" || it.training_name == trainNamePicker) &&
                    (yearPicker == "全部" || it.training_year == yearPicker)
        }.groupBy { it.training_topic }
    }

    if (selectedRead != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            ArticleView(
                read = selectedRead!!,
                currentThemeColor = currentThemeColor,
                fontSize = fontSize,
                lineSpacing = lineSpacing
            )

            SmallFloatingActionButton(
                onClick = { selectedRead = null },
                modifier = Modifier.padding(16.dp).align(Alignment.TopStart),
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                contentColor = currentThemeColor,
                shape = CircleShape
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 🌟 修正：將篩選變更回呼串接到外部的狀態修改器
                Box(modifier = Modifier.weight(1.5f)) {
                    FilterDropdown(label = "類別", options = topics, selected = trainNamePicker) { onTrainNameChange(it) }
                }
                Box(modifier = Modifier.weight(1f)) {
                    FilterDropdown(label = "年份", options = years, selected = yearPicker) { onYearChange(it) }
                }
            }

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                displayData.forEach { (topic, items) ->
                    item {
                        Text(
                            text = topic,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = currentThemeColor
                        )
                    }
                    items(items) { read ->
                        PastReadItem(
                            read = read,
                            themeColor = currentThemeColor,
                            onClick = { selectedRead = read }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterDropdown(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                .fillMaxWidth(),
            maxLines = 1,
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(
                fontSize = 14.sp,
                lineHeight = 14.sp
            )
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    onClick = { onSelect(option); expanded = false },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
        }
    }
}

@Composable
fun PastReadItem(read: ReadData_v2, themeColor: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PastTag(text = read.training_name, backgroundColor = themeColor)
                PastTag(text = read.training_year, backgroundColor = themeColor)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = read.section_number, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = read.section_name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray)
    }
}

@Composable
fun PastTag(text: String, backgroundColor: Color) {
    Surface(
        color = backgroundColor,
        shape = CircleShape,
        modifier = Modifier.height(22.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = text,
                fontSize = 10.sp,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}