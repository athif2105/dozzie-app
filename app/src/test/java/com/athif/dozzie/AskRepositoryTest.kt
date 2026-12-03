package com.athif.dozzie

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

/**
 * [AskRepository.ask] uses withContext(Dispatchers.Default) for the encode step, so JPEG
 * compression and base64 never run on the caller's dispatcher (Main in FloatingKoalaService).
 * [askWithBase64] is tested here directly — it is the encode-free path and verifies that
 * response parsing and error mapping are correct.  The encode path is exercised by
 * [computeScaledDimensions] tests: they confirm the size-cap logic without needing a Bitmap.
 */
class AskRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var service: AskApiService

    @Before fun setUp() {
        server = MockWebServer()
        server.start()
        service = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient.Builder().build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AskApiService::class.java)
    }

    @After fun tearDown() { server.shutdown() }

    private fun repo() = AskRepository(service, encodeImage = { "stub" })

    // ── Response parsing ──────────────────────────────────────────────────────

    @Test fun `full JSON response maps to Success with all fields`() {
        server.enqueue(MockResponse().setBody(
            """{"original":"元気ですか","english":"How are you?","meaning":"A greeting","reply":"..."}"""
        ))
        val outcome = kotlinx.coroutines.runBlocking { repo().askWithBase64("x") }
        assertTrue(outcome is AskOutcome.Success)
        val r = (outcome as AskOutcome.Success).response
        assertEquals("元気ですか",  r.original)
        assertEquals("How are you?", r.english)
        assertEquals("A greeting",   r.meaning)
    }

    @Test fun `only reply present — optional fields are null`() {
        server.enqueue(MockResponse().setBody("""{"reply":"I see text here."}"""))
        val outcome = kotlinx.coroutines.runBlocking { repo().askWithBase64("x") }
        assertTrue(outcome is AskOutcome.Success)
        val r = (outcome as AskOutcome.Success).response
        assertNull(r.original)
        assertNull(r.english)
        assertNull(r.meaning)
        assertEquals("I see text here.", r.reply)
    }

    @Test fun `explicit nulls in JSON are preserved as null`() {
        server.enqueue(MockResponse().setBody(
            """{"original":null,"english":null,"meaning":null,"reply":"only reply"}"""
        ))
        val outcome = kotlinx.coroutines.runBlocking { repo().askWithBase64("x") }
        val r = (outcome as AskOutcome.Success).response
        assertNull(r.original)
        assertNull(r.english)
        assertNull(r.meaning)
    }

    // ── Error mapping ─────────────────────────────────────────────────────────

    @Test fun `HTTP 400 maps to UpstreamError`() {
        server.enqueue(MockResponse().setResponseCode(400).setBody("{}"))
        val outcome = kotlinx.coroutines.runBlocking { repo().askWithBase64("x") }
        assertEquals(AskOutcome.Failure.UpstreamError, outcome)
    }

    @Test fun `HTTP 429 maps to RateLimited`() {
        server.enqueue(MockResponse().setResponseCode(429).setBody("{}"))
        val outcome = kotlinx.coroutines.runBlocking { repo().askWithBase64("x") }
        assertEquals(AskOutcome.Failure.RateLimited, outcome)
    }

    @Test fun `HTTP 502 maps to UpstreamError`() {
        server.enqueue(MockResponse().setResponseCode(502).setBody("{}"))
        val outcome = kotlinx.coroutines.runBlocking { repo().askWithBase64("x") }
        assertEquals(AskOutcome.Failure.UpstreamError, outcome)
    }

    @Test fun `HTTP 401 maps to SessionExpired`() {
        server.enqueue(MockResponse().setResponseCode(401).setBody("{}"))
        val outcome = kotlinx.coroutines.runBlocking { repo().askWithBase64("x") }
        assertEquals(AskOutcome.Failure.SessionExpired, outcome)
    }

    @Test fun `network timeout maps to NoNetwork`() {
        // Close connection immediately to simulate IOException
        server.enqueue(MockResponse().setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.DISCONNECT_AT_START))
        val outcome = kotlinx.coroutines.runBlocking { repo().askWithBase64("x") }
        assertEquals(AskOutcome.Failure.NoNetwork, outcome)
    }

    // ── computeScaledDimensions (bitmap size cap) ─────────────────────────────

    @Test fun `image smaller than 1280 — dimensions unchanged`() {
        assertEquals(Pair(640, 480), computeScaledDimensions(640, 480))
    }

    @Test fun `landscape image wider than 1280 — long edge capped`() {
        val (w, h) = computeScaledDimensions(2560, 1440)
        assertEquals(1280, w)
        assertEquals(720,  h)
    }

    @Test fun `portrait image taller than 1280 — long edge capped`() {
        val (w, h) = computeScaledDimensions(720, 2560)
        assertEquals(360,  w)
        assertEquals(1280, h)
    }

    @Test fun `exactly 1280 on long edge — dimensions unchanged`() {
        assertEquals(Pair(1280, 960), computeScaledDimensions(1280, 960))
    }

    // ── Cancellation — must NOT be swallowed ─────────────────────────────────

    @Test fun `CancellationException from service is rethrown`() {
        val fakeService = object : AskApiService {
            override suspend fun ask(request: AskRequest): AskResponse =
                throw kotlinx.coroutines.CancellationException("test cancel")
        }
        val repo = AskRepository(fakeService, encodeImage = { "stub" })
        var caughtCancel = false
        try {
            kotlinx.coroutines.runBlocking { repo.askWithBase64("x") }
        } catch (_: kotlinx.coroutines.CancellationException) {
            caughtCancel = true
        }
        assertTrue("CancellationException must propagate, not be mapped to Failure", caughtCancel)
    }

    @Test fun `OkHttp Canceled IOException becomes CancellationException`() {
        val fakeService = object : AskApiService {
            override suspend fun ask(request: AskRequest): AskResponse =
                throw java.io.IOException("Canceled")
        }
        val repo = AskRepository(fakeService, encodeImage = { "stub" })
        var caughtCancel = false
        try {
            kotlinx.coroutines.runBlocking { repo.askWithBase64("x") }
        } catch (_: kotlinx.coroutines.CancellationException) {
            caughtCancel = true
        }
        assertTrue("IOException(Canceled) must become CancellationException", caughtCancel)
    }

    @Test fun `SocketTimeoutException maps to ServerWaking`() {
        val fakeService = object : AskApiService {
            override suspend fun ask(request: AskRequest): AskResponse =
                throw java.net.SocketTimeoutException("connect timed out")
        }
        val repo = AskRepository(fakeService, encodeImage = { "stub" })
        val outcome = kotlinx.coroutines.runBlocking { repo.askWithBase64("x") }
        assertEquals(AskOutcome.Failure.ServerWaking, outcome)
    }

    // ── mapHttpCode ───────────────────────────────────────────────────────────

    @Test fun `mapHttpCode covers all branches`() {
        assertEquals(AskOutcome.Failure.RateLimited,    mapHttpCode(429))
        assertEquals(AskOutcome.Failure.SessionExpired,  mapHttpCode(401))
        assertEquals(AskOutcome.Failure.UpstreamError,  mapHttpCode(400))
        assertEquals(AskOutcome.Failure.UpstreamError,  mapHttpCode(500))
        assertEquals(AskOutcome.Failure.UpstreamError,  mapHttpCode(502))
    }
}
