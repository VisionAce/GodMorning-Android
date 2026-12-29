package com.cxd.godmorning

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppTab(
    val title: String,
    val icon: ImageVector
) {
    PastWeek("已過", Icons.Rounded.History),
    Hymns("詩歌", Icons.Rounded.MusicNote),
    ThisWeek("本週", Icons.Rounded.DateRange),
    Notes("筆記", Icons.Rounded.EditNote),
    Setting("設定", Icons.Rounded.Settings)
}