package com.athif.dozzie

import java.util.Locale

// ── Voice ranking ─────────────────────────────────────────────────────────────

/**
 * Engine-agnostic voice descriptor used for ranking.
 * Maps 1-to-1 to android.speech.tts.Voice but is pure Kotlin so it is JVM-testable.
 */
data class VoiceCandidate(
    val name:            String,
    val language:        String,  // Locale.language (e.g. "en")
    val country:         String,  // Locale.country  (e.g. "US")
    val quality:         Int,     // TextToSpeech.Voice.QUALITY_* (higher = better)
    val requiresNetwork: Boolean,
)

/**
 * Pick the best voice for [locale] from [candidates].
 * Exact locale match (language + country) beats language-only match.
 * Within a tier: highest quality wins; tie-break prefers offline (requiresNetwork == false).
 */
internal fun rankVoiceCandidate(candidates: List<VoiceCandidate>, locale: Locale): VoiceCandidate? {
    val exact    = candidates.filter { it.language == locale.language && it.country == locale.country }
    val pool     = exact.ifEmpty { candidates.filter { it.language == locale.language } }
    return pool.maxWithOrNull(
        compareBy<VoiceCandidate> { it.quality }
            .thenBy { if (it.requiresNetwork) 0 else 1 }
    )
}

// ── Text prep ─────────────────────────────────────────────────────────────────

/**
 * Replace markdown punctuation and emoji code points with spaces, preserving
 * the original string length so that onRangeStart byte offsets still map
 * correctly to the original text for word highlighting.
 *
 * Stripped: * _ ` # (markdown markers) and common emoji ranges.
 */
internal fun stripTtsMarkup(text: String): String {
    val sb = StringBuilder(text.length)
    var i = 0
    while (i < text.length) {
        val cp       = text.codePointAt(i)
        val charCount = Character.charCount(cp)
        val c        = text[i]
        when {
            c == '*' || c == '_' || c == '`' || c == '#' -> sb.append(' ')
            isEmojiCodePoint(cp) -> repeat(charCount) { sb.append(' ') }
            else                  -> sb.append(text, i, i + charCount)
        }
        i += charCount
    }
    return sb.toString()
}

private fun isEmojiCodePoint(cp: Int): Boolean =
    cp in 0x1F300..0x1FAFF ||  // Emoticons, transport, misc symbols
    cp in 0x2600..0x27BF   ||  // Misc symbols (☀ ☂ ♠ …)
    cp in 0xFE00..0xFE0F   ||  // Variation selectors
    cp == 0x200D            ||  // Zero-width joiner
    cp in 0x1F3FB..0x1F3FF     // Skin tone modifiers

// ── Locale detection ──────────────────────────────────────────────────────────

/** Detect the dominant non-Latin script in [text]. Returns null if Latin dominates. */
internal fun dominantNonLatinScript(text: String): String? {
    var tamil = 0; var devanagari = 0; var arabic = 0
    for (ch in text) {
        val cp = ch.code
        when {
            cp in 0x0B80..0x0BFF -> tamil++
            cp in 0x0900..0x097F -> devanagari++
            cp in 0x0600..0x06FF -> arabic++
        }
    }
    val max = maxOf(tamil, devanagari, arabic)
    if (max == 0) return null
    return when (max) {
        tamil       -> "Tamil"
        devanagari  -> "Devanagari"
        else        -> "Arabic"
    }
}

/** Map a backend language name or ISO code to a Locale for Latin-script text. */
internal fun latentLocaleFromLanguageField(language: String?): Locale =
    when (language?.lowercase()?.trim()) {
        "malay", "ms", "ms-my", "bahasa melayu", "bahasa malaysia" -> Locale("ms", "MY")
        "indonesian", "id", "id-id", "bahasa indonesia"            -> Locale("in", "ID")
        "spanish", "es", "es-es"                                   -> Locale("es", "ES")
        "french", "fr"                                             -> Locale.FRENCH
        "german", "de"                                             -> Locale.GERMAN
        "italian", "it"                                            -> Locale.ITALIAN
        "portuguese", "pt", "pt-br"                               -> Locale("pt", "BR")
        "chinese", "zh", "mandarin", "zh-cn"                      -> Locale.CHINESE
        "japanese", "ja"                                           -> Locale.JAPANESE
        "korean", "ko"                                             -> Locale.KOREAN
        else                                                       -> Locale.ENGLISH
    }

/**
 * Return the TTS locale for the text *currently shown* on screen.
 * When the English view is active, always English.
 * When the original view is active, detect from Unicode script first, then languageField.
 */
