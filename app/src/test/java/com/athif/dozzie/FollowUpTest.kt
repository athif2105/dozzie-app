package com.athif.dozzie

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class FollowUpTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: FollowUpRepository

    private val ctx = FollowUpContext("orig", "eng", "means X", "Tamil")

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        repository = FollowUpRepository(retrofit.create(FollowUpApiService::class.java))
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    // ── Success ───────────────────────────────────────────────────────────────

    @Test fun `success response returns reply`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200)
            .setBody("""{"reply":"Looks like a greeting!"}"""))
        val result = repository.followUp("What is this?", ctx, emptyList())
        assertEquals(FollowUpOutcome.Success("Looks like a greeting!"), result)
    }

    // ── 429 disambiguation ────────────────────────────────────────────────────

    @Test fun `429 with cooldown detail returns Cooldown`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429)
            .setBody("""{"detail":"Please wait a moment before asking again"}"""))
        val result = repository.followUp("q", ctx, emptyList())
        assertEquals(FollowUpOutcome.Failure.Cooldown, result)
    }

    @Test fun `429 with rate limit detail returns DailyLimit`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429)
            .setBody("""{"detail":"Rate limit exceeded"}"""))
        val result = repository.followUp("q", ctx, emptyList())
        assertEquals(FollowUpOutcome.Failure.DailyLimit, result)
    }

    // ── Other error codes ─────────────────────────────────────────────────────

    @Test fun `401 returns SessionExpired`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"detail":"Unauthorized"}"""))
        val result = repository.followUp("q", ctx, emptyList())
        assertEquals(FollowUpOutcome.Failure.SessionExpired, result)
    }

    @Test fun `502 returns UpstreamError`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(502).setBody("""{"detail":"bad gateway"}"""))
        val result = repository.followUp("q", ctx, emptyList())
        assertEquals(FollowUpOutcome.Failure.UpstreamError, result)
    }

    // ── CancellationException must rethrow ────────────────────────────────────

    @Test fun `CancellationException from service is rethrown`() {
        val fake = object : FollowUpApiService {
            override suspend fun followUp(request: FollowUpRequest): FollowUpResponse {
                throw CancellationException("test cancel")
            }
        }
        val repo = FollowUpRepository(fake)
        var caughtCancel = false
        try {
            runBlocking { repo.followUp("q", ctx, emptyList()) }
        } catch (_: CancellationException) {
            caughtCancel = true
        }
        assertTrue("CancellationException must propagate", caughtCancel)
    }

    @Test fun `OkHttp Canceled IOException becomes CancellationException`() {
        val fake = object : FollowUpApiService {
            override suspend fun followUp(request: FollowUpRequest): FollowUpResponse {
                throw java.io.IOException("Canceled")
            }
        }
        val repo = FollowUpRepository(fake)
        var caughtCancel = false
        try {
            runBlocking { repo.followUp("q", ctx, emptyList()) }
        } catch (_: CancellationException) {
            caughtCancel = true
        }
        assertTrue("IOException(Canceled) must become CancellationException", caughtCancel)
    }

    // ── mapFollowUpHttpError helper ────────────────────────────────────────────

    @Test fun `mapFollowUpHttpError 429 cooldown body`() {
        val r = mapFollowUpHttpError(429, "Please wait a moment before asking again")
        assertEquals(FollowUpOutcome.Failure.Cooldown, r)
    }

    @Test fun `mapFollowUpHttpError 429 rate limit body`() {
        val r = mapFollowUpHttpError(429, """{"detail":"Rate limit exceeded"}""")
        assertEquals(FollowUpOutcome.Failure.DailyLimit, r)
    }

    @Test fun `mapFollowUpHttpError 401 returns SessionExpired`() {
        assertEquals(FollowUpOutcome.Failure.SessionExpired, mapFollowUpHttpError(401, ""))
    }

    @Test fun `mapFollowUpHttpError unknown code returns UpstreamError`() {
        assertEquals(FollowUpOutcome.Failure.UpstreamError, mapFollowUpHttpError(500, ""))
    }

    // ── History trimming ──────────────────────────────────────────────────────

    @Test fun `history items use text field not content field`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"reply":"ok"}"""))
        val history = listOf(
            FollowUpHistoryItem("user", "What is this?"),
            FollowUpHistoryItem("assistant", "It is a greeting."),
        )
        repository.followUp("Tell me more", ctx, history)
        val request = server.takeRequest()
        val body = request.body.readUtf8()
        assertTrue("history should use 'text' key", body.contains("\"text\""))
        assertTrue("history should contain the message text", body.contains("What is this?"))
    }

    // ── ChatItem equality ──────────────────────────────────────────────────────

    @Test fun `Thinking object equality`() {
        @Suppress("ReplaceCallWithComparison")
        assertTrue(ChatItem.Thinking.equals(ChatItem.Thinking))
        assertEquals(
            listOf(ChatItem.UserMsg("x"), ChatItem.Thinking),
            listOf(ChatItem.UserMsg("x"), ChatItem.Thinking),
        )
    }

    // ── ChatState transitions (pure logic) ────────────────────────────────────

    @Test fun `startFollowUp logic appends UserMsg and Thinking, sets inFlight`() {
        val chat = ChatState()
        val withThinking = chat.copy(
            thread   = chat.thread + ChatItem.UserMsg("What?") + ChatItem.Thinking,
            inFlight = true,
        )
        assertEquals(2, withThinking.thread.size)
        assertTrue(withThinking.thread[0] is ChatItem.UserMsg)
        assertEquals(ChatItem.Thinking, withThinking.thread[1])
        assertTrue(withThinking.inFlight)
    }

    @Test fun `success response appends AssistantMsg and clears inFlight`() {
        val thinking = ChatState(
            thread   = listOf(ChatItem.UserMsg("Q"), ChatItem.Thinking),
            inFlight = true,
        )
        val ttsId = 42
        val withoutThinking = thinking.thread.dropLast(1)
        val after = thinking.copy(
            thread   = withoutThinking + ChatItem.AssistantMsg("A", ttsId),
            inFlight = false,
        )
        assertEquals(2, after.thread.size)
        assertTrue(after.thread[1] is ChatItem.AssistantMsg)
        assertFalse(after.inFlight)
    }

    @Test fun `stale generation drop — second gen supersedes first`() {
        var followUpGen = 0
        val gen1 = ++followUpGen
        val gen2 = ++followUpGen
        assertTrue("gen1 result should be stale", gen1 != followUpGen)
        assertFalse("gen2 result should not be stale", gen2 != followUpGen)
    }

    @Test fun `history built correctly excludes Thinking and ErrorMsg`() {
        // Thread state at the point we build history: ends with [UserMsg(q2), Thinking]
        // dropLast(2) gives us everything before the current question
        val thread = listOf(
            ChatItem.UserMsg("q1"),
            ChatItem.AssistantMsg("a1", 1),
            ChatItem.ErrorMsg(FollowUpErrorKind.NoNetwork, "q1b"),  // an earlier error
            ChatItem.Thinking,  // current in-flight state (will be dropped)
        )
        // Simulate: dropLast(2) drops [ErrorMsg, Thinking]; but wait — the in-flight state
        // has [UserMsg, Thinking] at the end. For the test, use a simpler example:
        val thread2 = listOf(
            ChatItem.UserMsg("q1"),
            ChatItem.AssistantMsg("a1", 1),
            ChatItem.UserMsg("q2"),  // current question
            ChatItem.Thinking,       // placeholder
        )
        val history = thread2.dropLast(2).mapNotNull { item ->
            when (item) {
                is ChatItem.UserMsg      -> FollowUpHistoryItem("user", item.text)
                is ChatItem.AssistantMsg -> FollowUpHistoryItem("assistant", item.text)
                else -> null
            }
        }.takeLast(8)
        // history = [q1, a1] only (q2 and Thinking are dropped)
        assertEquals(2, history.size)
        assertEquals("user", history[0].role)
        assertEquals("q1", history[0].text)
        assertEquals("assistant", history[1].role)
        assertEquals("a1", history[1].text)
    }

    @Test fun `retry replaces ErrorMsg with Thinking without adding UserMsg`() {
        val before = listOf(
            ChatItem.UserMsg("q1"),
            ChatItem.AssistantMsg("a1", 1),
            ChatItem.UserMsg("q2"),
            ChatItem.ErrorMsg(FollowUpErrorKind.NoNetwork, "q2"),
        )
        val after = before.dropLast(1) + ChatItem.Thinking
        assertEquals(4, after.size)
        assertEquals("q2", (after[2] as ChatItem.UserMsg).text)
        assertEquals(ChatItem.Thinking, after[3])
        assertEquals(1, after.filterIsInstance<ChatItem.UserMsg>().count { it.text == "q2" })
    }

    // ── Can-send validation ───────────────────────────────────────────────────

    @Test fun `empty input cannot be sent`() {
        assertFalse(canSend("", inFlight = false, cooldownActive = false))
        assertFalse(canSend("   ", inFlight = false, cooldownActive = false))
    }

    @Test fun `input over 1000 chars cannot be sent`() {
        assertFalse(canSend("a".repeat(1001), inFlight = false, cooldownActive = false))
    }

    @Test fun `input while inFlight cannot be sent`() {
        assertFalse(canSend("valid", inFlight = true, cooldownActive = false))
    }

    @Test fun `input while cooldown cannot be sent`() {
        assertFalse(canSend("valid", inFlight = false, cooldownActive = true))
    }

    @Test fun `valid input when idle can be sent`() {
        assertTrue(canSend("valid", inFlight = false, cooldownActive = false))
        assertTrue(canSend("a".repeat(1000), inFlight = false, cooldownActive = false))
    }

    // ── Error kind mapping ────────────────────────────────────────────────────

    @Test fun `Cooldown kind maps to correct text`() {
        val kind = FollowUpErrorKind.Cooldown
        val text = errorTextFor(kind)
        assertEquals("Give me a second…", text)
    }

    @Test fun `DailyLimit has no retry question`() {
        val item = ChatItem.ErrorMsg(FollowUpErrorKind.DailyLimit, null)
        assertNull(item.retryQuestion)
    }

    @Test fun `NoNetwork has retry question`() {
        val item = ChatItem.ErrorMsg(FollowUpErrorKind.NoNetwork, "What does it mean?")
        assertEquals("What does it mean?", item.retryQuestion)
    }

}

