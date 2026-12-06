package com.athif.dozzie

/**
 * Shared sign-out logic used by both the manual sign-out flow (Settings screen)
 * and the session-expired flow (AuthAuthenticator.onRefreshFailed).
 *
 * All operations are injected so this class is testable as a plain JVM unit test
 * with no Android dependencies.
 *
 * Rules:
 *  - [doLogout] is best-effort: any exception is swallowed.  The user must never
 *    be stuck signed in because a backend call failed.
 *  - Local state is always wiped, regardless of whether the backend call succeeded.
 */
class SignOutUseCase(
    private val getRefreshToken:  () -> String?,
    private val doLogout:         suspend (refreshToken: String) -> Unit,
    private val clearTokens:      () -> Unit,
    private val clearProfile:     suspend () -> Unit,
    private val setBubbleOff:     suspend () -> Unit,
    private val setLoggedOut:     suspend () -> Unit,
    private val clearChatHistory: suspend () -> Unit,
) {
    suspend fun invoke() {
        // 1. Best-effort server-side logout.
        try {
            val token = getRefreshToken()
            if (token != null) doLogout(token)
        } catch (_: Exception) { /* ignore — local wipe happens regardless */ }

        // 2. Always wipe local auth state.
        // Pet choice is intentionally NOT cleared here — it is cleared only when
        // a different user signs in, so returning users keep their chosen pet.
        clearTokens()
        clearProfile()
        setBubbleOff()
        setLoggedOut()
        clearChatHistory()
    }
}
