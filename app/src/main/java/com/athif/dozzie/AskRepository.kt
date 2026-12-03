package com.athif.dozzie

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException

// ── Outcome types ─────────────────────────────────────────────────────────────

sealed class AskOutcome {
    data class Success(val response: AskResponse) : AskOutcome()
    sealed class Failure : AskOutcome() {
        object NoNetwork     : Failure()
        object ServerWaking  : Failure()   // server cold-start timeout
        object RateLimited   : Failure()
        object UpstreamError : Failure()
        object SessionExpired: Failure()
    }
}

/** Failure variants that can be stored in [CircleState.Failed] (SessionExpired is handled inline). */
sealed class AskFailureKind {
    object NoNetwork     : AskFailureKind()
    object ServerWaking  : AskFailureKind()  // server cold-start (SocketTimeoutException)
    object RateLimited   : AskFailureKind()
    object UpstreamError : AskFailureKind()
}

// ── Pure helpers (JVM-testable) ───────────────────────────────────────────────

/**
 * Returns the target (width, height) after scaling down so the longest edge is
 * at most [maxSide]. If the bitmap already fits, the original dimensions are returned.
 */
internal fun computeScaledDimensions(width: Int, height: Int, maxSide: Int = 1280): Pair<Int, Int> {
    val long = maxOf(width, height)
    if (long <= maxSide) return Pair(width, height)
    val scale = maxSide.toFloat() / long
    return Pair((width * scale).toInt(), (height * scale).toInt())
}

/** Maps an HTTP error status code to the appropriate [AskOutcome.Failure]. */
internal fun mapHttpCode(code: Int): AskOutcome.Failure = when (code) {
    429  -> AskOutcome.Failure.RateLimited
    401  -> AskOutcome.Failure.SessionExpired
    else -> AskOutcome.Failure.UpstreamError
}

// ── Repository ────────────────────────────────────────────────────────────────

/**
 * Wraps POST /ask.
 *
 * [service] is injected so the class can be tested without Android.
 * [encodeImage] is also injectable: the default implementation calls Android's
 * Base64 and Bitmap APIs; tests supply a no-op lambda instead.
 */
class AskRepository(
    private val service:     AskApiService,
    private val encodeImage: (Bitmap) -> String = ::defaultEncodeImage,
) {

    companion object {
        fun create(context: Context): AskRepository =
            AskRepository(ApiClient.getAskRetrofit(context).create(AskApiService::class.java))
    }

    suspend fun ask(crop: Bitmap): AskOutcome {
        // JPEG compress + base64 are CPU-bound; must not block the calling coroutine's
        // dispatcher (which may be Main).  Encoding is intentionally off the main thread.
        val base64 = withContext(Dispatchers.Default) { encodeImage(crop) }
        return askWithBase64(base64)
    }

    // Internal so tests can call it directly without needing a Bitmap
    internal suspend fun askWithBase64(base64: String): AskOutcome = try {
        val response = service.ask(AskRequest(question = null, imageBase64 = base64, history = null))
        AskOutcome.Success(response)
    } catch (e: CancellationException) {
        throw e   // never swallow — let the coroutine cancel normally
    } catch (e: HttpException) {
        mapHttpCode(e.code())
    } catch (e: IOException) {
        // OkHttp wraps coroutine cancellation as IOException("Canceled") — re-throw it.
        if (e.message == "Canceled" || e.message == "canceled") throw CancellationException("HTTP call cancelled", e)
        if (e is java.net.SocketTimeoutException) AskOutcome.Failure.ServerWaking
        else AskOutcome.Failure.NoNetwork
    } catch (_: Exception) {
        AskOutcome.Failure.UpstreamError
    }
}

/** Scales, JPEG-compresses (quality 85), and Base64-encodes the bitmap (NO_WRAP). */
private fun defaultEncodeImage(bitmap: Bitmap): String {
    val (w, h) = computeScaledDimensions(bitmap.width, bitmap.height)
    val scaled = if (w != bitmap.width || h != bitmap.height) {
        Bitmap.createScaledBitmap(bitmap, w, h, true)
    } else bitmap
    return try {
        ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }
    } finally {
        if (scaled !== bitmap) scaled.recycle()
    }
}
