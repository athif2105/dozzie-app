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

    @Test fun `502 returns Busy`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(502).setBody("""{"detail":"bad gateway"}"""))
        val result = repository.followUp("q", ctx, emptyList())
        assertEquals(FollowUpOutcome.Failure.Busy, result)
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

    @Test fun `mapFollowUpHttpError 500 returns Busy`() {
        assertEquals(FollowUpOutcome.Failure.Busy, mapFollowUpHttpError(500, ""))
    }

    @Test fun `mapFollowUpHttpError unknown code returns UpstreamError`() {
        assertEquals(FollowUpOutcome.Failure.UpstreamError, mapFollowUpHttpError(418, ""))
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
        // Use a fixed timestamp so the data-class equality is deterministic
        assertEquals(
            listOf(ChatItem.UserMsg("x", createdAtMs = 0L), ChatItem.Thinking),
            listOf(ChatItem.UserMsg("x", createdAtMs = 0L), ChatItem.Thinking),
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
    is FollowUpErrorKind.NoNetwork  -> "I can't connect. Check your internet and try again?"
    is FollowUpErrorKind.Slow       -> "Dozzie is taking too long. Try again?"
    is FollowUpErrorKind.Busy       -> "Dozzie's brain is busy right now. Try again?"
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

    @Test fun `applyFollowUpOutcome UpstreamError treated as Busy`() {
        val chat = ChatState(thread = listOf(ChatItem.UserMsg("q"), ChatItem.Thinking), inFlight = true)
        val result = applyFollowUpOutcome(chat, FollowUpOutcome.Failure.UpstreamError, "q", { 1 }, {})!!
        val err = result.thread.last() as ChatItem.ErrorMsg
        assertEquals(FollowUpErrorKind.Busy, err.kind)
        assertEquals("q", err.retryQuestion)
    }

    // ── Slow and Busy outcomes ────────────────────────────────────────────────

    @Test fun `applyFollowUpOutcome Slow adds error with retry question`() {
        val chat = ChatState(thread = listOf(ChatItem.UserMsg("q"), ChatItem.Thinking), inFlight = true)
        val result = applyFollowUpOutcome(chat, FollowUpOutcome.Failure.Slow, "q", { 1 }, {})!!
        val err = result.thread.last() as ChatItem.ErrorMsg
        assertEquals(FollowUpErrorKind.Slow, err.kind)
        assertEquals("q", err.retryQuestion)
        assertFalse(result.inFlight)
    }

    @Test fun `applyFollowUpOutcome Busy adds error with retry question`() {
        val chat = ChatState(thread = listOf(ChatItem.UserMsg("q"), ChatItem.Thinking), inFlight = true)
        val result = applyFollowUpOutcome(chat, FollowUpOutcome.Failure.Busy, "q", { 1 }, {})!!
        val err = result.thread.last() as ChatItem.ErrorMsg
        assertEquals(FollowUpErrorKind.Busy, err.kind)
        assertEquals("q", err.retryQuestion)
    }

    // ── AssistantMsg defaults ─────────────────────────────────────────────────

    @Test fun `AssistantMsg defaults rating to NONE`() {
        val msg = ChatItem.AssistantMsg("hi", 1)
        assertEquals(Rating.NONE, msg.rating)
    }

    @Test fun `AssistantMsg createdAtMs is recent`() {
        val before = System.currentTimeMillis()
        val msg    = ChatItem.AssistantMsg("hi", 1)
        val after  = System.currentTimeMillis()
        assertTrue(msg.createdAtMs in before..after)
    }

    // ── toggleRating ──────────────────────────────────────────────────────────

    @Test fun `toggleRating NONE tapped UP returns UP`() {
        assertEquals(Rating.UP, toggleRating(Rating.NONE, Rating.UP))
    }

    @Test fun `toggleRating UP tapped UP returns NONE`() {
        assertEquals(Rating.NONE, toggleRating(Rating.UP, Rating.UP))
    }

    @Test fun `toggleRating UP tapped DOWN returns DOWN`() {
        assertEquals(Rating.DOWN, toggleRating(Rating.UP, Rating.DOWN))
    }

    // ── applyRating ───────────────────────────────────────────────────────────

    @Test fun `applyRating updates matching ttsId`() {
        val thread = listOf(
            ChatItem.UserMsg("q"),
            ChatItem.AssistantMsg("a", ttsId = 7),
        )
        val result = applyRating(thread, 7, Rating.UP)
        val msg = result[1] as ChatItem.AssistantMsg
        assertEquals(Rating.UP, msg.rating)
    }

    @Test fun `applyRating leaves non-matching ttsIds unchanged`() {
        val thread = listOf(
            ChatItem.AssistantMsg("a", ttsId = 1),
            ChatItem.AssistantMsg("b", ttsId = 2),
        )
        val result = applyRating(thread, 1, Rating.DOWN)
        assertEquals(Rating.NONE, (result[1] as ChatItem.AssistantMsg).rating)
    }

    // ── applyStop ─────────────────────────────────────────────────────────────

    @Test fun `applyStop removes Thinking if last item`() {
        val chat = ChatState(
            thread   = listOf(ChatItem.UserMsg("q"), ChatItem.Thinking),
            inFlight = true,
        )
        val result = applyStop(chat)
        assertEquals(1, result.thread.size)
        assertFalse(result.inFlight)
    }

    @Test fun `applyStop is idempotent when last item is not Thinking`() {
        val chat = ChatState(
            thread   = listOf(ChatItem.UserMsg("q"), ChatItem.AssistantMsg("a", 1)),
            inFlight = false,
        )
        val result = applyStop(chat)
        assertEquals(2, result.thread.size)
        assertFalse(result.inFlight)
    }

    @Test fun `applyStop on empty thread just clears inFlight`() {
        val chat = ChatState(thread = emptyList(), inFlight = true)
        val result = applyStop(chat)
        assertTrue(result.thread.isEmpty())
        assertFalse(result.inFlight)
    }

    // ── prepareRegenerate ─────────────────────────────────────────────────────

    @Test fun `prepareRegenerate happy path drops last AssistantMsg and adds Thinking`() {
        val chat = ChatState(
            thread = listOf(
                ChatItem.UserMsg("q"),
                ChatItem.AssistantMsg("a", 1),
            ),
        )
        val (newState, question) = prepareRegenerate(chat)!!
        assertEquals(2, newState.thread.size)
        assertEquals(ChatItem.Thinking, newState.thread[1])
        assertEquals("q", question)
        assertTrue(newState.inFlight)
    }

    @Test fun `prepareRegenerate returns null when inFlight`() {
        val chat = ChatState(
            thread   = listOf(ChatItem.UserMsg("q"), ChatItem.AssistantMsg("a", 1)),
            inFlight = true,
        )
        assertNull(prepareRegenerate(chat))
    }

    @Test fun `prepareRegenerate returns null when cooldown active`() {
        val chat = ChatState(
            thread         = listOf(ChatItem.UserMsg("q"), ChatItem.AssistantMsg("a", 1)),
            cooldownActive = true,
        )
        assertNull(prepareRegenerate(chat))
    }

    @Test fun `prepareRegenerate returns null when last item is not AssistantMsg`() {
        val chat = ChatState(thread = listOf(ChatItem.UserMsg("q"), ChatItem.Thinking))
        assertNull(prepareRegenerate(chat))
    }

    // ── prepareEdit ───────────────────────────────────────────────────────────

    @Test fun `prepareEdit truncates from last UserMsg and appends new UserMsg plus Thinking`() {
        // Thread: [UserMsg("original"), AssistantMsg]
        // Last UserMsg is at index 0; take(0) = [], so result is [UserMsg("edited"), Thinking]
        val chat = ChatState(
            thread = listOf(
                ChatItem.UserMsg("original"),
                ChatItem.AssistantMsg("first answer", 1),
            ),
        )
        val (newState, question) = prepareEdit(chat, "edited")!!
        assertEquals(2, newState.thread.size)
        assertEquals("edited", (newState.thread[0] as ChatItem.UserMsg).text)
        assertEquals(ChatItem.Thinking, newState.thread[1])
        assertEquals("edited", question)
        assertTrue(newState.inFlight)
    }

    @Test fun `prepareEdit keeps history before the edited message`() {
        val chat = ChatState(
            thread = listOf(
                ChatItem.UserMsg("q1"),
                ChatItem.AssistantMsg("a1", 1),
                ChatItem.UserMsg("q2"),
                ChatItem.AssistantMsg("a2", 2),
            ),
        )
        val (newState, _) = prepareEdit(chat, "q2 edited")!!
        // Keeps q1, a1; replaces q2, a2 with q2edited + Thinking
        assertEquals(4, newState.thread.size)
        assertEquals("q1", (newState.thread[0] as ChatItem.UserMsg).text)
        assertEquals("a1", (newState.thread[1] as ChatItem.AssistantMsg).text)
        assertEquals("q2 edited", (newState.thread[2] as ChatItem.UserMsg).text)
        assertEquals(ChatItem.Thinking, newState.thread[3])
    }

    @Test fun `prepareEdit returns null when inFlight`() {
        val chat = ChatState(
            thread   = listOf(ChatItem.UserMsg("q"), ChatItem.AssistantMsg("a", 1)),
            inFlight = true,
        )
        assertNull(prepareEdit(chat, "new"))
    }

    @Test fun `prepareEdit returns null when no UserMsg in thread`() {
        val chat = ChatState(thread = listOf(ChatItem.AssistantMsg("a", 1)))
        assertNull(prepareEdit(chat, "new"))
    }

    // ── replyAgeLabel ─────────────────────────────────────────────────────────

    @Test fun `replyAgeLabel returns just now for sub-minute diff`() {
        val now = System.currentTimeMillis()
        assertEquals("just now", replyAgeLabel(now - 30_000L, now))
        assertEquals("just now", replyAgeLabel(now, now))
    }

    @Test fun `replyAgeLabel returns Nm ago for under 1 hour`() {
        val now = System.currentTimeMillis()
        assertEquals("5m ago", replyAgeLabel(now - 5 * 60_000L, now))
        assertEquals("59m ago", replyAgeLabel(now - 59 * 60_000L, now))
    }

    @Test fun `replyAgeLabel returns Nh ago for under 24 hours`() {
        val now = System.currentTimeMillis()
        assertEquals("1h ago", replyAgeLabel(now - 60 * 60_000L, now))
        assertEquals("3h ago", replyAgeLabel(now - 3 * 60 * 60_000L, now))
    }

    @Test fun `replyAgeLabel returns date for 24h or more`() {
        val now = System.currentTimeMillis()
        val label = replyAgeLabel(now - 25 * 60 * 60_000L, now)
        // Should contain a month abbreviation and day number — not "ago"
        assertFalse("should not contain 'ago'", label.contains("ago"))
    }

    // ── Error mapping for SocketTimeout and 5xx ───────────────────────────────

    @Test fun `SocketTimeoutException maps to Slow`() = runBlocking {
        val fake = object : FollowUpApiService {
            override suspend fun followUp(request: FollowUpRequest): FollowUpResponse {
                throw java.net.SocketTimeoutException("connect timed out")
            }
        }
        val result = FollowUpRepository(fake).followUp("q", null, emptyList())
        assertEquals(FollowUpOutcome.Failure.Slow, result)
    }

    @Test fun `InterruptedIOException maps to Slow`() = runBlocking {
        val fake = object : FollowUpApiService {
            override suspend fun followUp(request: FollowUpRequest): FollowUpResponse {
                throw java.io.InterruptedIOException("timeout")
            }
        }
        val result = FollowUpRepository(fake).followUp("q", null, emptyList())
        assertEquals(FollowUpOutcome.Failure.Slow, result)
    }

    @Test fun `UnknownHostException maps to NoNetwork`() = runBlocking {
        val fake = object : FollowUpApiService {
            override suspend fun followUp(request: FollowUpRequest): FollowUpResponse {
                throw java.net.UnknownHostException("No address associated with hostname")
            }
        }
        val result = FollowUpRepository(fake).followUp("q", null, emptyList())
        assertEquals(FollowUpOutcome.Failure.NoNetwork, result)
    }
}
