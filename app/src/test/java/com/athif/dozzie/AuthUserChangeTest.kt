package com.athif.dozzie

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [shouldClearPetChoice].
 *
 * No Android dependencies — runs on plain JVM.
 */
class AuthUserChangeTest {

    // ── 1. First sign-in: no previous user, do NOT clear ─────────────────────

    @Test
    fun `empty previous userId (first sign-in) does not clear pet choice`() {
        assertFalse(shouldClearPetChoice(previousUserId = "", newUserId = "user-abc"))
    }

    // ── 2. Same user returns (e.g. after session expiry), do NOT clear ────────

    @Test
    fun `same userId does not clear pet choice`() {
        assertFalse(shouldClearPetChoice(previousUserId = "user-abc", newUserId = "user-abc"))
    }

    // ── 3. Different user signs in on same device, DO clear ───────────────────

    @Test
    fun `different userId clears pet choice`() {
        assertTrue(shouldClearPetChoice(previousUserId = "user-abc", newUserId = "user-xyz"))
    }
}
