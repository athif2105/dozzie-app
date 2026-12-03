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

    // ── pillHeightDp ──────────────────────────────────────────────────────────

    @Test fun `pillHeightDp minimum is 40dp`() {
        assertEquals(40, pillHeightDp(0))
        assertEquals(40, pillHeightDp(10))  // 10+20=30 < 40 → 40
        assertEquals(40, pillHeightDp(20))  // 20+20=40 → 40
    }

    @Test fun `pillHeightDp grows above 40dp for tall text`() {
        assertEquals(45, pillHeightDp(25))  // 25+20=45
        assertEquals(50, pillHeightDp(30))  // 30+20=50
    }

    // ── computePillDims — regression guard ───────────────────────────────────
    // These tests cover every status string with synthetic pixel measurements that
    // approximate Nunito 13sp at fontScale 1.0 (density 2.0) and 1.15 (density 2.0, capped).
    // Key invariants: pillHeight >= textHeight + 2×V_PAD, pillWidth >= textWidth + 2×H_PAD.

    // Approximate measured sizes at density=2.0 for Nunito 13sp (1.35× lineHeight):
    //   fontScale 1.0  → 13sp ≈ 26px wide per char, lineHeight ≈ 36px (18dp)
    //   fontScale 1.15 → textHeightPx ≈ 41px (21dp)
    // Widths are illustrative; exact values depend on font; invariants must hold regardless.

    private val density10 = 2.0f   // fontScale 1.0, pixel density 2.0
    private val density115 = 2.0f  // fontScale 1.15 — same hardware density

    // textHeightPx at 1.35× lineHeight: 1.0→36px, 1.15→41px
    private val h10px  = 36
    private val h115px = 41

    private fun checkInvariants(dims: PillDims, textWidthPx: Int, textHeightPx: Int, density: Float) {
        val textWidthDp  = kotlin.math.ceil(textWidthPx / density.toDouble()).toInt()
        val textHeightDp = kotlin.math.ceil(textHeightPx / density.toDouble()).toInt()
        // pill height ≥ textHeight + 2×V_PAD
        assertTrue("pillH ${dims.pillHeightDp} < textH $textHeightDp + ${2*V_PAD_DP}",
            dims.pillHeightDp >= textHeightDp + 2 * V_PAD_DP)
        // pill height ≥ MIN
        assertTrue("pillH ${dims.pillHeightDp} < $MIN_PILL_HEIGHT_DP", dims.pillHeightDp >= MIN_PILL_HEIGHT_DP)
        // pill width ≥ textWidth + slack + 2×H_PAD (for 1-line; skip for 2-line wrap)
        if (!dims.is2Line) {
            assertTrue("pillW ${dims.pillWidthDp} < textW $textWidthDp + ${2*H_PAD_DP} + 2",
                dims.pillWidthDp >= textWidthDp + 2 * H_PAD_DP + 2)
        }
    }

    // "Reading the text..." ≈ 150px wide at scale 1.0
    @Test fun `computePillDims Reading the text at 1_0`() {
        val d = computePillDims(textWidthPx=150, textHeightPx=h10px, hasDot=false, maxPillWidthDp=260, densityPpd=density10)
        checkInvariants(d, 150, h10px, density10)
    }
    @Test fun `computePillDims Reading the text at 1_15`() {
        val d = computePillDims(textWidthPx=172, textHeightPx=h115px, hasDot=false, maxPillWidthDp=260, densityPpd=density115)
        checkInvariants(d, 172, h115px, density115)
    }

    // "Still reading, long text..." ≈ 240px wide at scale 1.0
    @Test fun `computePillDims Still reading at 1_0`() {
        val d = computePillDims(textWidthPx=240, textHeightPx=h10px, hasDot=false, maxPillWidthDp=260, densityPpd=density10)
        checkInvariants(d, 240, h10px, density10)
    }
    @Test fun `computePillDims Still reading at 1_15`() {
        val d = computePillDims(textWidthPx=276, textHeightPx=h115px, hasDot=false, maxPillWidthDp=260, densityPpd=density115)
        // Likely 2-line at 1.15
        checkInvariants(d, 276, h115px, density115)
    }

    // "Almost there..." ≈ 140px wide at scale 1.0
    @Test fun `computePillDims Almost there at 1_0`() {
        val d = computePillDims(textWidthPx=140, textHeightPx=h10px, hasDot=false, maxPillWidthDp=260, densityPpd=density10)
        checkInvariants(d, 140, h10px, density10)
    }

    // "Translation ready" (with dot) ≈ 160px wide at scale 1.0
    @Test fun `computePillDims Translation ready at 1_0`() {
        val d = computePillDims(textWidthPx=160, textHeightPx=h10px, hasDot=true, maxPillWidthDp=260, densityPpd=density10)
        checkInvariants(d, 160, h10px, density10)
        // dot+gap adds 16dp to content width
        assertTrue(d.pillWidthDp >= kotlin.math.ceil(160/density10.toDouble()).toInt() + 2 + DOT_SIZE_DP + DOT_GAP_DP + 2*H_PAD_DP)
    }

    // "Couldn't read that, tap to retry" — fits 1-line at scale 1.0 (232dp max content; ~170dp text)
    @Test fun `computePillDims Couldnt read at 1_0`() {
        val d = computePillDims(textWidthPx=340, textHeightPx=h10px, hasDot=false, maxPillWidthDp=260, densityPpd=density10)
        checkInvariants(d, 340, h10px, density10)
    }

    // 2-line wrapping triggers when text width exceeds maxContent = 232dp (464px at density 2.0)
    @Test fun `computePillDims is2Line when text exceeds max content width`() {
        val d = computePillDims(textWidthPx=480, textHeightPx=h10px, hasDot=false, maxPillWidthDp=260, densityPpd=density10)
        // 480/2 + 2 = 242dp > 232dp → is2Line
        assertTrue("expected is2Line for 480px text", d.is2Line)
        assertEquals(260, d.pillWidthDp)  // 2-line uses max pill width
    }

    // "Server waking up — tap to retry" ≈ 300px wide at scale 1.0
    @Test fun `computePillDims Server waking at 1_0`() {
        val d = computePillDims(textWidthPx=300, textHeightPx=h10px, hasDot=false, maxPillWidthDp=260, densityPpd=density10)
        checkInvariants(d, 300, h10px, density10)
    }

    // "No connection — tap to retry" ≈ 270px wide at scale 1.0
    @Test fun `computePillDims No connection at 1_0`() {
        val d = computePillDims(textWidthPx=270, textHeightPx=h10px, hasDot=false, maxPillWidthDp=260, densityPpd=density10)
        checkInvariants(d, 270, h10px, density10)
    }
}
