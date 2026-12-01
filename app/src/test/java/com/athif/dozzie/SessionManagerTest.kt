package com.athif.dozzie

import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SessionManagerTest {

    @Before
    fun setUp() {
        // Start each test with a clean slate.
        SessionManager.acknowledgeSessionExpired()
    }

    @After
    fun tearDown() {
        // Don't leave a pending expiry that could affect other test classes.
        SessionManager.acknowledgeSessionExpired()
    }

    // ── Flag state ────────────────────────────────────────────────────────────

    @Test
    fun `sessionExpired is false before any notification`() {
        assertFalse(SessionManager.sessionExpired.value)
    }

    @Test
    fun `notifySessionExpired sets the flag to true`() {
        SessionManager.notifySessionExpired()
        assertTrue(SessionManager.sessionExpired.value)
    }

    @Test
    fun `acknowledgeSessionExpired resets the flag to false`() {
        SessionManager.notifySessionExpired()
        SessionManager.acknowledgeSessionExpired()
        assertFalse(SessionManager.sessionExpired.value)
    }

    // ── Durability: StateFlow replays current value to new subscribers ────────

    @Test
    fun `late subscriber receives session-expired flag without missing the event`() = runBlocking {
        // Fire the event before any collector is subscribed.
        SessionManager.notifySessionExpired()

        // A new subscriber (e.g. NavGraph after a config change) must still see it.
        // StateFlow always delivers its current value immediately upon subscription.
        val received = SessionManager.sessionExpired
            .filter { it }   // only care about the true value
            .first()         // suspends until one true value is received

        assertTrue(received)
    }

    @Test
    fun `after acknowledge, new subscriber does not see stale expiry event`() = runBlocking {
        SessionManager.notifySessionExpired()
        SessionManager.acknowledgeSessionExpired()   // simulate NavGraph having handled it

        // A new subscriber (e.g. after user signs back in and app restarts) must NOT
        // fire the session-expired handler again.
        val current = SessionManager.sessionExpired.value
        assertFalse("stale expiry event must not be visible after acknowledge", current)
    }
}
