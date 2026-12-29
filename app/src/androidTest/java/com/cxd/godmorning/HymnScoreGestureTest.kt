package com.cxd.godmorning

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HymnScoreGestureTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun readingGesturesMoveAndScaleTheScoreWithoutTurningPages() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = HymnRepository(context)
        val pages = requireNotNull(repository.detail(HymnCatalog.Supplement, "861")).pages
        val readingMode = mutableStateOf(true)
        compose.setContent {
            val pager = rememberPagerState { pages.size }
            HymnScorePager(repository, pages, pager, zoomed = readingMode.value)
        }

        val firstPage = "譜頁 1，共 2 頁"
        waitForPage(firstPage)
        val score = compose.onNodeWithContentDescription(firstPage)
        val initial = score.samplePixels()
        score.performTouchInput {
            val near = Offset(width * 0.08f, 0f)
            val far = Offset(width * 0.28f, 0f)
            pinch(center - near, center - far, center + near, center + far)
        }
        val zoomed = score.samplePixels()
        assertTrue("Pinching should magnify the score", initial != zoomed)
        score.performTouchInput { swipeUp() }
        assertTrue("Dragging a magnified score should scroll it", zoomed != score.samplePixels())
        score.performTouchInput { swipeLeft() }
        score.assertExists()

        compose.runOnIdle { readingMode.value = false }
        score.performTouchInput { swipeLeft() }
        waitForPage("譜頁 2，共 2 頁")
    }

    private fun waitForPage(label: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun SemanticsNodeInteraction.samplePixels(): List<Int> {
        val pixels = captureToImage().toPixelMap()
        return buildList {
            for (y in 1..24) {
                for (x in 1..24) {
                    add(pixels[x * pixels.width / 25, y * pixels.height / 25].toArgb())
                }
            }
        }
    }
}
