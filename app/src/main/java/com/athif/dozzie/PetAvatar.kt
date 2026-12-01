package com.athif.dozzie

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.hypot

/**
 * Bounds of a pet's head in its 512-unit drawing viewbox: the outermost ear
 * edges left/right, the top of the highest ear, and the bottom of the chin.
 */
internal data class HeadBounds(
    val left: Float,
    val right: Float,
    val top: Float,
    val chin: Float,
)

/** Head diagonal occupies this fraction of the circle's diameter. */
private const val HEAD_FILL = 0.90f

/**
 * Centres a head inside the canvas and scales it so its bounding box fits
 * inside the inscribed circle with room to spare. Fitting by the box's
 * diagonal (not its width or height) is what guarantees no ear or chin can
 * ever be clipped by a circular avatar.
 */
internal fun DrawScope.drawHeadInCircle(
    bounds: HeadBounds,
    fill: Float = HEAD_FILL,
    content: DrawScope.() -> Unit,
) {
    val w    = bounds.right - bounds.left
    val h    = bounds.chin - bounds.top
    val diag = hypot(w, h)
    val s    = size.minDimension * fill / diag
    val cx   = (bounds.left + bounds.right) / 2f
    val cy   = (bounds.top + bounds.chin) / 2f

    withTransform({
        translate(size.width / 2f - cx * s, size.height / 2f - cy * s)
        scale(s, s, pivot = Offset.Zero)
    }) { content() }
}
