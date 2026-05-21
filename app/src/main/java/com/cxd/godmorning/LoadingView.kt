package com.cxd.godmorning

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun LoadingView(
    // 預設使用 iOS 經典的靛藍色 (Indigo)，也可以傳入你的 currentThemeColor
    color: Color = Color(0xFF4F46E5)
) {
    val infiniteTransition = rememberInfiniteTransition(label = "loading_ellipsis")

    // 🌟 還原 iOS .variableColor.iterative 特效：三個點點依序亮起、變暗
    val alpha1 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )

    val alpha2 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, delayMillis = 200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )

    val alpha3 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, delayMillis = 400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background), // 跟隨日夜模式底色
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 第一個點
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .alpha(alpha1)
                    .background(color = color, shape = CircleShape)
            )
            // 第二個點
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .alpha(alpha2)
                    .background(color = color, shape = CircleShape)
            )
            // 第三個點
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .alpha(alpha3)
                    .background(color = color, shape = CircleShape)
            )
        }
    }
}