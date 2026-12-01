package com.athif.dozzie

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.athif.dozzie.ui.theme.KoalaCream
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * Pure routing function — no Android or Compose dependencies — so it can be
 * unit-tested without a device or Robolectric.
 *
 * Order matches the required onboarding steps:
 *  1. App onboarding slides
 *  2. Auth (or process-death recovery when tokens are missing)
 *  3. Pet picker
 *  4. Overlay permission prompt
 *  5. Home
 *
 * Migration: pre-flag installs that have a non-empty [selectedPet] but never wrote
 * [petChosen] are treated as having chosen — the picker is not shown again.
 */
internal fun computeStartDestination(
    onboardingDone: Boolean,
    loggedIn:       Boolean,
    hasTokens:      Boolean,
    petChosen:      Boolean,
    overlayDone:    Boolean,
    selectedPet:    String = "",
): String = when {
    !onboardingDone                             -> Routes.MEET_DOZZIE
    !loggedIn || !hasTokens                     -> Routes.AUTH
    !(petChosen || selectedPet.isNotEmpty())    -> Routes.CHOOSE_DOZZIE
    !overlayDone                                -> Routes.OVERLAY_PERMISSION
    else                                        -> Routes.HOME
}

@Composable
fun SplashScreen(navController: NavController) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        delay(1800)
        val onboardingDone = AppPreferences.onboardingDone(context).first()
        val loggedIn       = AppPreferences.isLoggedIn(context).first()
        val petChosen      = AppPreferences.petChosen(context).first()
        val selectedPet    = AppPreferences.selectedPet(context).first()
        val overlayDone    = AppPreferences.overlayPromptDone(context).first()

        // If the process was killed while a session-expiry wipe was in progress,
        // isLoggedIn could still be true but tokens will be gone.  Treat that as
        // signed-out so the user lands on AuthScreen rather than a broken state.
        val hasTokens = SecureStorage.getAccessToken(context) != null

        val destination = computeStartDestination(
            onboardingDone = onboardingDone,
            loggedIn       = loggedIn,
            hasTokens      = hasTokens,
            petChosen      = petChosen,
            overlayDone    = overlayDone,
            selectedPet    = selectedPet,
        )

        navController.navigate(destination) {
            popUpTo(Routes.SPLASH) { inclusive = true }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KoalaCream),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.dozzie_wordmark),
            contentDescription = "Dozzie",
            modifier = Modifier.width(220.dp),
        )
    }
}
