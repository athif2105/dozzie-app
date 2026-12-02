package com.athif.dozzie

import android.content.pm.ServiceInfo
import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureManagerTest {

    // ── isMostlyBlack ─────────────────────────────────────────────────────────

    @Test
    fun `all black pixels returns mostly black true`() {
        assertTrue(isMostlyBlack(100, 100, 10) { _, _ -> 0xFF000000.toInt() })
    }

    @Test
    fun `all white pixels returns mostly black false`() {
        assertFalse(isMostlyBlack(100, 100, 10) { _, _ -> 0xFFFFFFFF.toInt() })
    }

    @Test
    fun `single pixel grid with black returns true`() {
        assertTrue(isMostlyBlack(1, 1, 1) { _, _ -> 0xFF000000.toInt() })
    }

    @Test
    fun `small fraction of black pixels returns false`() {
        // Only the first column is black; rest is white → well under 95%
        assertFalse(isMostlyBlack(100, 100, 10) { x, _ ->
            if (x == 0) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        })
    }

    @Test
    fun `all dark grey (luminance just below threshold) returns mostly black true`() {
        // Luminance threshold is 10; RGB(5,5,5) → ~5
        val darkGrey = (0xFF shl 24) or (5 shl 16) or (5 shl 8) or 5
        assertTrue(isMostlyBlack(50, 50, 5) { _, _ -> darkGrey })
    }

    @Test
    fun `all dark grey just above threshold returns false`() {
        // Luminance threshold is 10; RGB(15,15,15) → ~15
        val lightDark = (0xFF shl 24) or (15 shl 16) or (15 shl 8) or 15
        assertFalse(isMostlyBlack(50, 50, 5) { _, _ -> lightDark })
    }

    // ── buildFgsMask ──────────────────────────────────────────────────────────

    @Test
    fun `below API 29 returns zero`() {
        assertEquals(0, buildFgsMask(micGranted = true, projectionActive = true, apiLevel = 28))
    }

    @Test
    fun `api 29 always includes special use`() {
        val mask = buildFgsMask(micGranted = false, projectionActive = false, apiLevel = 29)
        assertNotEquals(0, mask)
        assertTrue(mask and ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE != 0)
    }

    @Test
    fun `api 29 with projection includes media projection`() {
        val mask = buildFgsMask(micGranted = false, projectionActive = true, apiLevel = 29)
        assertTrue(mask and ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION != 0)
    }

    @Test
    fun `api 29 without projection excludes media projection`() {
        val mask = buildFgsMask(micGranted = false, projectionActive = false, apiLevel = 29)
        assertEquals(0, mask and ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
    }

    @Test
    fun `api 34 with mic includes microphone`() {
        val mask = buildFgsMask(micGranted = true, projectionActive = false, apiLevel = 34)
        assertTrue(mask and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE != 0)
    }

    @Test
    fun `api 33 without mic permission excludes microphone bit even if micGranted true`() {
        // FOREGROUND_SERVICE_TYPE_MICROPHONE requires API 34+
        val mask = buildFgsMask(micGranted = true, projectionActive = false, apiLevel = 33)
        assertEquals(0, mask and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
    }

    @Test
    fun `api 34 all features set includes all three types`() {
        val mask = buildFgsMask(micGranted = true, projectionActive = true, apiLevel = 34)
        assertTrue(mask and ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE    != 0)
        assertTrue(mask and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE     != 0)
        assertTrue(mask and ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION != 0)
    }

    // ── captureResultToNotice ─────────────────────────────────────────────────

    @Test
    fun `denied result gives non-null notice`() {
        assertNotNull(captureResultToNotice(CaptureResult.Denied))
    }

    @Test
    fun `black frame result gives non-null notice`() {
        assertNotNull(captureResultToNotice(CaptureResult.BlackFrame))
    }

    @Test
    fun `timeout result gives non-null notice`() {
        assertNotNull(captureResultToNotice(CaptureResult.Timeout))
    }

    @Test
    fun `stopped result gives non-null notice`() {
        assertNotNull(captureResultToNotice(CaptureResult.Stopped))
    }

    @Test
    fun `setup error result gives non-null notice`() {
        assertNotNull(captureResultToNotice(CaptureResult.SetupError))
    }

    @Test
    fun `all failure notices are distinct`() {
        val notices = listOf(
            captureResultToNotice(CaptureResult.Denied),
            captureResultToNotice(CaptureResult.BlackFrame),
            captureResultToNotice(CaptureResult.Timeout),
            captureResultToNotice(CaptureResult.Stopped),
            captureResultToNotice(CaptureResult.SetupError),
        )
        assertEquals("all failure notices should be unique", notices.size, notices.toSet().size)
    }
}
