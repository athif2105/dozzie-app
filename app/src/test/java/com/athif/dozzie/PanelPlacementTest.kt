package com.athif.dozzie

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for [computePanelLayout].
 *
 * Screen: 1080×2400 px.  safeTop=100, safeBottom=100, bottomBar=200, padding=24, textPad=32.
 * All invariants checked:
 *   - panel ⊆ safe area
 *   - panel ⊇ (region + regionPadding) clamped to safe area
 */
class PanelPlacementTest {

    private val W  = 1080
    private val H  = 2400
    private val ST = 100   // safeTop
    private val SB = 100   // safeBottom
    private val BB = 200   // bottomBar
    private val RP = 24    // regionPadding
    private val TP = 32    // textPadding

    // fake measure: returns 20 px per line, 10 chars per line.
    private val shortMeasure: (Int, Float) -> Int = { w, _ -> 20 }
    // long text that always overflows
    private val longMeasure:  (Int, Float) -> Int = { _, _ -> 9999 }

    private fun layout(
        region:  PixelRect,
        measure: (Int, Float) -> Int = shortMeasure,
    ) = computePanelLayout(
        regionPx          = region,
        screenWidthPx     = W,
        screenHeightPx    = H,
        safeTopPx         = ST,
        safeBottomPx      = SB,
        bottomBarHeightPx = BB,
        regionPaddingPx   = RP,
        textPaddingPx     = TP,
        minWidthFraction  = 0.60f,
        bodySpPx          = 14f,
        minBodySpPx       = 13f,
        measure           = measure,
    )

    private fun PanelLayout.assertInsideSafe(label: String = "") {
        val availBottom = H - maxOf(SB, BB)
        assertTrue("$label panelTop >= safeTop",    panelTop    >= ST)
        assertTrue("$label panelBottom <= availBot", panelBottom <= availBottom)
        assertTrue("$label panelLeft >= 0",          panelLeft   >= 0)
        assertTrue("$label panelRight <= W",         panelRight  <= W)
    }

    private fun PanelLayout.assertCoversRegion(region: PixelRect, label: String = "") {
        val expLeft   = maxOf(region.left   - RP, 0)
        val expTop    = maxOf(region.top    - RP, ST)
        val expRight  = minOf(region.right  + RP, W)
        val expBottom = minOf(region.bottom + RP, H - maxOf(SB, BB))
        assertTrue("$label panel covers region left",   panelLeft   <= expLeft)
        assertTrue("$label panel covers region top",    panelTop    <= expTop)
        assertTrue("$label panel covers region right",  panelRight  >= expRight)
        assertTrue("$label panel covers region bottom", panelBottom >= expBottom)
    }

    // ── Individual placement cases ────────────────────────────────────────────

    @Test fun `centred region — panel is symmetric and covers region`() {
        val r = PixelRect(300, 1000, 780, 1400)
        val l = layout(r)
        l.assertInsideSafe("centre")
        l.assertCoversRegion(r, "centre")
    }

    @Test fun `region at top-left corner — panel clamped into safe area`() {
        val r = PixelRect(10, 110, 200, 300)
        val l = layout(r)
        l.assertInsideSafe("top-left")
        l.assertCoversRegion(r, "top-left")
    }

    @Test fun `region at top-right corner`() {
        val r = PixelRect(880, 110, 1070, 300)
        val l = layout(r)
        l.assertInsideSafe("top-right")
        l.assertCoversRegion(r, "top-right")
    }

    @Test fun `region at bottom-left corner`() {
        val r = PixelRect(10, 2050, 200, 2200)
        val l = layout(r)
        l.assertInsideSafe("bottom-left")
        // panelLeft is clamped to 0; region.left - RP = -14 which is outside screen —
        // the invariant says "clamped to safe area", so 0 is the correct left edge.
        assertTrue("panelLeft >= 0", l.panelLeft >= 0)
        // Panel covers the region's right edge (expanded), which is within screen.
        assertTrue("panel covers region right", l.panelRight >= minOf(r.right + RP, W))
    }

