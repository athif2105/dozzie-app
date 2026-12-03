package com.athif.dozzie

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BubbleStatusPillTest {

    // ── pillMaxWidthDp ────────────────────────────────────────────────────────

    @Test fun `pillMaxWidthDp caps at 260 on wide screens`() {
        assertEquals(260, pillMaxWidthDp(400))
        assertEquals(260, pillMaxWidthDp(360))  // 80% of 360 = 288 > 260 → cap
        assertEquals(260, pillMaxWidthDp(1000))
    }

    @Test fun `pillMaxWidthDp uses 80 percent on narrow screens`() {
        assertEquals(240, pillMaxWidthDp(300))  // 80% of 300 = 240 < 260
        assertEquals(192, pillMaxWidthDp(240))  // 80% of 240 = 192
    }

    @Test fun `pillMaxWidthDp result is always at most 260`() {
        for (w in 100..600) {
            assertTrue("pillMaxWidthDp($w) > 260", pillMaxWidthDp(w) <= 260)
        }
    }

    @Test fun `pillMaxWidthDp result is always at most 80 percent of screen`() {
        for (w in 100..600) {
            assertTrue("pillMaxWidthDp($w) > 80%", pillMaxWidthDp(w) <= (w * 0.8f).toInt())
        }
    }

    @Test fun `pillMaxWidthDp minimum screen still gives positive width`() {
        assertTrue(pillMaxWidthDp(96) > 0)
    }

    // ── pillTargetWidthDp ─────────────────────────────────────────────────────

    @Test fun `pillTargetWidthDp clamps to MIN when content is tiny`() {
        assertEquals(MIN_PILL_DP, pillTargetWidthDp(0, 260))
        assertEquals(MIN_PILL_DP, pillTargetWidthDp(40, 260))   // 40+28=68 < 96
    }

    @Test fun `pillTargetWidthDp adds padding when in mid range`() {
        assertEquals(128, pillTargetWidthDp(100, 260))  // 100+28=128
        assertEquals(188, pillTargetWidthDp(160, 260))  // 160+28=188
    }

    @Test fun `pillTargetWidthDp clamps to max when content is wide`() {
        assertEquals(260, pillTargetWidthDp(300, 260))  // 300+28=328 → clamp to 260
        assertEquals(260, pillTargetWidthDp(400, 260))
    }

    @Test fun `pillTargetWidthDp respects custom maxPillWidthDp`() {
        assertEquals(MIN_PILL_DP, pillTargetWidthDp(0,   192))  // 0+28=28 < 96 → MIN_PILL_DP
        assertEquals(192,         pillTargetWidthDp(200, 192))  // 200+28=228 → clamp to 192
    }

    // ── pillNeedsWrap ─────────────────────────────────────────────────────────

    @Test fun `pillNeedsWrap false when content fits`() {
        // maxContent = 260 - 28 = 232
        assertFalse(pillNeedsWrap(200, 260))
        assertFalse(pillNeedsWrap(232, 260))
    }

    @Test fun `pillNeedsWrap true when content exceeds max`() {
        assertTrue(pillNeedsWrap(233, 260))
        assertTrue(pillNeedsWrap(400, 260))
    }

    @Test fun `pillNeedsWrap respects custom max`() {
        // maxContent = 192 - 28 = 164
        assertFalse(pillNeedsWrap(164, 192))
        assertTrue(pillNeedsWrap(165, 192))
    }
}
