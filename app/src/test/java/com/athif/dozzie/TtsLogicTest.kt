package com.athif.dozzie

import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class TtsLogicTest {

    // ── localeForShown ────────────────────────────────────────────────────────

    @Test fun `English view always returns English regardless of text`() {
        assertEquals(Locale.ENGLISH, localeForShown(false, "வணக்கம்", "Tamil"))
        assertEquals(Locale.ENGLISH, localeForShown(false, "نمسته", "Urdu"))
    }

    @Test fun `Tamil script maps to ta-IN`() {
        assertEquals(Locale("ta", "IN"), localeForShown(true, "வணக்கம் உலகம்", null))
    }

    @Test fun `Devanagari script maps to hi-IN`() {
        assertEquals(Locale("hi", "IN"), localeForShown(true, "नमस्ते दुनिया", null))
    }

    @Test fun `Arabic script maps to ur-PK`() {
        assertEquals(Locale("ur", "PK"), localeForShown(true, "السلام عليكم", null))
    }

    @Test fun `Latin with language field Malay maps to ms-MY`() {
        assertEquals(Locale("ms", "MY"), localeForShown(true, "Selamat pagi dunia", "Malay"))
    }

    @Test fun `Latin with language field ms maps to ms-MY`() {
        assertEquals(Locale("ms", "MY"), localeForShown(true, "Selamat pagi", "ms"))
    }

    @Test fun `Latin with unknown language falls back to English`() {
        assertEquals(Locale.ENGLISH, localeForShown(true, "Hello world", null))
    }

    @Test fun `Tamil script dominates over trailing Latin chars`() {
        // A short Latin suffix should not override a Tamil-dominant text
        val tamilHeavy = "வணக்கம் உலகம் abc"
        assertEquals(Locale("ta", "IN"), localeForShown(true, tamilHeavy, null))
    }

    // ── buildTtsSegments ──────────────────────────────────────────────────────

    @Test fun `English view title + body + meaning`() {
        val segs = buildTtsSegments("Title", "Body text", "stripped meaning", false, "original")
        assertEquals(3, segs.size)
        assertEquals("Title", segs[0].text)
        assertEquals("Body text", segs[1].text)
        assertEquals("What it means: stripped meaning", segs[2].text)
    }

    @Test fun `English view without title has two segments`() {
        val segs = buildTtsSegments(null, "Body", "meaning", false, null)
        assertEquals(2, segs.size)
        assertEquals("Body", segs[0].text)
        assertEquals("What it means: meaning", segs[1].text)
    }

    @Test fun `English view without meaning has title + body only`() {
        val segs = buildTtsSegments("Title", "Body", null, false, null)
        assertEquals(2, segs.size)
    }

    @Test fun `Original view returns single segment`() {
        val segs = buildTtsSegments("Title", "Body", "meaning", true, "original text")
        assertEquals(1, segs.size)
        assertEquals("original text", segs[0].text)
    }

    @Test fun `Original view with blank original falls back to English view`() {
        val segs = buildTtsSegments("Title", "Body", null, true, null)
        assertEquals(2, segs.size) // title + body, no meaning
    }

    // ── chunkSegment ─────────────────────────────────────────────────────────

    @Test fun `single sentence returns one chunk at offset 0`() {
        val chunks = chunkSegment("Hello world")
        assertEquals(1, chunks.size)
        assertEquals("Hello world", chunks[0].text)
        assertEquals(0, chunks[0].startInSeg)
    }

    @Test fun `two sentences second starts after period and space`() {
        val text = "First sentence. Second sentence."
        val chunks = chunkSegment(text)
        assertEquals(2, chunks.size)
        assertTrue(chunks[0].text.startsWith("First sentence."))
        assertEquals(0, chunks[0].startInSeg)
        assertEquals("Second sentence.", chunks[1].text)
        assertEquals(16, chunks[1].startInSeg)
    }

    @Test fun `all chunk texts reconstruct at their offsets`() {
        val text = "Hello. World! Foo?"
        val chunks = chunkSegment(text)
        for (c in chunks) {
            assertEquals(
                "chunk '${c.text}' at ${c.startInSeg} should match text",
                c.text, text.substring(c.startInSeg, c.startInSeg + c.text.length),
            )
        }
    }

    @Test fun `Devanagari danda terminator splits sentences`() {
        val text = "पहली पंक्ति। दूसरी पंक्ति।"
        val chunks = chunkSegment(text)
        assertTrue("expected >= 2 chunks, got ${chunks.size}", chunks.size >= 2)
        for (c in chunks) {
            assertEquals(c.text, text.substring(c.startInSeg, c.startInSeg + c.text.length))
        }
    }

    @Test fun `empty string returns empty list`() {
        assertTrue(chunkSegment("").isEmpty())
    }

    // ── encodeUtteranceId / decodeUtteranceId ─────────────────────────────────

    @Test fun `encode-decode round trip`() {
        val id = encodeUtteranceId(3, 1, 42)
        val (g, s, c) = decodeUtteranceId(id)!!
        assertEquals(3, g)
        assertEquals(1, s)
        assertEquals(42, c)
    }

    @Test fun `non-Dozzie ids decode to null`() {
        assertNull(decodeUtteranceId("result_last"))
        assertNull(decodeUtteranceId(""))
        assertNull(decodeUtteranceId("g_s_c"))
    }

    @Test fun `encode produces distinct ids for different inputs`() {
        assertNotEquals(encodeUtteranceId(1, 0, 0), encodeUtteranceId(2, 0, 0))
        assertNotEquals(encodeUtteranceId(1, 0, 0), encodeUtteranceId(1, 1, 0))
        assertNotEquals(encodeUtteranceId(1, 0, 0), encodeUtteranceId(1, 0, 5))
    }

    // ── snapToWord ────────────────────────────────────────────────────────────

    @Test fun `snap mid-word range to full word`() {
        val text = "hello world"
        val snapped = snapToWord(text, 7, 9)   // "or" in "world"
        assertEquals(6, snapped.first)
        assertEquals(11, snapped.last + 1)      // "world" = chars 6..10
    }

    @Test fun `snap already-at-boundary range`() {
        val text = "hello world"
        val snapped = snapToWord(text, 0, 5)   // "hello"
        assertEquals(0, snapped.first)
        assertEquals(5, snapped.last + 1)
    }

    @Test fun `snap single char at word start`() {
        val text = "hello world"
        val snapped = snapToWord(text, 6, 7)   // "w" at start of "world"
        assertEquals(6, snapped.first)
        assertEquals(11, snapped.last + 1)
    }

    @Test fun `Tamil word boundaries snap correctly`() {
        // "வணக்கம்" (7 Tamil chars) + space + "உலகம்" (5 Tamil chars)
        val word1 = "வணக்கம்"
        val word2 = "உலகம்"
        val text = "$word1 $word2"
        val snapped = snapToWord(text, 2, 5)   // mid first word
        assertEquals(0, snapped.first)
        assertEquals(word1.length, snapped.last + 1)
    }

    // ── wordPosAt ─────────────────────────────────────────────────────────────

    @Test fun `segment before current is Before`() {
        val hs = HighlightState(1, 0, 5)
        assertEquals(WordPos.Before, wordPosAt(0, 0, hs))
        assertEquals(WordPos.Before, wordPosAt(99, 0, hs))
    }

    @Test fun `segment after current is After`() {
        val hs = HighlightState(0, 0, 5)
        assertEquals(WordPos.After, wordPosAt(0, 1, hs))
        assertEquals(WordPos.After, wordPosAt(0, 2, hs))
    }

    @Test fun `char before current word is Before`() {
        val hs = HighlightState(1, 5, 10)
        assertEquals(WordPos.Before, wordPosAt(3, 1, hs))
        assertEquals(WordPos.Before, wordPosAt(4, 1, hs))
    }

    @Test fun `char in current word is Current`() {
        val hs = HighlightState(1, 5, 10)
        assertEquals(WordPos.Current, wordPosAt(5, 1, hs))
        assertEquals(WordPos.Current, wordPosAt(7, 1, hs))
        assertEquals(WordPos.Current, wordPosAt(9, 1, hs))
    }

    @Test fun `char at or after wordEnd is After`() {
        val hs = HighlightState(1, 5, 10)
        assertEquals(WordPos.After, wordPosAt(10, 1, hs))
        assertEquals(WordPos.After, wordPosAt(11, 1, hs))
    }

    @Test fun `first word at start of segment is Current`() {
        val hs = HighlightState(0, 0, 5)
        assertEquals(WordPos.Current, wordPosAt(0, 0, hs))
        assertEquals(WordPos.Current, wordPosAt(3, 0, hs))
        assertEquals(WordPos.Current, wordPosAt(4, 0, hs))
    }
}
