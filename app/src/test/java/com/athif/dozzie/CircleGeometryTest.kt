package com.athif.dozzie

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CircleGeometryTest {

    // ── computeDstRect ────────────────────────────────────────────────────────

    @Test
    fun `zero origin bitmap equals display returns rect starting at origin`() {
        val r = computeDstRect(
            viewWidth = 1080, viewHeight = 2340,
            bitmapWidth = 1080, bitmapHeight = 2340,
            windowOriginX = 0, windowOriginY = 0,
            displayWidth = 1080, displayHeight = 2340,
        )
        assertEquals(0f, r.left,   0.1f)
        assertEquals(0f, r.top,    0.1f)
        assertEquals(1080f, r.right,  0.1f)
        assertEquals(2340f, r.bottom, 0.1f)
    }

    @Test
    fun `non-zero window origin shifts rect by negative offset`() {
        val r = computeDstRect(
            viewWidth = 1080, viewHeight = 2340,
            bitmapWidth = 1080, bitmapHeight = 2340,
            windowOriginX = 10, windowOriginY = 24,
            displayWidth = 1080, displayHeight = 2340,
        )
        assertEquals(-10f, r.left, 0.1f)
        assertEquals(-24f, r.top,  0.1f)
    }

    @Test
    fun `bitmap size differs from display falls back to fit centred`() {
        // Bitmap is 540x1170 (half screen), view is 1080x2340
        val r = computeDstRect(
            viewWidth = 1080, viewHeight = 2340,
            bitmapWidth = 540, bitmapHeight = 1170,
            windowOriginX = 0, windowOriginY = 0,
            displayWidth = 1080, displayHeight = 2340,
        )
        // Scale = min(1080/540, 2340/1170) = 2 → dst fills whole view
        assertEquals(0f, r.left,   0.1f)
        assertEquals(0f, r.top,    0.1f)
        assertEquals(1080f, r.right,  0.1f)
        assertEquals(2340f, r.bottom, 0.1f)
    }

    @Test
    fun `bitmap aspect mismatch uses fit centred with letterbox`() {
        // Square bitmap 1000x1000 in a 1000x2000 view
        val r = computeDstRect(
            viewWidth = 1000, viewHeight = 2000,
            bitmapWidth = 1000, bitmapHeight = 1000,
            windowOriginX = 0, windowOriginY = 0,
            displayWidth = 1000, displayHeight = 2000,  // force fallback
        )
        // scale = min(1000/1000, 2000/1000) = 1; dstH = 1000, so there's 500px letterbox
        assertEquals(0f, r.left, 0.1f)
        assertEquals(500f, r.top, 0.1f)
        assertEquals(1000f, r.right, 0.1f)
        assertEquals(1500f, r.bottom, 0.1f)
    }

    // ── cropFromPoints ────────────────────────────────────────────────────────

    @Test
    fun `normal circle gives correct crop rect`() {
        val dst = DstRect(0f, 0f, 1080f, 2340f)
        val points = listOf(
            ViewPoint(100f, 200f),
            ViewPoint(300f, 200f),
            ViewPoint(300f, 400f),
            ViewPoint(100f, 400f),
        )
        val result = cropFromPoints(
            points = points, dstRect = dst,
            bitmapWidth = 1080, bitmapHeight = 2340,
            paddingPx = 0f, minSizePx = 10f,
        )
        assertNotNull(result)
        assertEquals(100, result!!.left)
        assertEquals(200, result.top)
        assertEquals(300, result.right)
        assertEquals(400, result.bottom)
    }

    @Test
    fun `padding is applied and clamped to bitmap at edge`() {
        val dst = DstRect(0f, 0f, 1080f, 2340f)
        // Circle starts near top-left corner (5px in)
        val points = listOf(
            ViewPoint(5f, 5f),
            ViewPoint(200f, 5f),
            ViewPoint(200f, 200f),
            ViewPoint(5f, 200f),
        )
        val result = cropFromPoints(
            points = points, dstRect = dst,
            bitmapWidth = 1080, bitmapHeight = 2340,
            paddingPx = 20f, minSizePx = 10f,
        )
        assertNotNull(result)
        // Padding would push left/top below 0 → clamped to 0
        assertEquals(0, result!!.left)
        assertEquals(0, result.top)
    }

    @Test
    fun `tiny scribble below minimum size is rejected`() {
        val dst = DstRect(0f, 0f, 1080f, 2340f)
        // 20×20 dp bounding box, minSizePx = 100
        val points = listOf(
            ViewPoint(100f, 100f),
            ViewPoint(120f, 100f),
            ViewPoint(120f, 120f),
            ViewPoint(100f, 120f),
        )
        val result = cropFromPoints(
            points = points, dstRect = dst,
            bitmapWidth = 1080, bitmapHeight = 2340,
            paddingPx = 0f, minSizePx = 100f,
        )
        assertNull(result)
    }

    @Test
    fun `scale mapping when bitmap is 2x view size`() {
        // View 500×500, bitmap 1000×1000, dstRect fills view exactly
        val dst = DstRect(0f, 0f, 500f, 500f)
        val points = listOf(
            ViewPoint(100f, 100f),
            ViewPoint(300f, 100f),
            ViewPoint(300f, 300f),
            ViewPoint(100f, 300f),
        )
        val result = cropFromPoints(
            points = points, dstRect = dst,
            bitmapWidth = 1000, bitmapHeight = 1000,
            paddingPx = 0f, minSizePx = 10f,
        )
        assertNotNull(result)
        // View px × scale(2) = bitmap px
        assertEquals(200, result!!.left)
        assertEquals(200, result.top)
        assertEquals(600, result.right)
        assertEquals(600, result.bottom)
    }

    @Test
    fun `stroke that starts and ends outside the bitmap is clamped`() {
        val dst = DstRect(0f, 0f, 1080f, 2340f)
        // Points outside view bounds (negative and beyond)
        val points = listOf(
            ViewPoint(-50f, -50f),
            ViewPoint(2000f, -50f),
            ViewPoint(2000f, 3000f),
            ViewPoint(-50f, 3000f),
        )
        val result = cropFromPoints(
            points = points, dstRect = dst,
            bitmapWidth = 1080, bitmapHeight = 2340,
            paddingPx = 0f, minSizePx = 10f,
        )
        assertNotNull(result)
        // Clamped to bitmap
        assertEquals(0,    result!!.left)
        assertEquals(0,    result.top)
        assertEquals(1080, result.right)
        assertEquals(2340, result.bottom)
    }

    @Test
    fun `crop rect never exceeds bitmap dimensions`() {
        val dst = DstRect(-100f, -200f, 980f, 2140f)  // offset origin
        val points = listOf(
            ViewPoint(-200f, -300f), // well outside view
            ViewPoint(1200f, 2500f), // well outside view
        )
        val result = cropFromPoints(
            points = points, dstRect = dst,
            bitmapWidth = 1080, bitmapHeight = 2340,
            paddingPx = 0f, minSizePx = 10f,
        )
        if (result != null) {
            assert(result.left   >= 0)
            assert(result.top    >= 0)
            assert(result.right  <= 1080)
            assert(result.bottom <= 2340)
        }
        // null is also acceptable if the mapping produces an empty rect
    }

    @Test
    fun `empty points list returns null`() {
        val dst = DstRect(0f, 0f, 1080f, 2340f)
        assertNull(cropFromPoints(emptyList(), dst, 1080, 2340, 16f, 48f))
    }
}
