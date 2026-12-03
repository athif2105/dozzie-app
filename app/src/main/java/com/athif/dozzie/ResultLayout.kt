package com.athif.dozzie

import kotlin.math.roundToInt

/**
 * Sizing result for the Result screen crop card and sheet.
 *
 * All values are in dp (or logical pixels relative to the screen), computed by
 * [computeResultLayout] which is a pure function suitable for unit testing.
 */
data class ResultLayout(
    /** Card height in dp; driven by crop aspect ratio capped at [maxCardHeightFraction]. */
    val cardHeightDp: Float,
    /** Card top inset (safe-area top + 24dp). */
    val cardTopDp: Float,
    /** Max height for the scrollable text area inside the sheet, in dp. */
    val sheetTextMaxHeightDp: Float,
    /** True when the text area must scroll. */
    val textScrolls: Boolean,
)

/**
 * Pure sizing function for the Result layout.
 *
 * @param screenWidthDp       Logical screen width.
 * @param screenHeightDp      Logical screen height.
 * @param safeTopDp           Status bar + cutout height.
 * @param safeBottomDp        Navigation bar height.
 * @param cropWidthPx         Crop bitmap width in pixels.
 * @param cropHeightPx        Crop bitmap height in pixels.
 * @param sideMarginDp        Side margins for the card (default 20dp).
 * @param cardTopMarginDp     Gap below safe-area top (default 24dp).
 * @param maxCardHeightFraction Max fraction of screen height the card may use (default 0.30f).
 * @param sheetBottomMarginDp Gap above nav bar (default 24dp).
 * @param sheetTopPaddingDp   Sheet internal top padding (default 30dp).
 * @param grabberHeightDp     Grabber + its top margin (default 9+4 = 13dp).
 * @param iconRowHeightDp     Fixed height of the icon row (default 56dp).
 * @param cardSheetGapDp      Gap between card bottom and sheet top (default 12dp).
 * @param textHeightDp        Measured text height in dp (injectable for tests).
 */
fun computeResultLayout(
    screenWidthDp:        Float,
    screenHeightDp:       Float,
    safeTopDp:            Float,
    safeBottomDp:         Float,
    cropWidthPx:          Int,
    cropHeightPx:         Int,
    sideMarginDp:         Float = 20f,
    cardTopMarginDp:      Float = 24f,
    maxCardHeightFraction: Float = 0.30f,
    sheetBottomMarginDp:  Float = 24f,
    sheetTopPaddingDp:    Float = 30f,
    grabberHeightDp:      Float = 13f,
    iconRowHeightDp:      Float = 56f,
    cardSheetGapDp:       Float = 12f,
    textHeightDp:         Float = 0f,
): ResultLayout {
    val cardTopDp    = safeTopDp + cardTopMarginDp
    val cardWidthDp  = screenWidthDp - 2f * sideMarginDp

    // Card height: match crop aspect ratio, cap at maxCardHeightFraction of screen.
    val aspectRatio  = if (cropWidthPx > 0 && cropHeightPx > 0)
        cropHeightPx.toFloat() / cropWidthPx.toFloat() else 1f
    val naturalCardH = cardWidthDp * aspectRatio
    val maxCardH     = screenHeightDp * maxCardHeightFraction
    val cardHeightDp = naturalCardH.coerceAtMost(maxCardH).coerceAtLeast(60f)

    val cardBottomDp = cardTopDp + cardHeightDp
    val sheetTopDp   = cardBottomDp + cardSheetGapDp
    val sheetBottomDp = screenHeightDp - safeBottomDp - sheetBottomMarginDp
    val sheetHeightDp = (sheetBottomDp - sheetTopDp).coerceAtLeast(0f)

    // Available for text: sheet height minus grabber, top padding, icon row.
    val fixedOverheadDp  = grabberHeightDp + sheetTopPaddingDp + iconRowHeightDp
    val sheetTextMaxDp   = (sheetHeightDp - fixedOverheadDp).coerceAtLeast(40f)
    val textScrolls      = textHeightDp > sheetTextMaxDp

    return ResultLayout(
        cardHeightDp         = cardHeightDp,
        cardTopDp            = cardTopDp,
        sheetTextMaxHeightDp = sheetTextMaxDp,
        textScrolls          = textScrolls,
    )
}
