package com.athif.dozzie

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Callback interface delivered on the main thread. */
interface DozzieSpeakerCallback {
    fun onPreparing()
    fun onStart()
    fun onRange(segIndex: Int, wordStart: Int, wordEnd: Int)
    fun onDone()
    fun onError(msg: String)
}

/**
 * Service-scoped TTS wrapper.
 * - Created early (service start) so the engine is warm before the user taps.
 * - [prepareLocale] should be called when the result locale is known.
 * - [speak] is called on the main thread; actual TTS calls run on [serializer].
 * - [stop] fires [onDone] immediately on main thread.
 * - [shutdown] must be called from onDestroy.
 */
class DozzieSpeaker(context: Context) {

    private val appCtx = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val serializer = Dispatchers.IO.limitedParallelism(1)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false
    @Volatile private var currentGen = -1
    @Volatile private var lastExpectedId: String? = null
    @Volatile private var rangeArrived = false
    @Volatile private var tapTimeMs = 0L
    @Volatile private var currentSegments: List<TtsSegment> = emptyList()

    private var watchdogJob: Job? = null

    var callback: DozzieSpeakerCallback? = null

    init {
        // Prefer Google TTS engine for higher-quality voices; falls back to system default if absent.
        tts = TextToSpeech(appCtx, { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.setOnUtteranceProgressListener(createListener())
                tts?.setSpeechRate(0.95f)
                tts?.setPitch(1.0f)
                Log.d("DozzieTTS", "engine ready: ${tts?.defaultEngine}")
            } else {
                Log.w("DozzieTTS", "TextToSpeech init failed: status=$status")
            }
        }, "com.google.android.tts")
    }

    /** Call when the result locale is known, so setLanguage runs before the user taps. */
    fun prepareLocale(locale: Locale) {
        scope.launch(serializer) {
            if (!ttsReady) return@launch
            val result = tts?.setLanguage(locale)
            Log.d("DozzieTTS", "prepareLocale: locale=$locale result=$result engine=${tts?.defaultEngine}")
        }
    }

    /**
     * Start speaking. Fires [onPreparing] immediately, then engine callbacks follow.
     * [tapTimeMs] is used only for latency logging.
     */
    fun speak(gen: Int, segments: List<TtsSegment>, locale: Locale, tapMs: Long) {
        callback?.onPreparing()
        tapTimeMs = tapMs
        scope.launch(serializer) {
            val t = tts
            if (t == null || !ttsReady) {
                withContext(Dispatchers.Main) { callback?.onError("No text-to-speech engine on this phone.") }
                return@launch
            }
            val langResult = t.setLanguage(locale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                val name = locale.displayLanguage
                Log.w("DozzieTTS", "language unavailable: locale=$locale result=$langResult engine=${t.defaultEngine}")
                withContext(Dispatchers.Main) { callback?.onError("$name voice not installed") }
                return@launch
            }

            // Pick the best available voice for this locale.
            val candidates = t.voices?.map { v ->
                VoiceCandidate(v.name, v.locale.language, v.locale.country, v.quality, v.isNetworkConnectionRequired)
            } ?: emptyList()
            rankVoiceCandidate(candidates, locale)?.let { best ->
                t.voices?.find { it.name == best.name }?.let { t.voice = it }
                Log.d("DozzieTTS", "voice: ${best.name} quality=${best.quality} net=${best.requiresNetwork}")
            }

            currentGen = gen
            currentSegments = segments
            rangeArrived = false
            Log.d("DozzieTTS", "speak: gen=$gen locale=$locale segs=${segments.size} engine=${t.defaultEngine}")

            val allChunks = mutableListOf<Pair<TtsChunk, Int>>()
            for ((si, seg) in segments.withIndex()) {
                for (chunk in chunkSegment(stripTtsMarkup(seg.text))) {
                    allChunks.add(Pair(chunk, si))
                }
            }
            if (allChunks.isEmpty()) return@launch

            lastExpectedId = allChunks.last().let { (c, si) -> encodeUtteranceId(gen, si, c.startInSeg) }
            val bundle = Bundle().apply {
                putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, android.media.AudioManager.STREAM_MUSIC)
            }
            var first = true
            for ((chunk, si) in allChunks) {
                val id = encodeUtteranceId(gen, si, chunk.startInSeg)
                val queueMode = if (first) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                t.speak(chunk.text, queueMode, bundle, id)
                first = false
            }
            val tsSpeakCalled = System.currentTimeMillis()
            Log.d("DozzieTTS", "tap→speak() enqueued: ${tsSpeakCalled - tapMs}ms")
        }
    }

    /** Stop speech immediately. Fires onDone on main thread. */
    fun stop() {
        currentGen = -1
        scope.launch(serializer) { tts?.stop() }
        mainHandler.post { callback?.onDone() }
    }

    /** Call from onDestroy. */
    fun shutdown() {
        currentGen = -1
        scope.launch(serializer) {
            tts?.stop()
            tts?.shutdown()
            tts = null
        }
        scope.cancel()
    }

    private fun createListener() = object : UtteranceProgressListener() {

        override fun onStart(utteranceId: String?) {
            val (gen, _, _) = decodeUtteranceId(utteranceId ?: return) ?: return
            if (gen != currentGen) return
            Log.d("DozzieTTS", "onStart: id=$utteranceId tap→onStart=${System.currentTimeMillis() - tapTimeMs}ms engine=${tts?.defaultEngine}")
            mainHandler.post { callback?.onStart() }
            // 700ms watchdog: if no onRangeStart arrives, log and continue without highlight
            watchdogJob?.cancel()
            watchdogJob = scope.launch {
                delay(700)
                if (!rangeArrived) {
                    Log.w("DozzieTTS", "onRangeStart never fired within 700ms — speaking without word highlight")
                }
            }
        }

        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
            val (gen, si, chunkStart) = decodeUtteranceId(utteranceId ?: return) ?: return
            if (gen != currentGen) return
            rangeArrived = true
            val segs = currentSegments
            val segText = segs.getOrNull(si)?.text ?: return
            val absStart = (chunkStart + start).coerceAtMost(segText.length)
            val absEnd   = (chunkStart + end).coerceAtMost(segText.length)
            val snapped  = snapToWord(segText, absStart, absEnd)
            mainHandler.post {
                callback?.onRange(si, snapped.first, snapped.last + 1)
            }
        }

        override fun onDone(utteranceId: String?) {
            if (utteranceId == lastExpectedId) {
                currentGen = -1
                mainHandler.post { callback?.onDone() }
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            currentGen = -1
            mainHandler.post { callback?.onError("TTS error") }
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            // tts.stop() was called; stop() already posted onDone — no-op here.
        }
    }
}
