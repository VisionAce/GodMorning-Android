package com.cxd.godmorning

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

@Composable
internal fun HymnScorePager(
    repository: HymnRepository,
    pages: List<String>,
    pager: PagerState,
    zoomed: Boolean,
    modifier: Modifier = Modifier
) {
    val current = pager.currentPage
    // Keep the current page and its immediate neighbors ready for an interactive turn.
    val images = ((current - 1).coerceAtLeast(0)..(current + 1).coerceAtMost(pages.lastIndex))
        .associateWith { index ->
            key(pages[index], index) {
                val result by hymnQuery(pages[index]) { repository.score(pages[index]) }
                result
            }
        }
    val result = images[current]
    val bitmap = result?.getOrNull()
    val description = "譜頁 ${current + 1}，共 ${pages.size} 頁"
    Box(
        modifier.fillMaxSize().clipToBounds().background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !zoomed && pages.size > 1
        ) { }
        when {
            bitmap == null -> {
                if (result == null) CircularProgressIndicator() else Text("無法顯示譜頁", color = Color.Black)
            }
            zoomed -> key(current) { ZoomableScore(bitmap, description) }
            else -> {
                val curl = remember { ScoreCurl() }
                Canvas(Modifier.fillMaxSize().semantics { contentDescription = description }) {
                    val position = (pager.currentPage + pager.currentPageOffsetFraction)
                        .coerceIn(0f, pages.lastIndex.toFloat())
                    val first = floor(position).toInt()
                    val progress = position - first
                    val front = images[first]?.getOrNull()
                    val behind = images[first + 1]?.getOrNull()
                    if (progress > 0f && front != null && behind != null) {
                        curl.draw(this, front, behind, progress)
                    } else {
                        curl.drawPage(this, bitmap)
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableScore(bitmap: Bitmap, description: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var position by remember { mutableStateOf(Offset.Zero) }
    val aspectRatio = bitmap.height.toFloat() / bitmap.width
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }

    Canvas(
        Modifier.fillMaxSize().semantics { contentDescription = description }
            .pointerInput(bitmap) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val viewport = Size(size.width.toFloat(), size.height.toFloat())
                    val oldSize = scoreSize(viewport, aspectRatio, scale)
                    val oldPosition = position.clampedTo(viewport, oldSize)
                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                    val newSize = scoreSize(viewport, aspectRatio, newScale)
                    val anchoredPosition = centroid - (centroid - oldPosition) * (newScale / scale)
                    position = (anchoredPosition + pan).clampedTo(viewport, newSize)
                    scale = newScale
                }
            }
    ) {
        val imageSize = scoreSize(size, aspectRatio, scale)
        val origin = position.clampedTo(size, imageSize)
        drawIntoCanvas {
            it.nativeCanvas.drawBitmap(
                bitmap, null,
                RectF(origin.x, origin.y, origin.x + imageSize.width, origin.y + imageSize.height),
                paint
            )
        }
    }
}

private fun scoreSize(viewport: Size, aspectRatio: Float, scale: Float): Size {
    val width = viewport.width * scale
    return Size(width, width * aspectRatio)
}

private fun Offset.clampedTo(viewport: Size, image: Size): Offset = Offset(
    x.coerceIn((viewport.width - image.width).coerceAtMost(0f), 0f),
    y.coerceIn((viewport.height - image.height).coerceAtMost(0f), 0f)
)

private fun fitBounds(bitmap: Bitmap, viewport: Size): RectF {
    val scale = min(viewport.width / bitmap.width, viewport.height / bitmap.height)
    val width = bitmap.width * scale
    val height = bitmap.height * scale
    val left = (viewport.width - width) / 2
    val top = (viewport.height - height) / 2
    return RectF(left, top, left + width, top + height)
}

private class ScoreCurl {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val vertices = FloatArray((MESH_COLUMNS + 1) * 4)
    private val colors = IntArray((MESH_COLUMNS + 1) * 2)

    fun drawPage(scope: DrawScope, bitmap: Bitmap) = with(scope) {
        drawIntoCanvas { it.nativeCanvas.drawBitmap(bitmap, null, fitBounds(bitmap, size), paint) }
    }

    fun draw(scope: DrawScope, front: Bitmap, behind: Bitmap, progress: Float) = with(scope) {
        drawPage(this, behind)
        val bounds = fitBounds(front, size)
        val width = bounds.width()
        val fold = width * (1f - progress)
        val radius = width * min(0.09f, min(progress, 1f - progress) * 0.35f)
        if (radius <= 0f) return@with

        val edge = bounds.left + fold + radius
        val shadowWidth = radius * 0.65f
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent), edge, edge + shadowWidth
            ),
            topLeft = Offset(edge, bounds.top),
            size = Size(shadowWidth, bounds.height())
        )
        // Wrap the turning edge around a cylinder. Past half a rotation the sheet
        // folds back over itself, revealing the next page beneath it.
        for (column in 0..MESH_COLUMNS) {
            val x = width * column / MESH_COLUMNS
            val distance = (x - fold).coerceAtLeast(0f)
            val angle = min(distance / radius, PI.toFloat())
            val curledX = if (x <= fold) x else fold + radius * sin(angle) -
                (distance - radius * PI.toFloat()).coerceAtLeast(0f)
            val depth = radius * (1f - cos(angle))
            val perspective = depth * 0.20f
            val brightness = (255 - depth / radius * 21f).toInt()
            val tint = android.graphics.Color.rgb(brightness, brightness, brightness)
            for (row in 0..1) {
                val point = row * (MESH_COLUMNS + 1) + column
                vertices[point * 2] = bounds.left + curledX
                vertices[point * 2 + 1] = if (row == 0) bounds.top - perspective else bounds.bottom + perspective
                colors[point] = tint
            }
        }
        drawIntoCanvas {
            it.nativeCanvas.drawBitmapMesh(front, MESH_COLUMNS, 1, vertices, 0, colors, 0, paint)
        }
    }

    private companion object {
        const val MESH_COLUMNS = 64
    }
}
