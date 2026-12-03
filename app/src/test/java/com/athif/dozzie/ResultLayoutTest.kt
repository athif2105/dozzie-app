package com.athif.dozzie

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultLayoutTest {

    // Screen: 360×800dp, safeTop=28dp, safeBottom=16dp
    private fun layout(
        cropW: Int   = 400,
        cropH: Int   = 200,
        textH: Float = 0f,
        screen: Pair<Float,Float> = 360f to 800f,
        safeTop: Float = 28f,
        safeBottom: Float = 16f,
    ) = computeResultLayout(
        screenWidthDp         = screen.first,
        screenHeightDp        = screen.second,
        safeTopDp             = safeTop,
        safeBottomDp          = safeBottom,
        cropWidthPx           = cropW,
        cropHeightPx          = cropH,
        textHeightDp          = textH,
    )

    @Test fun `card top equals safeTop plus 24dp`() {
        val l = layout()
        assertEquals(28f + 24f, l.cardTopDp, 0.01f)
    }

    @Test fun `square crop stays within 30pct screen height`() {
        val l = layout(cropW = 200, cropH = 200)
        assertTrue("card <= 30%", l.cardHeightDp <= 800f * 0.30f + 0.01f)
    }

    @Test fun `tiny crop gets minimum card height 60dp`() {
        val l = layout(cropW = 10, cropH = 1)
        assertTrue("min height", l.cardHeightDp >= 60f)
    }

    @Test fun veryWideCropAspectLessThan1() {
        val l = layout(cropW = 1200, cropH = 100)
        // natural height < 60dp minimum → minimum applies
        assertTrue("card >= 60dp minimum", l.cardHeightDp >= 60f)
        assertTrue("card <= 30% screen", l.cardHeightDp <= 800f * 0.30f + 0.01f)
    }

    @Test fun `very tall crop is capped at 30pct`() {
        val l = layout(cropW = 100, cropH = 2000)
        assertEquals(800f * 0.30f, l.cardHeightDp, 0.01f)
    }

    @Test fun `short text does not scroll`() {
        val l = layout(textH = 50f)
        assertFalse("no scroll for short text", l.textScrolls)
    }

    @Test fun `long text scrolls`() {
        val l = layout(textH = 9999f)
        assertTrue("scroll for long text", l.textScrolls)
    }

    @Test fun `large font scale does not clip sheet text area below 40dp`() {
        // fontScale 1.5 makes text tall; sheetTextMaxDp must stay >= 40dp
        val l = layout(textH = 9999f)
        assertTrue("text area >= 40dp", l.sheetTextMaxHeightDp >= 40f)
    }

    @Test fun `411dp wide screen — card wider, still capped at 30pct`() {
        val l = layout(screen = 411f to 891f, cropW = 300, cropH = 300)
        assertTrue("card <= 30%", l.cardHeightDp <= 891f * 0.30f + 0.01f)
    }

    @Test fun `zero-size crop falls back gracefully`() {
        val l = layout(cropW = 0, cropH = 0)
        assertTrue("card >= 60dp", l.cardHeightDp >= 60f)
    }
}
