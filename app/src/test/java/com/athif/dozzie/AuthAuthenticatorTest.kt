package com.athif.dozzie

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class AuthAuthenticatorTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    // ── Helper: build an OkHttpClient backed by the authenticator under test ──

    private fun buildClient(
        getAccessToken:  () -> String?,
        getRefreshToken: () -> String?,
        saveTokens:      (String, String, Long) -> Unit,
        doRefresh:       (String) -> RefreshResponse,
    ): Pair<OkHttpClient, AuthAuthenticator> {
        val auth = AuthAuthenticator(
            getAccessToken  = getAccessToken,
            getRefreshToken = getRefreshToken,
            saveTokens      = saveTokens,
            doRefresh       = doRefresh,
        )
        // Mirror the real ApiClient setup: AuthInterceptor adds the Authorization
        // header so authenticate() receives it in response.request and the
        // single-flight check ("token that failed" vs current token) works correctly.
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(accessToken = getAccessToken))
            .authenticator(auth)
            .build()
        return Pair(client, auth)
    }

    // ── Test 1: 401 triggers refresh, then retries with new token ─────────────

    @Test
    fun `401 triggers refresh and retries with new access token`() {
        // Server returns 401 on first call, then 200 on the retry.
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))

        val refreshCalled = AtomicInteger(0)
        val newAccessToken = "new.access.token"
        val newRefreshToken = "new.refresh.token"
        val newExpiresAt = 9999999999000L

        val savedTokens = AtomicReference<Triple<String, String, Long>>()

        val (client, _) = buildClient(
            getAccessToken  = { "old.access.token" },
            getRefreshToken = { "old.refresh.token" },
            saveTokens      = { a, r, e -> savedTokens.set(Triple(a, r, e)) },
            doRefresh       = { _ ->
                refreshCalled.incrementAndGet()
                RefreshResponse(newAccessToken, newRefreshToken, newExpiresAt)
            },
        )

        val response = client.newCall(
            Request.Builder().url(server.url("/pet/data")).build()
        ).execute()

        assertEquals(200, response.code)
        assertEquals(1, refreshCalled.get())
        // The retry request must carry the new token.
        val retryRequest = server.takeRequest()   // first  — 401
        server.takeRequest()                      // second — 200
        assertEquals(newAccessToken, savedTokens.get().first)
        assertEquals(newRefreshToken, savedTokens.get().second)
        assertEquals(newExpiresAt, savedTokens.get().third)
    }

    // ── Test 2: two parallel 401s cause exactly one refresh call ──────────────

    @Test
    fun `two parallel 401s cause exactly one refresh call`() {
        val refreshCallCount = AtomicInteger(0)
        val newToken = "refreshed.token"

        // Shared mutable token state: saveTokens updates it so the second thread's
        // getAccessToken() returns the refreshed token and detects that a refresh
        // already happened (the single-flight guard in AuthAuthenticator).
        val storedAccessToken = AtomicReference("stale.token")

        // We use a real lock instead of MockWebServer here because we need
        // fine-grained control over the concurrent authentication flow.
        val firstRefreshStarted = CountDownLatch(1)
        val firstRefreshMayFinish = CountDownLatch(1)

        val auth = AuthAuthenticator(
            getAccessToken  = { storedAccessToken.get() },
            getRefreshToken = { "refresh.token" },
            saveTokens      = { a, _, _ -> storedAccessToken.set(a) },
            doRefresh       = { _ ->
                val callIndex = refreshCallCount.incrementAndGet()
                if (callIndex == 1) {
                    // Signal that the first refresh has started, then wait.
                    firstRefreshStarted.countDown()
                    firstRefreshMayFinish.await(5, TimeUnit.SECONDS)
                }
                RefreshResponse(newToken, "new.refresh", 9999999999000L)
            },
        )

        // Simulate two threads each holding a fake 401 response.
        val results = mutableListOf<Request?>()
        val lock = Any()

        fun makeResponse(url: String): okhttp3.Response {
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer stale.token")
                .build()
            return okhttp3.Response.Builder()
                .request(req)
                .protocol(okhttp3.Protocol.HTTP_1_1)
                .code(401)
                .message("Unauthorized")
                .build()
        }

        val executor = Executors.newFixedThreadPool(2)
        val done = CountDownLatch(2)

        // Thread 1 calls authenticate() first.
        executor.submit {
            val result = auth.authenticate(null, makeResponse("${server.url("/pet/data")}"))
            synchronized(lock) { results.add(result) }
            done.countDown()
        }

        // Wait for thread 1 to enter doRefresh, then launch thread 2.
        firstRefreshStarted.await(5, TimeUnit.SECONDS)

        executor.submit {
            val result = auth.authenticate(null, makeResponse("${server.url("/pet/list")}"))
            synchronized(lock) { results.add(result) }
            done.countDown()
        }

        // Let thread 1's refresh complete.
        firstRefreshMayFinish.countDown()
        done.await(10, TimeUnit.SECONDS)
        executor.shutdown()

        // Exactly one refresh call despite two threads.
        assertEquals(1, refreshCallCount.get())
        // Both threads should get a valid retry request with the new token.
        assertEquals(2, results.size)
        results.forEach { req ->
            assertEquals("Bearer $newToken", req?.header("Authorization"))
        }
    }

    // ── Test 3: server revokes token (401/403) → fires onRefreshFailed ────────

    @Test
    fun `token revoked response fires onRefreshFailed and does not loop`() {
        // Server: 401 → authenticator fires → doRefresh throws TokenRevokedException
        server.enqueue(MockResponse().setResponseCode(401))

        val failureFired = AtomicInteger(0)

        val (client, auth) = buildClient(
            getAccessToken  = { "token" },
            getRefreshToken = { "refresh" },
            saveTokens      = { _, _, _ -> },
            doRefresh       = { _ -> throw TokenRevokedException(401) },
        )
        auth.onRefreshFailed = { failureFired.incrementAndGet() }

        val response = client.newCall(
            Request.Builder().url(server.url("/pet/data")).build()
        ).execute()

        assertEquals(401, response.code)
        assertEquals(1, failureFired.get())
        assertEquals(1, server.requestCount)   // no retry
    }

    // ── Test 5: network/5xx error does NOT fire onRefreshFailed ──────────────

    @Test
    fun `network error during refresh does not fire onRefreshFailed`() {
        // Server: 401 → authenticator fires → doRefresh throws generic Exception
        server.enqueue(MockResponse().setResponseCode(401))

        val failureFired = AtomicInteger(0)

        val (client, auth) = buildClient(
            getAccessToken  = { "token" },
            getRefreshToken = { "refresh" },
            saveTokens      = { _, _, _ -> },
            doRefresh       = { _ -> throw Exception("simulated network error") },
        )
        auth.onRefreshFailed = { failureFired.incrementAndGet() }

        val response = client.newCall(
            Request.Builder().url(server.url("/pet/data")).build()
        ).execute()

        // OkHttp forwards the original 401 (authenticate returned null).
        assertEquals(401, response.code)
        // onRefreshFailed must NOT have fired — keep the user signed in.
        assertEquals(0, failureFired.get())
        assertEquals(1, server.requestCount)   // no retry
    }

    // ── Test 4: 401 from /auth/refresh is never re-authenticated ─────────────

    @Test
    fun `401 from auth-refresh endpoint is not re-authenticated`() {
        server.enqueue(MockResponse().setResponseCode(401))

        val refreshCalled = AtomicInteger(0)

        val (client, _) = buildClient(
            getAccessToken  = { "token" },
            getRefreshToken = { "refresh" },
            saveTokens      = { _, _, _ -> },
            doRefresh       = { _ ->
                refreshCalled.incrementAndGet()
                RefreshResponse("new", "new-refresh", 9999999999000L)
            },
        )

        val response = client.newCall(
            Request.Builder().url(server.url("/auth/refresh")).build()
        ).execute()

        assertEquals(401, response.code)
        assertEquals(0, refreshCalled.get())   // refresh must never be called
        assertEquals(1, server.requestCount)   // no retry
    }

    // ── Test 6: request with no Authorization header is not retried ───────────

    @Test
    fun `401 on request with no Authorization header does not refresh or retry`() {
        server.enqueue(MockResponse().setResponseCode(401))

        val refreshCalled = AtomicInteger(0)

        // Build the client WITHOUT AuthInterceptor so the outgoing request
        // carries no Authorization header — simulates an unauthenticated call.
        val auth = AuthAuthenticator(
            getAccessToken  = { "token" },
            getRefreshToken = { "refresh" },
            saveTokens      = { _, _, _ -> },
            doRefresh       = { _ ->
                refreshCalled.incrementAndGet()
                RefreshResponse("new", "new-refresh", 9999999999000L)
            },
        )
        val client = OkHttpClient.Builder().authenticator(auth).build()

        val response = client.newCall(
            Request.Builder().url(server.url("/pet/data")).build()
        ).execute()

        assertEquals(401, response.code)
        assertEquals(0, refreshCalled.get())   // doRefresh must not be called
        assertEquals(1, server.requestCount)   // no retry
    }
}
