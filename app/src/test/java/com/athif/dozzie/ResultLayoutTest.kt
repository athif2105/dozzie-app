package com.athif.dozzie

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultLayoutTest {

    // Screen: 360×800dp, safeTop=28dp, safeBottom=16dp
    private fun layout(
        textH: Float = 0f,
        screen: Pair<Float, Float> = 360f to 800f,
        safeTop: Float = 28f,
        safeBottom: Float = 16f,
    ) = computeResultLayout(
        screenWidthDp  = screen.first,
        screenHeightDp = screen.second,
        safeTopDp      = safeTop,
        safeBottomDp   = safeBottom,
        textHeightDp   = textH,
    )

    @Test fun `input pill top equals screen minus nav minus margin minus pill height`() {
        val l = layout()
        // safeBottom=16, pillBottomMargin=28, pillHeight=60 → pillTop = 800-16-28-60 = 696
        assertEquals(800f - 16f - 28f - 60f, l.inputPillTopFromTopDp, 0.01f)
    }

    @Test fun `sheet bottom is pill top minus gap`() {
        val l = layout()
        // pillTop=696, sheetPillGap=12 → sheetBottom=684
        assertEquals(l.inputPillTopFromTopDp - 12f, l.sheetBottomFromTopDp, 0.01f)
    }

    @Test fun `sheet max height does not exceed 70pct of screen`() {
        val l = layout()
        assertTrue("sheet <= 70%", l.sheetMaxHeightDp <= 800f * 0.70f + 0.01f)
    }

    @Test fun `sheet max height does not exceed sheet bottom from top`() {
        val l = layout()
        assertTrue("sheet <= sheetBottom", l.sheetMaxHeightDp <= l.sheetBottomFromTopDp + 0.01f)
    }

    @Test fun `short text does not scroll`() {
        val l = layout(textH = 50f)
        assertFalse("no scroll for short text", l.textScrolls)
    }

    @Test fun `long text scrolls`() {
        val l = layout(textH = 9999f)
        assertTrue("scroll for long text", l.textScrolls)
    }

    @Test fun `text area never below 40dp`() {
        val l = layout(textH = 9999f)
        assertTrue("text area >= 40dp", l.sheetTextMaxHeightDp >= 40f)
    }

    @Test fun `411dp wide screen — layout consistent`() {
        val l = layout(screen = 411f to 891f)
        assertTrue("sheet <= 70%", l.sheetMaxHeightDp <= 891f * 0.70f + 0.01f)
        assertTrue("sheet <= sheetBottom", l.sheetMaxHeightDp <= l.sheetBottomFromTopDp + 0.01f)
    }

    @Test fun `small screen 360x640dp still produces usable layout`() {
        val l = layout(screen = 360f to 640f, safeTop = 24f, safeBottom = 48f)
        assertTrue("sheet >= 80dp minimum", l.sheetMaxHeightDp >= 80f)
        assertTrue("text area >= 40dp", l.sheetTextMaxHeightDp >= 40f)
        assertTrue("inputPillTop > 0", l.inputPillTopFromTopDp > 0f)
    }

    @Test fun `input pill always above nav bar`() {
        val l = layout(safeBottom = 48f)
        // pillTop < screenH - safeBottom
        assertTrue("pill above nav", l.inputPillTopFromTopDp < 800f - 48f)
    }
}
