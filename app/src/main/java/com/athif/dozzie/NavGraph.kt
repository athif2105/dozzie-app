package com.athif.dozzie

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

object Routes {
    const val SPLASH             = "splash"
    const val MEET_DOZZIE        = "meet_dozzie"
    const val FLOAT_FREELY       = "float_freely"
    const val AUTH               = "auth"
    const val CHOOSE_DOZZIE      = "choose_dozzie"
    const val OVERLAY_PERMISSION = "overlay_permission"
    const val HOME                   = "home"
    const val SETTINGS               = "settings"
    const val PLAY                   = "play"
    const val ROCK_PAPER_SCISSORS    = "rock_paper_scissors"
    const val TIC_TAC_TOE            = "tic_tac_toe"
    const val MEMORY_MATCH           = "memory_match"
    const val WHACK_A_MOLE           = "whack_a_mole"
}

private const val SLIDE_MS = 380
private const val FADE_MS  = 500

@Composable
fun NavGraph() {
    val navController = rememberNavController()
    val context       = LocalContext.current

    // Session expiry: StateFlow holds the flag until acknowledged, so this fires
    // immediately even after a config change or if the event arrived while backgrounded.
    LaunchedEffect(Unit) {
        SessionManager.sessionExpired.collect { expired ->
            if (!expired) return@collect
            // Wipe tokens, profile, bubble — same SignOutUseCase as manual sign-out.
            SessionManager.performSessionExpiry(context)
            // Clear the flag before navigating so it isn't replayed after sign-in.
            SessionManager.acknowledgeSessionExpired()
            navController.navigate(Routes.AUTH) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    NavHost(
        navController      = navController,
        startDestination   = Routes.SPLASH,
        // Forward: new screen slides in from right, old screen drifts left
        enterTransition    = {
            slideInHorizontally(
                initialOffsetX = { it },
                animationSpec  = tween(SLIDE_MS, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(SLIDE_MS))
        },
        exitTransition     = {
            slideOutHorizontally(
                targetOffsetX = { -it / 3 },
                animationSpec = tween(SLIDE_MS, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(SLIDE_MS))
        },
        // Back: reverse of forward
        popEnterTransition = {
            slideInHorizontally(
                initialOffsetX = { -it / 3 },
                animationSpec  = tween(SLIDE_MS, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(SLIDE_MS))
        },
        popExitTransition  = {
            slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(SLIDE_MS, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(SLIDE_MS))
        },
    ) {
        // Splash fades out so the reveal into onboarding feels soft
        composable(
            route          = Routes.SPLASH,
            exitTransition = { fadeOut(tween(FADE_MS)) },
        ) {
            SplashScreen(navController = navController)
        }

        // First onboarding screen: fade in from splash, slide otherwise
        composable(
            route           = Routes.MEET_DOZZIE,
            enterTransition = {
                if (initialState.destination.route == Routes.SPLASH)
                    fadeIn(tween(FADE_MS))
                else
                    slideInHorizontally(
                        initialOffsetX = { it },
                        animationSpec  = tween(SLIDE_MS, easing = FastOutSlowInEasing),
                    ) + fadeIn(tween(SLIDE_MS))
            },
        ) {
            MeetDozzieScreen(navController = navController)
        }

        composable(Routes.FLOAT_FREELY) {
            FloatFreelyScreen(navController = navController)
        }

        composable(
            route           = Routes.AUTH,
            enterTransition = { fadeIn(tween(FADE_MS)) },
            exitTransition  = { fadeOut(tween(FADE_MS)) },
        ) {
            AuthScreen(navController = navController)
        }

        composable(
            // Optional ?from=settings lets the settings screen reopen the picker
            // without running the onboarding → overlay-permission flow
            route           = "${Routes.CHOOSE_DOZZIE}?from={from}",
            arguments       = listOf(navArgument("from") { defaultValue = "" }),
            enterTransition = { fadeIn(tween(FADE_MS)) },
            exitTransition  = { fadeOut(tween(FADE_MS)) },
        ) {
            ChooseDozzieScreen(navController = navController)
        }

        composable(Routes.OVERLAY_PERMISSION) {
            OverlayPermissionScreen(navController = navController)
        }

        composable(
            route              = Routes.HOME,
            // Fade out when going to Play; default slide for all other destinations
            exitTransition     = {
                if (targetState.destination.route == Routes.PLAY)
                    fadeOut(tween(260, easing = FastOutSlowInEasing))
                else
                    slideOutHorizontally(targetOffsetX = { -it / 3 }, animationSpec = tween(SLIDE_MS, easing = FastOutSlowInEasing)) + fadeOut(tween(SLIDE_MS))
            },
            popEnterTransition = {
                if (initialState.destination.route == Routes.PLAY)
                    fadeIn(tween(320, easing = FastOutSlowInEasing))
                else
                    slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = tween(SLIDE_MS, easing = FastOutSlowInEasing)) + fadeIn(tween(SLIDE_MS))
            },
        ) {
            HomeScreen(navController = navController)
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(navController = navController)
        }

        composable(Routes.ROCK_PAPER_SCISSORS) {
            RockPaperScissorsScreen(navController = navController)
        }

        composable(Routes.TIC_TAC_TOE) {
            TicTacToeScreen(navController = navController)
        }

        composable(Routes.MEMORY_MATCH) {
            MemoryMatchScreen(navController = navController)
        }

        composable(Routes.WHACK_A_MOLE) {
            WhackAMoleScreen(navController = navController)
        }

        composable(
            route              = Routes.PLAY,
            // Lift up into view; settle back down on pop
            enterTransition    = {
                fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                slideInVertically(initialOffsetY = { it / 10 }, animationSpec = tween(380, easing = FastOutSlowInEasing))
            },
            exitTransition     = {
                fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                slideOutVertically(targetOffsetY = { it / 10 }, animationSpec = tween(280, easing = FastOutSlowInEasing))
            },
            popEnterTransition = {
                fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                slideInVertically(initialOffsetY = { it / 10 }, animationSpec = tween(380, easing = FastOutSlowInEasing))
            },
            popExitTransition  = {
                fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                slideOutVertically(targetOffsetY = { it / 10 }, animationSpec = tween(280, easing = FastOutSlowInEasing))
            },
        ) {
            PlayScreen(navController = navController)
        }
    }
}
