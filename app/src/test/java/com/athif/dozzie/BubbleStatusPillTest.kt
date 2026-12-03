package com.athif.dozzie

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BubbleStatusPillTest {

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
}
