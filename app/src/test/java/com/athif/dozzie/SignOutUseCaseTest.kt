package com.athif.dozzie

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class SignOutUseCaseTest {

    // ── Test 1: successful logout wipes all local state ───────────────────────

    @Test
    fun `successful logout wipes all local auth state`() = runBlocking {
        val logoutCalled   = AtomicBoolean(false)
        val tokensCleared  = AtomicBoolean(false)
        val profileCleared = AtomicBoolean(false)
        val bubbleDisabled = AtomicBoolean(false)
        val loggedOut      = AtomicBoolean(false)

        val historyCleared = AtomicBoolean(false)

        SignOutUseCase(
            getRefreshToken  = { "valid.refresh.token" },
            doLogout         = { _ -> logoutCalled.set(true) },
            clearTokens      = { tokensCleared.set(true) },
            clearProfile     = { profileCleared.set(true) },
            setBubbleOff     = { bubbleDisabled.set(true) },
            setLoggedOut     = { loggedOut.set(true) },
            clearChatHistory = { historyCleared.set(true) },
        ).invoke()

        assertTrue("logout was called",    logoutCalled.get())
        assertTrue("tokens were cleared",  tokensCleared.get())
        assertTrue("profile was cleared",  profileCleared.get())
        assertTrue("bubble was disabled",  bubbleDisabled.get())
        assertTrue("logged out was set",   loggedOut.get())
        assertTrue("history was cleared",  historyCleared.get())
    }

    // ── Test 2: logout failure still wipes all local state ───────────────────

    @Test
    fun `logout network failure still wipes all local auth state`() = runBlocking {
        val logoutAttempted = AtomicInteger(0)
        val tokensCleared   = AtomicBoolean(false)
        val profileCleared  = AtomicBoolean(false)
        val bubbleDisabled  = AtomicBoolean(false)
        val loggedOut       = AtomicBoolean(false)

        val historyCleared = AtomicBoolean(false)

        SignOutUseCase(
            getRefreshToken  = { "valid.refresh.token" },
            doLogout         = { _ ->
                logoutAttempted.incrementAndGet()
                throw Exception("network offline")
            },
            clearTokens      = { tokensCleared.set(true) },
            clearProfile     = { profileCleared.set(true) },
            setBubbleOff     = { bubbleDisabled.set(true) },
            setLoggedOut     = { loggedOut.set(true) },
            clearChatHistory = { historyCleared.set(true) },
        ).invoke()

        // Logout was attempted (best-effort) but failed.
        assertEquals(1, logoutAttempted.get())
        // Local state must still be wiped.
        assertTrue("tokens were cleared despite logout failure",  tokensCleared.get())
        assertTrue("profile was cleared despite logout failure",  profileCleared.get())
        assertTrue("bubble was disabled despite logout failure",  bubbleDisabled.get())
        assertTrue("logged out was set despite logout failure",   loggedOut.get())
        assertTrue("history was cleared despite logout failure",  historyCleared.get())
    }

    // ── Test 3: session-expired path (no refresh token) skips backend call ───

    @Test
    fun `session expiry with null refresh token skips logout and still wipes state`() = runBlocking {
        val logoutCalled  = AtomicBoolean(false)
        val tokensCleared = AtomicBoolean(false)
        val loggedOut     = AtomicBoolean(false)

        val historyCleared = AtomicBoolean(false)

        SignOutUseCase(
            getRefreshToken  = { null },
            doLogout         = { _ -> logoutCalled.set(true) },
            clearTokens      = { tokensCleared.set(true) },
            clearProfile     = { },
            setBubbleOff     = { },
            setLoggedOut     = { loggedOut.set(true) },
            clearChatHistory = { historyCleared.set(true) },
        ).invoke()

        assertTrue("logout was NOT called when token is null",  !logoutCalled.get())
        assertTrue("tokens were cleared",                       tokensCleared.get())
        assertTrue("logged out was set",                        loggedOut.get())
        assertTrue("history was cleared",                       historyCleared.get())
    }
}