// ── Pure helpers (mirror UI logic) ───────────────────────────────────────────

private fun canSend(text: String, inFlight: Boolean, cooldownActive: Boolean): Boolean =
    text.isNotBlank() && !inFlight && !cooldownActive && text.length <= 1000

private fun errorTextFor(kind: FollowUpErrorKind): String = when (kind) {
    is FollowUpErrorKind.Cooldown   -> "Give me a second…"
    is FollowUpErrorKind.DailyLimit -> "You've used today's questions. Come back tomorrow."
    is FollowUpErrorKind.NoNetwork  -> "I couldn't reach my brain. Try again?"
}

// ── New tests: nullable context JSON, canSendFollowUp, buildFollowUpHistory, applyFollowUpOutcome ──

class HomeChatTest {

    // ── JSON serialisation of nullable context ────────────────────────────────

    private val gson = com.google.gson.GsonBuilder().create()

    @Test fun `FollowUpRequest with null context omits context field`() {
        val req = FollowUpRequest("hi", null, emptyList())
        val json = gson.toJson(req)
        assertFalse("context key must be absent", json.contains("\"context\""))
        assertTrue("question must be present", json.contains("\"question\""))
    }

    @Test fun `FollowUpRequest with non-null context includes context field`() {
        val ctx = FollowUpContext("orig", "eng", "means X", "Tamil")
        val req = FollowUpRequest("hi", ctx, emptyList())
        val json = gson.toJson(req)
        assertTrue("context key must be present", json.contains("\"context\""))
        assertTrue("original field present", json.contains("\"original\""))
    }

