package com.athif.dozzie

import kotlin.math.ceil
import kotlin.math.floor

// ── Data classes ─────────────────────────────────────────────────────────────

/** Rectangle (in view/canvas px) where the bitmap is rendered. */
data class DstRect(
    val left:   Float,
    val top:    Float,
    val right:  Float,
    val bottom: Float,
) {
    val width:  Float get() = right  - left
    val height: Float get() = bottom - top
}

/** Pixel-perfect crop rectangle within the source bitmap. */
data class PixelRect(
    val left:   Int,
    val top:    Int,
    val right:  Int,
    val bottom: Int,
) {
    val width:  Int get() = right  - left
    val height: Int get() = bottom - top
}

/** Lightweight 2-D point that keeps CircleGeometry free of Compose/Android types. */
data class ViewPoint(val x: Float, val y: Float)

// ── Pure geometry — no Android / Compose dependencies ────────────────────────

/**
 * Computes where the captured bitmap should be rendered in view-space so that
 * bitmap pixel (0,0) aligns with display origin (0,0).
 *
 * When the view is positioned at ([windowOriginX],[windowOriginY]) inside the
 * display, bitmap (0,0) maps to view coordinate
 * (-windowOriginX, -windowOriginY).
 *
 * If the bitmap dimensions don't match the display (e.g. the user rotated the
 * phone after the capture consent), falls back to fit-centred so the preview
 * is still usable.
 */
fun computeDstRect(
    viewWidth:      Int,
    viewHeight:     Int,
    bitmapWidth:    Int,
    bitmapHeight:   Int,
    windowOriginX:  Int,
    windowOriginY:  Int,
    displayWidth:   Int,
    displayHeight:  Int,
): DstRect {
    // Happy path: bitmap exactly matches the display
    if (bitmapWidth == displayWidth && bitmapHeight == displayHeight) {
        return DstRect(
            left   = -windowOriginX.toFloat(),
            top    = -windowOriginY.toFloat(),
            right  = displayWidth.toFloat()  - windowOriginX,
            bottom = displayHeight.toFloat() - windowOriginY,
        )
    }
    // Fallback: fit-centred (rotation/mismatch)
    val scaleX = viewWidth.toFloat()  / bitmapWidth
    val scaleY = viewHeight.toFloat() / bitmapHeight
    val scale  = minOf(scaleX, scaleY)
    val dw     = bitmapWidth  * scale
    val dh     = bitmapHeight * scale
    val left   = (viewWidth  - dw) / 2f
    val top    = (viewHeight - dh) / 2f
    return DstRect(left = left, top = top, right = left + dw, bottom = top + dh)
}

/**
 * Converts a list of view-space stroke points to a cropped pixel rectangle
 * inside the source bitmap.
 *
 * Order of operations (matches the task spec):
 *  1. Bounding box of raw view-px points
 *  2. Minimum-size check (pre-padding, in view px)
 *  3. Add [paddingPx] on all four sides
 *  4. Map through the inverse of [dstRect] → bitmap px
 *  5. Floor/ceil for crisp pixel boundaries
 *  6. Clamp to [bitmapWidth] × [bitmapHeight]
 *  7. Return null if the clamped rect is empty
 *
 * Returns null for an empty [points] list, a scribble smaller than
 * [minSizePx] in either axis, or a region that maps entirely outside the bitmap.
 */
fun cropFromPoints(
    points:       List<ViewPoint>,
    dstRect:      DstRect,
    bitmapWidth:  Int,
    bitmapHeight: Int,
    paddingPx:    Float,
    minSizePx:    Float,
): PixelRect? {
    if (points.isEmpty()) return null

    var minX = Float.MAX_VALUE;  var maxX = -Float.MAX_VALUE
    var minY = Float.MAX_VALUE;  var maxY = -Float.MAX_VALUE
    for (p in points) {
        if (p.x < minX) minX = p.x;  if (p.x > maxX) maxX = p.x
        if (p.y < minY) minY = p.y;  if (p.y > maxY) maxY = p.y
    }

    // 2. Minimum-size check
    if ((maxX - minX) < minSizePx || (maxY - minY) < minSizePx) return null

    // 3. Pad
    minX -= paddingPx;  minY -= paddingPx
    maxX += paddingPx;  maxY += paddingPx

    // 4. Map view-px → bitmap-px through inverse of dstRect
    val dw = dstRect.width;  val dh = dstRect.height
    if (dw <= 0f || dh <= 0f) return null
    val scaleX = bitmapWidth.toFloat()  / dw
    val scaleY = bitmapHeight.toFloat() / dh
    val bLeft  = (minX - dstRect.left) * scaleX
    val bTop   = (minY - dstRect.top)  * scaleY
    val bRight = (maxX - dstRect.left) * scaleX
    val bBot   = (maxY - dstRect.top)  * scaleY

    // 5. Floor/ceil
    val l = floor(bLeft).toInt()
    val t = floor(bTop).toInt()
    val r = ceil(bRight).toInt()
    val b = ceil(bBot).toInt()

    // 6. Clamp
    val cl = l.coerceIn(0, bitmapWidth)
    val ct = t.coerceIn(0, bitmapHeight)
    val cr = r.coerceIn(0, bitmapWidth)
    val cb = b.coerceIn(0, bitmapHeight)

    // 7. Final validity
    return if (cr > cl && cb > ct) PixelRect(cl, ct, cr, cb) else null
}
