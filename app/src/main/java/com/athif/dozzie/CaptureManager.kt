package com.athif.dozzie

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.content.pm.ServiceInfo
import android.util.DisplayMetrics
import android.view.WindowManager
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

// ── Pure helpers — unit testable without Android ─────────────────────────────

/**
 * Samples a grid of pixels and returns true when the vast majority are darker
 * than the luminance threshold (protected screen, black frame from driver, etc).
 * Extracted from Bitmap so the logic can run as a plain JVM test.
 */
internal fun isMostlyBlack(
    width: Int,
    height: Int,
    sampleStep: Int = 20,
    getPixel: (x: Int, y: Int) -> Int,
): Boolean {
    var dark = 0; var total = 0
    for (x in 0 until width step sampleStep) {
        for (y in 0 until height step sampleStep) {
            total++
            val p = getPixel(x, y)
            val lum = (0.299 * ((p shr 16) and 0xFF) +
                       0.587 * ((p shr 8)  and 0xFF) +
                       0.114 * (p          and 0xFF)).toInt()
            if (lum < 10) dark++
        }
    }
    return total > 0 && dark.toFloat() / total >= 0.95f
}

/** Convenience wrapper for a real Bitmap. */
internal fun isMostlyBlack(bitmap: Bitmap): Boolean =
    isMostlyBlack(bitmap.width, bitmap.height) { x, y -> bitmap.getPixel(x, y) }

/**
 * Builds the foreground-service type mask for the current combination of
 * granted features.  Returns 0 on API < 29 (no typed FGS before Q).
 * [apiLevel] defaults to [Build.VERSION.SDK_INT]; pass a specific value in tests.
 */
internal fun buildFgsMask(
    micGranted:       Boolean,
    projectionActive: Boolean,
    apiLevel:         Int = Build.VERSION.SDK_INT,
): Int {
    if (apiLevel < Build.VERSION_CODES.Q) return 0          // no typed FGS before API 29
    var mask = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
    if (micGranted && apiLevel >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
    }
    if (projectionActive && apiLevel >= Build.VERSION_CODES.Q) {
        mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
    }
    return mask
}

/**
 * Maps a [CaptureResult] to the pet-voice message to show the user, or null
 * when the result is a success (no message needed).  Pure function; unit testable.
 */
internal fun captureResultToNotice(result: CaptureResult): String? = when (result) {
    is CaptureResult.Success -> null
    CaptureResult.Denied     -> "I need your permission to see the screen 🐾"
    CaptureResult.BlackFrame -> "That screen is protected, I can't peek 🐾"
    CaptureResult.Timeout    -> "Hmm, I couldn't grab the screen in time 🐾"
    CaptureResult.Stopped    -> "Screen sharing stopped — tap again to restart 🐾"
    CaptureResult.SetupError -> "Couldn't start screen capture 🐾"
}

// ── CaptureResult ─────────────────────────────────────────────────────────────

sealed class CaptureResult {
    data class  Success(val bitmap: Bitmap) : CaptureResult()
    object Denied     : CaptureResult()
    object BlackFrame : CaptureResult()
    object Timeout    : CaptureResult()
    object Stopped    : CaptureResult()
    object SetupError : CaptureResult()
}

// ── CaptureManager ────────────────────────────────────────────────────────────

/**
 * Owns the MediaProjection + VirtualDisplay + ImageReader lifecycle.
 *
 * Key invariants (Android 14+):
 *  1. upgradeForeground(…|MEDIA_PROJECTION) is called by this class BEFORE
 *     getMediaProjection.
 *  2. createVirtualDisplay is called once; subsequent captures reuse it.
 *  3. A HandlerThread listener stores the latest frame + System.nanoTime()
 *     arrival time.  Stale frames are closed immediately; only the first frame
 *     whose *arrival* time exceeds [hideNs + settle] is used.
 *  4. maxImages=3 so holding one frame in latestFrame never starves the reader.
 */