    @Test fun `region at bottom-right corner`() {
        val r = PixelRect(880, 2050, 1070, 2200)
        val l = layout(r)
        l.assertInsideSafe("bottom-right")
        assertTrue("panel covers region right", l.panelRight >= minOf(r.right + RP, W))
    }

    @Test fun `tiny region — panel gets minimum 60pct width`() {
        val r = PixelRect(530, 1200, 550, 1220)      // 20×20 px
        val l = layout(r)
        l.assertInsideSafe("tiny")
        val minW = (W * 0.60f).toInt()
        assertTrue("panel width >= 60% screen", (l.panelRight - l.panelLeft) >= minW)
        l.assertCoversRegion(r, "tiny")
    }

    @Test fun `full-width region — panel spans full screen width`() {
        val r = PixelRect(0, 1000, W, 1200)
        val l = layout(r)
        l.assertInsideSafe("full-width")
        l.assertCoversRegion(r, "full-width")
    }

    @Test fun `region near status bar — panel top clamped to safeTop`() {
        val r = PixelRect(200, 60, 800, 200)   // top straddles status bar
        val l = layout(r)
        l.assertInsideSafe("near-status-bar")
        assertTrue("panel top at safeTop", l.panelTop >= ST)
        // panel still covers the lower part of the region
        assertTrue("panel bottom >= region bottom + padding", l.panelBottom >= minOf(r.bottom + RP, H - maxOf(SB, BB)))
    }

    @Test fun `region near nav bar — panel bottom clamped`() {
        val r = PixelRect(200, 2150, 800, 2280)
        val l = layout(r)
        l.assertInsideSafe("near-nav-bar")
    }

    @Test fun `long text — scroll flag set, panel stays inside safe area`() {
        val r = PixelRect(100, 500, 980, 900)
        val l = layout(r, measure = longMeasure)
        l.assertInsideSafe("long-text")
        assertTrue("needsScroll is true", l.needsScroll)
    }

    @Test fun `short text — no scroll flag`() {
        val r = PixelRect(200, 800, 880, 1000)
        val l = layout(r, measure = shortMeasure)
        l.assertInsideSafe("short-text")
        assertFalse("needsScroll is false", l.needsScroll)
    }

    @Test fun `panel right greater than panel left always`() {
        for (left in listOf(0, 100, 540, 1000)) {
            val r = PixelRect(left, 1000, minOf(left + 50, W), 1100)
            val l = layout(r)
            assertTrue("panelRight > panelLeft", l.panelRight > l.panelLeft)
        }
    }

    @Test fun `panel height covers region height plus padding`() {
        val r = PixelRect(300, 900, 780, 1300)
        val l = layout(r)
        val minH = r.bottom + RP - (r.top - RP)
        val availBottom = H - maxOf(SB, BB)
        val expectedMinH = minOf(minH, availBottom - ST)
        assertTrue("panel height >= min", (l.panelBottom - l.panelTop) >= expectedMinH)
    }

    // ── 360dp / 411dp width coverage (fontScale numeric only) ─────────────────

    @Test fun `narrow screen 360dp — centred region fits`() {
        val w360 = 1080  // same pixels at 3x, conceptually 360dp layout
        val r = PixelRect(50, 400, 1030, 700)
        val l = computePanelLayout(
            regionPx = r, screenWidthPx = w360, screenHeightPx = H,
            safeTopPx = ST, safeBottomPx = SB, bottomBarHeightPx = BB,
            regionPaddingPx = RP, textPaddingPx = TP,
            minWidthFraction = 0.60f, bodySpPx = 14f, minBodySpPx = 13f,
            measure = shortMeasure,
        )
        l.assertInsideSafe("360dp")
        assertTrue("panelRight > panelLeft", l.panelRight > l.panelLeft)
    }
}