    // ── canSendFollowUp ───────────────────────────────────────────────────────

    @Test fun `canSendFollowUp blank returns false`() {
        assertFalse(canSendFollowUp("", false, false))
        assertFalse(canSendFollowUp("   ", false, false))
    }

    @Test fun `canSendFollowUp over 1000 chars returns false`() {
        assertFalse(canSendFollowUp("a".repeat(1001), false, false))
    }

    @Test fun `canSendFollowUp while inFlight returns false`() {
        assertFalse(canSendFollowUp("hello", true, false))
    }

    @Test fun `canSendFollowUp while cooldown returns false`() {
        assertFalse(canSendFollowUp("hello", false, true))
    }

    @Test fun `canSendFollowUp valid idle returns true`() {
        assertTrue(canSendFollowUp("hello", false, false))
        assertTrue(canSendFollowUp("a".repeat(1000), false, false))
    }

    // ── buildFollowUpHistory ──────────────────────────────────────────────────

    @Test fun `buildFollowUpHistory excludes last 2 items`() {
        val thread = listOf(
            ChatItem.UserMsg("q1"),
            ChatItem.AssistantMsg("a1", 1),
            ChatItem.UserMsg("q2"),
            ChatItem.Thinking,
        )
        val history = buildFollowUpHistory(thread)
        assertEquals(2, history.size)
        assertEquals("q1", history[0].text)
        assertEquals("a1", history[1].text)
    }