internal class CaptureManager(
    private val context:             Context,
    private val onProjectionStopped: () -> Unit,
    private val upgradeForeground:   (mask: Int) -> Unit,
    private val getMicGranted:       () -> Boolean,
) {
    private val handlerThread = HandlerThread("DozzieCapture").also { it.start() }
    private val handler       = Handler(handlerThread.looper)
    private val mainHandler   = Handler(Looper.getMainLooper())

    private var projection:     MediaProjection? = null
    private var virtualDisplay: VirtualDisplay?  = null
    private var imageReader:    ImageReader?      = null

    // Latest captured frame + the nanoTime it arrived on the HandlerThread.
    private data class FrameEntry(val image: Image, val arrivedNs: Long)
    private val latestFrame = AtomicReference<FrameEntry?>(null)

    // One-shot "new frame arrived" signal for the waiter in grabFrame.
    private val frameSignal = AtomicReference<CancellableContinuation<Unit>?>(null)

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            mainHandler.post {
                teardownProjection()
                onProjectionStopped()
            }
        }
    }

    var isActive: Boolean = false
        private set

    // ── Screen dimensions ─────────────────────────────────────────────────────

    private fun screenBounds(): Rect {
        val wm = context.getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            wm.maximumWindowMetrics.bounds
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            Rect(0, 0, dm.widthPixels, dm.heightPixels)
        }
    }

    // ── Consent result entry point ─────────────────────────────────────────────

    /**
     * Called by the service after RESULT_OK from [CaptureConsentActivity].
     * Returns true on success.
     *
     * On API 34+ the strict call order is:
     *   startForeground(types | MEDIA_PROJECTION) → getMediaProjection → registerCallback → createVirtualDisplay
     * This method handles 1-4; the caller must not proceed unless true is returned.
     */
    fun onConsentGranted(resultCode: Int, data: android.content.Intent): Boolean {
        val mgr = context.getSystemService(MediaProjectionManager::class.java) ?: return false
        return try {
            // 1. Upgrade FGS type first (required API 34+: must precede getMediaProjection)
            upgradeForeground(buildFgsMask(getMicGranted(), projectionActive = true))

            // 2. Obtain the projection
            val mp = mgr.getMediaProjection(resultCode, data) ?: return false
            projection = mp

            // 3. Register callback (required before createVirtualDisplay on API 34+)
            mp.registerCallback(projectionCallback, mainHandler)

            // 4. Create ImageReader + VirtualDisplay (once; reused for all captures)
            val bounds = screenBounds()
            val dm = context.resources.displayMetrics
            val ir = ImageReader.newInstance(
                bounds.width(), bounds.height(),
                android.graphics.PixelFormat.RGBA_8888,
                3, // keep 3 slots so holding one image never stalls acquireLatestImage
            )
            ir.setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                val entry = FrameEntry(image, System.nanoTime())
                // Swap, closing the previous frame we were holding
                val prev = latestFrame.getAndSet(entry)
                prev?.image?.close()
                // Wake any waiter that is blocked on a "new frame" signal
                frameSignal.getAndSet(null)?.resume(Unit)
            }, handler)

            virtualDisplay = mp.createVirtualDisplay(
                "DozzieCapture",
                bounds.width(), bounds.height(), dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                ir.surface, null, null,
            )
            imageReader = ir
            isActive = true
            true
        } catch (e: Exception) {
            teardownProjection()
            false
        }
    }

    // ── Frame grab ────────────────────────────────────────────────────────────

    /**
     * Hides Dozzie's windows, waits for a fresh composited frame, then
     * restores the windows.
     *
     * Design:
     *  - Hiding a window forces a new SurfaceFlinger composite.
     *  - We record [hideNs] = System.nanoTime() BEFORE the hide, then delay
     *    300 ms for the keyboard animation to finish.
     *  - After the settle, we take the latest buffered frame if its *arrival*
     *    time is after [hideNs].  If not (or no frame yet), we wait up to
     *    500 ms for the next one.
     *  - Using arrival time (not Image.timestamp) makes the comparison reliable
     *    across clock domains.
     */
    suspend fun grabFrame(
        hideWindows: () -> Unit,
        showWindows: () -> Unit,
    ): CaptureResult {
        if (!isActive) return CaptureResult.Stopped

        hideWindows()
        val hideNs = System.nanoTime()
        delay(300L)                              // settle: covers keyboard animation

        // Pick up the latest frame if it arrived after the hide
        fun takeLatest(): FrameEntry? {
            val entry = latestFrame.getAndSet(null)
            if (entry != null && entry.arrivedNs > hideNs) return entry
            entry?.image?.close()               // discard frame that predates the hide
            return null
        }

        val entry: FrameEntry? = takeLatest() ?: run {
            // No fresh frame yet; wait up to 500 ms for the next one
            withTimeoutOrNull(500L) {
                suspendCancellableCoroutine<Unit> { cont ->
                    frameSignal.set(cont)
                    cont.invokeOnCancellation { frameSignal.set(null) }
                }
            }
            takeLatest()
        }

        showWindows()

        if (entry == null) return CaptureResult.Timeout

        return try {
            val bitmap = imageToBitmap(entry.image)
            if (isMostlyBlack(bitmap)) CaptureResult.BlackFrame
            else CaptureResult.Success(bitmap)
        } finally {
            entry.image.close()
        }
    }

    // ── Cleanup ───────────────────────────────────────────────────────────────

    private fun teardownProjection() {
        isActive = false
        frameSignal.getAndSet(null)?.cancel()
        latestFrame.getAndSet(null)?.image?.close()
        virtualDisplay?.release();  virtualDisplay = null
        imageReader?.close();       imageReader    = null
        projection?.unregisterCallback(projectionCallback)
        projection?.stop();         projection     = null
        // Downgrade FGS type (remove mediaProjection bit)
        upgradeForeground(buildFgsMask(getMicGranted(), projectionActive = false))
    }

    fun release() { teardownProjection() }

    fun destroy() {
        release()
        handlerThread.quitSafely()
    }

    // ── Bitmap conversion ─────────────────────────────────────────────────────

    private fun imageToBitmap(image: Image): Bitmap {
        val plane        = image.planes[0]
        val rowStride    = plane.rowStride
        val pixelStride  = plane.pixelStride
        // Use the buffer's own dimensions, not the display metrics: these stay
        // correct after rotation without recreating the VirtualDisplay.
        val imgWidth     = image.width
        val imgHeight    = image.height
        val rowPaddingPx = (rowStride - pixelStride * imgWidth) / pixelStride

        val bmp = Bitmap.createBitmap(imgWidth + rowPaddingPx, imgHeight, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(plane.buffer)

        return if (rowPaddingPx > 0) {
            val cropped = Bitmap.createBitmap(bmp, 0, 0, imgWidth, imgHeight)
            bmp.recycle()
            cropped
        } else {
            bmp
        }
    }
}
