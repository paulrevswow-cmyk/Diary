package app.dadsdiary.guide

import androidx.compose.ui.graphics.toPixelMap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuideRenderTest {
    @Test
    fun bundledGuideRendersBothPages() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pages = renderGuide(context)
        assertEquals(2, pages.size)
        pages.forEach { page ->
            assertEquals(1500, page.width)
            assertTrue("A4 shape", page.height in 2050..2150)
            // Something was drawn: not every pixel is plain white.
            val pixels = page.toPixelMap()
            val white = androidx.compose.ui.graphics.Color.White
            var inked = 0
            for (y in 0 until page.height step 10) for (x in 0 until page.width step 10) if (pixels[x, y] != white) inked++
            assertTrue("page has ink ($inked)", inked > 500)
        }
    }
}
