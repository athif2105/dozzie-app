package com.athif.dozzie

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App-wide session lifecycle manager.
 *
 * Session-expired path:
 *  1. AuthAuthenticator.onRefreshFailed calls [notifySessionExpired] from an OkHttp thread.
 *  2. [sessionExpired] is a StateFlow that holds its value until acknowledged, so it is
 *     durable for the lifetime of the process — including config changes and navigation
 *     back-stack reconstructions.
 *  3. NavGraph collects the flow on the main thread and calls [performSessionExpiry] (which
 *     wipes all local auth data via [SignOutUseCase]) then navigates to AuthScreen.
 *  4. NavGraph calls [acknowledgeSessionExpired] to reset the flag so it doesn't fire again
 *     after the user signs back in.
 *
 * Process death durability:
 *  StateFlow is in-memory, so it resets to false on process restart.
 *  SplashScreen handles that gap: if isLoggedIn==true but SecureStorage has no access token,
 *  it routes directly to AUTH (tokens were wiped by an earlier [performSessionExpiry] call
 *  before the process died).
 *
 * Manual sign-out path (Settings screen):
 *  Calls [performSignOut], which calls the backend logout endpoint (best-effort), then wipes
 *  local state via the same [SignOutUseCase].  Caller is responsible for navigation.
 */
object SessionManager {

    private val _sessionExpired = MutableStateFlow(false)

    /**
     * Collect this in NavGraph.  Emits `true` when a session expires.  The current value is
     * immediately available to any new subscriber, so it survives config changes.
     */
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    /**
     * Called by AuthAuthenticator when the refresh token is definitively revoked (401/403).
     * Safe to call from any thread.
     */
    fun notifySessionExpired() {
        _sessionExpired.value = true
    }

    /**
     * Called by NavGraph after it has handled the expiry and navigated to AuthScreen.
     * Resets the flag so the event is not replayed after the user signs back in.
     */
    fun acknowledgeSessionExpired() {
        _sessionExpired.value = false
    }

    /**
     * Wipe-only sign-out used when the session is already dead server-side.
     * Skips the backend logout call (tokens are invalid anyway) and uses [SignOutUseCase]
     * for the same local wipe as the manual sign-out path.
     * Stops the floating-pet service.
     * Safe to call from any coroutine context.
     */
    suspend fun performSessionExpiry(context: Context) {
        val appContext = context.applicationContext
        SignOutUseCase(
            getRefreshToken  = { null },   // skip backend call — session already dead
            doLogout         = { },        // never reached when getRefreshToken returns null
            clearTokens      = { SecureStorage.clearTokens(appContext) },
            clearProfile     = { AppPreferences.clearProfile(appContext) },
            setBubbleOff     = { AppPreferences.setBubbleEnabled(appContext, false) },
            setLoggedOut     = { AppPreferences.setLoggedIn(appContext, false) },
            clearChatHistory = { ChatHistoryStore.get(appContext).clearAll() },
        ).invoke()
        appContext.stopService(Intent(appContext, FloatingKoalaService::class.java))
    }

    /**
     * Full sign-out used by the Settings screen.
     * Best-effort backend logout, then unconditional local wipe via [SignOutUseCase].
     * Stops the floating-pet service.
     * Caller is responsible for navigation after this returns.
     */
    suspend fun performSignOut(context: Context) {
        val appContext = context.applicationContext
        SignOutUseCase(
            getRefreshToken  = { SecureStorage.getRefreshToken(appContext) },
            doLogout         = { token ->
                ApiClient.getInstance(appContext)
                    .create(AuthApiService::class.java)
                    .logout(RefreshRequest(token))
            },
            clearTokens      = { SecureStorage.clearTokens(appContext) },
            clearProfile     = { AppPreferences.clearProfile(appContext) },
            setBubbleOff     = { AppPreferences.setBubbleEnabled(appContext, false) },
            setLoggedOut     = { AppPreferences.setLoggedIn(appContext, false) },
            clearChatHistory = { ChatHistoryStore.get(appContext).clearAll() },
        ).invoke()
        appContext.stopService(Intent(appContext, FloatingKoalaService::class.java))
    }
}
