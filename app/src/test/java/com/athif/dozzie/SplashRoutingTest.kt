package com.athif.dozzie

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for [computeStartDestination].
 *
 * No Android dependencies — runs on plain JVM.
 * Each test flips exactly one flag from the "fully-onboarded" baseline to verify
 * that the correct incomplete step is detected and routed to.
 */
class SplashRoutingTest {

    // Helper: start from a fully-onboarded user and override individual flags.
    private fun route(
        onboardingDone: Boolean = true,
        loggedIn:       Boolean = true,
        hasTokens:      Boolean = true,
        petChosen:      Boolean = true,
        overlayDone:    Boolean = true,
        selectedPet:    String  = "",
    ) = computeStartDestination(onboardingDone, loggedIn, hasTokens, petChosen, overlayDone, selectedPet)

    // ── 1. Onboarding slides not seen ────────────────────────────────────────

    @Test
    fun `onboarding not done routes to meet dozzie`() {
        assertEquals(Routes.MEET_DOZZIE, route(onboardingDone = false))
    }

    // ── 2. Not logged in ─────────────────────────────────────────────────────

    @Test
    fun `not logged in routes to auth`() {
        assertEquals(Routes.AUTH, route(loggedIn = false))
    }

    // ── 3. Process-death recovery: loggedIn flag survived but tokens were wiped

    @Test
    fun `logged in flag true but tokens missing routes to auth`() {
        assertEquals(Routes.AUTH, route(hasTokens = false))
    }

    // ── 4. Logged in but no pet chosen yet ───────────────────────────────────

    @Test
    fun `pet not chosen and no saved pet routes to choose dozzie`() {
        assertEquals(Routes.CHOOSE_DOZZIE, route(petChosen = false, selectedPet = ""))
    }

    // ── 5. Migration: petChosen flag absent but selectedPet written by older build

    @Test
    fun `pet flag not set but selectedPet non-empty skips picker (migration)`() {
        // Pre-flag installs have petChosen=false but a real selectedPet value.
        // The picker must NOT be shown again.
        assertEquals(Routes.HOME, route(petChosen = false, selectedPet = "koala"))
    }

    // ── 6. Pet chosen but overlay prompt not shown ───────────────────────────

    @Test
    fun `overlay prompt not done routes to overlay permission`() {
        assertEquals(Routes.OVERLAY_PERMISSION, route(overlayDone = false))
    }

    // ── 7. Fully onboarded ───────────────────────────────────────────────────

    @Test
    fun `all steps complete routes to home`() {
        assertEquals(Routes.HOME, route())
    }
}
