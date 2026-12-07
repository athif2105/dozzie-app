package com.athif.dozzie

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TypewriterTest {

    // ── revealPrefix ──────────────────────────────────────────────────────────

    @Test fun `revealPrefix normal text`() {
        assertEquals("hello", revealPrefix("hello world", 1))
        assertEquals("hello world", revealPrefix("hello world", 2))
        assertEquals("hello world", revealPrefix("hello world", 99))
    }

    @Test fun `revealPrefix multiple spaces`() {
        // multiple spaces between words: prefix stops at word boundary
        val t = "hello   world   foo"
        assertEquals("hello", revealPrefix(t, 1))
        assertEquals("hello   world", revealPrefix(t, 2))
        assertEquals("hello   world   foo", revealPrefix(t, 3))
    }

    @Test fun `revealPrefix newlines`() {
        val t = "first\nsecond\nthird"
        assertEquals("first", revealPrefix(t, 1))
        assertEquals("first\nsecond", revealPrefix(t, 2))
        assertEquals("first\nsecond\nthird", revealPrefix(t, 3))
    }

    @Test fun `revealPrefix Tamil and Devanagari words`() {
        val t = "வணக்கம் नमस्ते hello"
        assertEquals("வணக்கம்", revealPrefix(t, 1))
        assertEquals("வணக்கம் नमस्ते", revealPrefix(t, 2))
        assertEquals("வணக்கம் नमस्ते hello", revealPrefix(t, 3))
    }

    @Test fun `revealPrefix emoji word`() {
        val t = "wave 👋 there"
        assertEquals("wave", revealPrefix(t, 1))
        assertEquals("wave 👋", revealPrefix(t, 2))
        assertEquals("wave 👋 there", revealPrefix(t, 3))
    }

    @Test fun `revealPrefix empty string`() {
        assertEquals("", revealPrefix("", 0))
        assertEquals("", revealPrefix("", 1))
        assertEquals("", revealPrefix("", 5))
    }

    @Test fun `revealPrefix visibleWords zero or negative`() {
        assertEquals("", revealPrefix("hello world", 0))
        assertEquals("", revealPrefix("hello world", -1))
    }

    @Test fun `revealPrefix more visibleWords than text has`() {
        assertEquals("hello world", revealPrefix("hello world", 100))
    }

    // ── revealDelayMs ─────────────────────────────────────────────────────────

    @Test fun `revealDelayMs 0 words clamps to 45`() {
        assertEquals(45L, revealDelayMs(0))
    }

    @Test fun `revealDelayMs 1 word clamps to 45`() {
        assertEquals(45L, revealDelayMs(1))
    }

    @Test fun `revealDelayMs 50 words clamps to 45`() {
        assertEquals(45L, revealDelayMs(50))
    }

    @Test fun `revealDelayMs 500 words clamps to 15`() {
        assertEquals(15L, revealDelayMs(500))
    }

    // ── shouldAnimateReveal ───────────────────────────────────────────────────

    @Test fun `shouldAnimateReveal all true`() {
        assertTrue(shouldAnimateReveal(animate = true, finished = false, animEnabled = true))
    }

    @Test fun `shouldAnimateReveal animate false`() {
        assertFalse(shouldAnimateReveal(animate = false, finished = false, animEnabled = true))
    }

    @Test fun `shouldAnimateReveal finished true`() {
        assertFalse(shouldAnimateReveal(animate = true, finished = true, animEnabled = true))
    }

    @Test fun `shouldAnimateReveal animEnabled false`() {
        assertFalse(shouldAnimateReveal(animate = true, finished = false, animEnabled = false))
    }

    @Test fun `shouldAnimateReveal all false`() {
        assertFalse(shouldAnimateReveal(animate = false, finished = true, animEnabled = false))
    }

    // ── applyFollowUpOutcome sets animate = true for fresh replies ────────────

    private var ttsCounter = 0
    private fun nextTtsId() = ++ttsCounter

    @Test fun `applyFollowUpOutcome Success sets animate true`() {
        val chat = ChatState(
            thread   = listOf(ChatItem.UserMsg("hi"), ChatItem.Thinking),
            inFlight = true,
        )
        val result = applyFollowUpOutcome(
            chat          = chat,
            outcome       = FollowUpOutcome.Success("hello"),
            question      = "hi",
            ttsIdSupplier = ::nextTtsId,
            onCooldownExpired = {},
        )!!
        val msg = result.thread.last() as ChatItem.AssistantMsg
        assertTrue("animate should be true for fresh reply", msg.animate)
    }

    @Test fun `applyFollowUpOutcome Failure does not produce AssistantMsg`() {
        val chat = ChatState(
            thread   = listOf(ChatItem.UserMsg("hi"), ChatItem.Thinking),
            inFlight = true,
        )
        val result = applyFollowUpOutcome(
            chat          = chat,
            outcome       = FollowUpOutcome.Failure.NoNetwork,
            question      = "hi",
            ttsIdSupplier = ::nextTtsId,
            onCooldownExpired = {},
        )!!
        assertFalse("last item should not be AssistantMsg", result.thread.last() is ChatItem.AssistantMsg)
    }

    // ── toThread gives animate = false for all restored items ─────────────────

    @Test fun `toThread gives animate false for restored chats`() {
        val saved = SavedChat(
            id        = "test",
            title     = "Test",
            updatedAt = System.currentTimeMillis(),
            messages  = listOf(
                SavedMessage("user", "hello"),
                SavedMessage("assistant", "world"),
            ),
        )
        val thread = toThread(saved) { ++ttsCounter }
        val assistant = thread.filterIsInstance<ChatItem.AssistantMsg>()
        assertTrue("should have at least one assistant msg", assistant.isNotEmpty())
        assistant.forEach { msg ->
            assertFalse("restored item should not animate", msg.animate)
        }
    }

    // ── threadFadeAlphas ──────────────────────────────────────────────────────

    @Test fun `threadFadeAlphas both false gives no fades`() {
        assertEquals(Pair(0f, 0f), threadFadeAlphas(canScrollForward = false, canScrollBackward = false))
    }

    @Test fun `threadFadeAlphas canScrollForward only gives top fade`() {
        assertEquals(Pair(1f, 0f), threadFadeAlphas(canScrollForward = true, canScrollBackward = false))
    }

    @Test fun `threadFadeAlphas canScrollBackward only gives bottom fade`() {
        assertEquals(Pair(0f, 1f), threadFadeAlphas(canScrollForward = false, canScrollBackward = true))
    }

    @Test fun `threadFadeAlphas both true gives both fades`() {
        assertEquals(Pair(1f, 1f), threadFadeAlphas(canScrollForward = true, canScrollBackward = true))
    }

    // ── Round-trip: toSaved → toThread drops the flag ────────────────────────

    @Test fun `round-trip toSaved then toThread animate is false`() {
        val thread = listOf(
            ChatItem.UserMsg("hi"),
            ChatItem.AssistantMsg("hello", ttsId = 1, animate = true),
        )
        val saved  = toSaved("id", thread, System.currentTimeMillis())
        val restored = toThread(saved) { ++ttsCounter }
        val assistant = restored.filterIsInstance<ChatItem.AssistantMsg>()
        assertTrue("restored should have assistant", assistant.isNotEmpty())
        assistant.forEach { msg ->
            assertFalse("animate flag not persisted: should be false after round-trip", msg.animate)
        }
    }
}