fun localeForShown(
    isOriginal: Boolean,
    shownText: String,
    languageField: String?,
): Locale {
    if (!isOriginal) return Locale.ENGLISH
    return when (dominantNonLatinScript(shownText)) {
        "Tamil"      -> Locale("ta", "IN")
        "Devanagari" -> Locale("hi", "IN")
        "Arabic"     -> Locale("ur", "PK")
        else         -> latentLocaleFromLanguageField(languageField)
    }
}

// ── Segment list ──────────────────────────────────────────────────────────────

data class TtsSegment(val text: String)

/**
 * Build the ordered list of text segments that should be spoken.
 * Matches exactly what is displayed (never the disclaimer).
 * [strippedMeaning] must already have quotes removed (via stripQuotes).
 */
fun buildTtsSegments(
    titleText: String?,
    bodyText: String,
    strippedMeaning: String?,
    showOriginal: Boolean,
    originalText: String?,
): List<TtsSegment> {
    if (showOriginal && !originalText.isNullOrBlank()) {
        return listOf(TtsSegment(originalText))
    }
    val segs = mutableListOf<TtsSegment>()
    if (!titleText.isNullOrBlank()) segs.add(TtsSegment(titleText))
    segs.add(TtsSegment(bodyText))
    if (!strippedMeaning.isNullOrBlank()) segs.add(TtsSegment("What it means: $strippedMeaning"))
    return segs
}

// ── Sentence chunking ─────────────────────────────────────────────────────────

data class TtsChunk(val text: String, val startInSeg: Int)

private val SENTENCE_TERMINATOR = Regex("""[.!?।۔]+""")

/**
 * Split a segment into sentence-sized chunks.
 * [startInSeg] is the exact char offset of each chunk within the original segment text,
 * so onRangeStart offsets can be translated back to segment positions.
 */
fun chunkSegment(segText: String): List<TtsChunk> {
    if (segText.isEmpty()) return emptyList()
    val chunks = mutableListOf<TtsChunk>()
    var pos = 0
    for (match in SENTENCE_TERMINATOR.findAll(segText)) {
        val end = match.range.last + 1  // include the terminator(s)
        if (end > pos) {
            chunks.add(TtsChunk(segText.substring(pos, end), pos))
            pos = end
        }
        // skip whitespace before next chunk
        while (pos < segText.length && segText[pos].isWhitespace()) pos++
    }
    if (pos < segText.length) {
        chunks.add(TtsChunk(segText.substring(pos), pos))
    }
    if (chunks.isEmpty()) {
        chunks.add(TtsChunk(segText, 0))
    }
    return chunks
}

// ── Utterance ID ──────────────────────────────────────────────────────────────

private val ID_RE = Regex("""g(\d+)_s(\d+)_c(\d+)""")

/** Encode an utterance ID that encodes generation, segment index, and chunk start. */
fun encodeUtteranceId(gen: Int, segIndex: Int, chunkStart: Int): String =
    "g${gen}_s${segIndex}_c${chunkStart}"

/** Returns Triple(gen, segIndex, chunkStart) or null if not a Dozzie TTS id. */
fun decodeUtteranceId(id: String): Triple<Int, Int, Int>? {
    val m = ID_RE.find(id) ?: return null
    return Triple(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
}

// ── Word snap ─────────────────────────────────────────────────────────────────

/**
 * Snap [start, end) to whitespace boundaries in [text].
 * Returns the snapped IntRange (end-exclusive as IntRange's convention: start..last+1-1).
 * Never splits mid-word (safe for Tamil, Devanagari, Arabic — all space-delimited).
 */
fun snapToWord(text: String, start: Int, end: Int): IntRange {
    if (text.isEmpty()) return 0 until 0
    val s = start.coerceIn(0, text.length)
    val e = end.coerceIn(s, text.length)
    var ws = s
    while (ws > 0 && !text[ws - 1].isWhitespace()) ws--
    var we = e
    while (we < text.length && !text[we].isWhitespace()) we++
    return ws until we
}

// ── Highlight state ───────────────────────────────────────────────────────────

data class HighlightState(
    val segIndex: Int,
    val wordStart: Int,  // inclusive, within segment text
    val wordEnd: Int,    // exclusive, within segment text
)

enum class WordPos { Before, Current, After }

/**
 * Classify a character at [charIndex] in segment [forSeg] given the current highlight.
 * Before  = already spoken → normal color
 * Current = being spoken   → orange + SemiBold
 * After   = not yet spoken → gray
 */
fun wordPosAt(charIndex: Int, forSeg: Int, hs: HighlightState): WordPos = when {
    forSeg < hs.segIndex     -> WordPos.Before
    forSeg > hs.segIndex     -> WordPos.After
    charIndex < hs.wordStart -> WordPos.Before
    charIndex < hs.wordEnd   -> WordPos.Current
    else                     -> WordPos.After
}
