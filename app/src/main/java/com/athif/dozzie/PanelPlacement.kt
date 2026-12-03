package com.athif.dozzie

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Placement result for the translation panel.
 *
 * All values are in physical pixels.
 *
 * [panelLeft/Top/Right/Bottom] is the full opaque panel rect (fully inside safe area).
 * [textLeft/Top/Right/Bottom]  is the text area inside the panel (panel minus padding).
 * [needsScroll] is true when the text measured taller than the available space.
 */
data class PanelLayout(
    val panelLeft:   Int,
    val panelTop:    Int,
    val panelRight:  Int,
    val panelBottom: Int,
    val textLeft:    Int,
    val textTop:     Int,
    val textRight:   Int,
    val textBottom:  Int,
    val needsScroll: Boolean,
)

/**
 * Computes the opaque translation panel placement given the circled region and safe insets.
 *
 * Rules (in priority order):
 *  1. The panel must cover the ENTIRE region including [regionPaddingPx] on every side.
 *  2. The panel is fully opaque — it must never clip, shrink below the region, or go outside
 *     the safe area.
 *  3. Minimum panel width is [minWidthFraction] * [screenWidthPx], horizontally centred on
 *     the region centre.
 *  4. Text is laid out at [bodySpPx] first; if the resulting height still overflows the
 *     available height, the font size is reduced to [minBodySpPx]; if it still overflows,
 *     [needsScroll] is set to true.
 *  5. If the text is shorter than the region height, the panel height equals the region
 *     height (so it still covers fully). Text is centred vertically inside the panel.
 *  6. The panel is clamped fully inside the safe area after all sizing is done.
 *
 * @param regionPx         The PixelRect of the circled region (in view/bitmap-mapped coords).
 * @param screenWidthPx    Physical screen width.
 * @param screenHeightPx   Physical screen height.
 * @param safeTopPx        Safe area inset from the top (status bar + cutout).
 * @param safeBottomPx     Safe area inset from the bottom (nav bar).
 * @param bottomBarHeightPx Height of the opaque bottom action bar.
 * @param regionPaddingPx  Extra padding around region to cover any bleed.
 * @param textPaddingPx    Padding inside the panel for text breathing room.
 * @param minWidthFraction Minimum panel width as fraction of screen width.
 * @param measure          Returns text height in px for a given (widthPx, fontSizePx).
 */
fun computePanelLayout(
    regionPx:          PixelRect,
    screenWidthPx:     Int,
    screenHeightPx:    Int,
    safeTopPx:         Int,
    safeBottomPx:      Int,
    bottomBarHeightPx: Int,
    regionPaddingPx:   Int = 0,
    textPaddingPx:     Int = 0,
    minWidthFraction:  Float = 0.60f,
    bodySpPx:          Float = 0f,
    minBodySpPx:       Float = 0f,
    measure:           (widthPx: Int, fontSizePx: Float) -> Int = { _, _ -> 0 },
): PanelLayout {
    // Available vertical space (between status bar and bottom bar / nav).
    val availTop    = safeTopPx
    val availBottom = screenHeightPx - max(safeBottomPx, bottomBarHeightPx)

    // Expand region by padding — this is the minimum panel coverage.
    val minLeft   = regionPx.left   - regionPaddingPx
    val minTop    = regionPx.top    - regionPaddingPx
    val minRight  = regionPx.right  + regionPaddingPx
    val minBottom = regionPx.bottom + regionPaddingPx

    // Minimum width rule: at least minWidthFraction of screen, centred on region centre.
    val minWidthPx = (screenWidthPx * minWidthFraction).roundToInt()
    val regionCentreX = (regionPx.left + regionPx.right) / 2
    var panelLeft  = min(minLeft, regionCentreX - minWidthPx / 2)
    var panelRight = max(minRight, regionCentreX + (minWidthPx + 1) / 2)

    // Clamp horizontally inside screen.
    panelLeft  = max(panelLeft,  0)
    panelRight = min(panelRight, screenWidthPx)

    val textWidth = max(1, (panelRight - panelLeft) - 2 * textPaddingPx)

    // Measure text height at body size, then min size.
    val textHeightBody = if (bodySpPx > 0f) measure(textWidth, bodySpPx) else 0
    val textHeightMin  = if (minBodySpPx > 0f && minBodySpPx < bodySpPx) measure(textWidth, minBodySpPx) else textHeightBody

    // Minimum panel height covers the region (expanded).
    val minPanelHeight = max(minBottom - minTop, 0)

    // Determine final text height and whether we need scroll.
    val availPanelHeight = max(0, availBottom - availTop - 2 * textPaddingPx)
    val needsScroll: Boolean
    val textHeight: Int
    when {
        textHeightBody <= availPanelHeight -> {
            textHeight  = textHeightBody
            needsScroll = false
        }
        textHeightMin <= availPanelHeight -> {
            textHeight  = textHeightMin
            needsScroll = false
        }
        else -> {
            textHeight  = availPanelHeight
            needsScroll = true
        }
    }

    // Panel height: at least minPanelHeight, at least textHeight + 2*padding, at most available.
    val desiredPanelHeight = max(minPanelHeight, textHeight + 2 * textPaddingPx)
    val clampedPanelHeight = min(desiredPanelHeight, availBottom - availTop)

    // Centre panel on region centre vertically, then clamp into safe area.
    val regionCentreY  = (minTop + minBottom) / 2
    var panelTop    = regionCentreY - clampedPanelHeight / 2
    var panelBottom = panelTop + clampedPanelHeight

    // Clamp into available vertical space.
    if (panelBottom > availBottom) {
        panelBottom = availBottom
        panelTop    = panelBottom - clampedPanelHeight
    }
    if (panelTop < availTop) {
        panelTop    = availTop
        panelBottom = min(panelTop + clampedPanelHeight, availBottom)
    }

    // Text rect inside panel (centred vertically when text is shorter).
    val innerHeight = panelBottom - panelTop - 2 * textPaddingPx
    val textActualHeight = min(textHeight, innerHeight)
    val textTopInset = if (!needsScroll) max(0, (innerHeight - textActualHeight) / 2) else 0
    val textLeft   = panelLeft   + textPaddingPx
    val textTop    = panelTop    + textPaddingPx + textTopInset
    val textRight  = panelRight  - textPaddingPx
    val textBottom = textTop + textActualHeight

    return PanelLayout(
        panelLeft   = panelLeft,
        panelTop    = panelTop,
        panelRight  = panelRight,
        panelBottom = panelBottom,
        textLeft    = textLeft,
        textTop     = textTop,
        textRight   = textRight,
        textBottom  = textBottom,
        needsScroll = needsScroll,
    )
}
