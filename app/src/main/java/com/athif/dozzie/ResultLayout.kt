package com.athif.dozzie

/**
 * Sizing result for the Result screen sheet and input pill.
 * All values are in dp, computed by [computeResultLayout] (pure, unit-testable).
 */
data class ResultLayout(
    /** Maximum height for the sheet in dp. */
    val sheetMaxHeightDp: Float,
    /** Max height for the scrollable text area inside the sheet, in dp. */
    val sheetTextMaxHeightDp: Float,
    /** True when the text area must scroll. */
    val textScrolls: Boolean,
    /** Bottom edge of the sheet measured from screen top (dp). */
    val sheetBottomFromTopDp: Float,
    /** Top edge of the input pill measured from screen top (dp). */
    val inputPillTopFromTopDp: Float,
)

/**
 * Pure sizing function for the Result layout (no crop card).
 *
 * Layout from bottom up:
 *   nav inset → [pillBottomMarginDp] → 60dp input pill → [sheetPillGapDp] → sheet (≤70% height)
 *
 * @param screenWidthDp         Logical screen width.
 * @param screenHeightDp        Logical screen height.
 * @param safeTopDp             Status bar + cutout height.
 * @param safeBottomDp          Navigation bar height.
 * @param textHeightDp          Measured text height in dp (injectable for tests).
 * @param pillHeightDp          Input pill height (default 60dp).
 * @param pillBottomMarginDp    Gap between nav bar bottom and pill bottom (default 28dp).
 * @param sheetPillGapDp        Gap between sheet bottom and pill top (default 12dp).
 * @param maxSheetFraction      Max fraction of screen height the sheet may use (default 0.70).
 * @param fixedSheetOverheadDp  Grabber + padding + icon row overhead inside the sheet (default 120dp).
 */
fun computeResultLayout(
    screenWidthDp:        Float,
    screenHeightDp:       Float,
    safeTopDp:            Float,
    safeBottomDp:         Float,
    textHeightDp:         Float = 0f,
    pillHeightDp:         Float = 60f,
    pillBottomMarginDp:   Float = 28f,
    sheetPillGapDp:       Float = 12f,
    maxSheetFraction:     Float = 0.70f,
    fixedSheetOverheadDp: Float = 120f,
): ResultLayout {
    val inputPillTopFromTopDp = screenHeightDp - safeBottomDp - pillBottomMarginDp - pillHeightDp
    val sheetBottomFromTopDp  = inputPillTopFromTopDp - sheetPillGapDp
    val sheetMaxByFraction    = screenHeightDp * maxSheetFraction
    val sheetMaxHeightDp      = sheetMaxByFraction
        .coerceAtMost(sheetBottomFromTopDp)
        .coerceAtLeast(80f)
    val textAreaMaxDp = (sheetMaxHeightDp - fixedSheetOverheadDp).coerceAtLeast(40f)
    val textScrolls   = textHeightDp > textAreaMaxDp
    return ResultLayout(
        sheetMaxHeightDp      = sheetMaxHeightDp,
        sheetTextMaxHeightDp  = textAreaMaxDp,
        textScrolls           = textScrolls,
        sheetBottomFromTopDp  = sheetBottomFromTopDp,
        inputPillTopFromTopDp = inputPillTopFromTopDp,
    )
}
