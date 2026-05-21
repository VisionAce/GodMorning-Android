package com.cxd.godmorning

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppTab(
    val title: String,
    val icon: ImageVector
) {
    // 推薦使用 Rounded 系列，在主題色下視覺感更柔和
    ThisWeek("本週", Icons.Rounded.DateRange),
    PastWeek("已過", Icons.Rounded.History),
    Setting("設定", Icons.Rounded.Settings)
}