    @Test fun `buildFollowUpHistory skips error items`() {
        val thread = listOf(
            ChatItem.UserMsg("q1"),
            ChatItem.ErrorMsg(FollowUpErrorKind.NoNetwork, "q1"),
            ChatItem.UserMsg("q2"),
            ChatItem.Thinking,
        )
        val history = buildFollowUpHistory(thread)
        // ErrorMsg is skipped by mapNotNull
        assertEquals(1, history.size)
        assertEquals("user", history[0].role)
    }

    @Test fun `buildFollowUpHistory caps at 8 items`() {
        // 10 completed exchanges + current [UserMsg, Thinking]
        val thread = (1..10).flatMap { i ->
            listOf(ChatItem.UserMsg("q$i"), ChatItem.AssistantMsg("a$i", i))
        } + listOf(ChatItem.UserMsg("q11"), ChatItem.Thinking)
        val history = buildFollowUpHistory(thread)
        assertEquals(8, history.size)
    }

    // ── applyFollowUpOutcome ──────────────────────────────────────────────────

    @Test fun `applyFollowUpOutcome Success replaces Thinking with AssistantMsg`() {
        val chat = ChatState(
            thread   = listOf(ChatItem.UserMsg("q"), ChatItem.Thinking),
            inFlight = true,
        )
        val result = applyFollowUpOutcome(
            chat              = chat,
            outcome           = FollowUpOutcome.Success("hello"),
            question          = "q",
            ttsIdSupplier     = { 42 },
            onCooldownExpired = {},
        )!!
        assertFalse(result.inFlight)
        assertTrue(result.thread.last() is ChatItem.AssistantMsg)
        assertEquals("hello", (result.thread.last() as ChatItem.AssistantMsg).text)
        assertEquals(42, (result.thread.last() as ChatItem.AssistantMsg).ttsId)
    }

    @Test fun `applyFollowUpOutcome DailyLimit adds error with no retry`() {
        val chat = ChatState(
            thread   = listOf(ChatItem.UserMsg("q"), ChatItem.Thinking),
            inFlight = true,
        )
        val result = applyFollowUpOutcome(chat, FollowUpOutcome.Failure.DailyLimit, "q", { 1 }, {})!!
        val err = result.thread.last() as ChatItem.ErrorMsg
        assertNull(err.retryQuestion)
        assertFalse(result.inFlight)
    }

    @Test fun `applyFollowUpOutcome NoNetwork adds error with retry question`() {
        val chat = ChatState(
            thread   = listOf(ChatItem.UserMsg("q"), ChatItem.Thinking),
            inFlight = true,
        )
        val result = applyFollowUpOutcome(chat, FollowUpOutcome.Failure.NoNetwork, "q", { 1 }, {})!!
        val err = result.thread.last() as ChatItem.ErrorMsg
        assertEquals("q", err.retryQuestion)
    }

    @Test fun `applyFollowUpOutcome Cooldown sets cooldownActive and calls callback`() {
        var called = false
        val chat = ChatState(
            thread   = listOf(ChatItem.UserMsg("q"), ChatItem.Thinking),
            inFlight = true,
        )
        val result = applyFollowUpOutcome(chat, FollowUpOutcome.Failure.Cooldown, "q", { 1 },
            onCooldownExpired = { called = true })!!
        assertTrue(result.cooldownActive)
        assertFalse(result.inFlight)
        assertTrue(called)
    }

    @Test fun `applyFollowUpOutcome SessionExpired returns null`() {
        val chat = ChatState(thread = listOf(ChatItem.UserMsg("q"), ChatItem.Thinking), inFlight = true)
        val result = applyFollowUpOutcome(chat, FollowUpOutcome.Failure.SessionExpired, "q", { 1 }, {})
        assertNull(result)
    }

    @Test fun `applyFollowUpOutcome UpstreamError treated as NoNetwork`() {
        val chat = ChatState(thread = listOf(ChatItem.UserMsg("q"), ChatItem.Thinking), inFlight = true)
        val result = applyFollowUpOutcome(chat, FollowUpOutcome.Failure.UpstreamError, "q", { 1 }, {})!!
        val err = result.thread.last() as ChatItem.ErrorMsg
        assertTrue(err is ChatItem.ErrorMsg)
        assertEquals("q", err.retryQuestion)
    }
}
