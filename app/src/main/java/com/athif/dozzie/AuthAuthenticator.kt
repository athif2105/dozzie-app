package com.athif.dozzie

import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * Thrown by the [doRefresh] lambda when the refresh endpoint explicitly rejects
 * the token with a 401 or 403.  Any other exception (network error, timeout, 5xx)
 * must NOT sign the user out — let the original request fail normally instead.
 */
class TokenRevokedException(code: Int) : Exception("Refresh rejected by server: $code")

/**
 * OkHttp Authenticator that handles 401 responses by refreshing the access token
 * and retrying the original request with the new token.
 *
 * Key design decisions:
 *
 *  - Single-flight: `authenticate()` is synchronized. If multiple requests get
 *    401 simultaneously only one refresh call is made; the rest detect that the
 *    token has already changed and reuse the new token without hitting the network.
 *
 *  - No recursive refresh: requests to /auth/refresh return null immediately
 *    so OkHttp gives up instead of looping.
 *
 *  - Retry-once guard: `responseCount` counts prior 401s on the same call; if
 *    we've already retried once we give up to avoid an infinite loop.
 *
 *  - `onRefreshFailed`: fires ONLY when the refresh endpoint explicitly rejects
 *    the token (TokenRevokedException / 401 / 403).  Network errors and 5xx
 *    return null silently — the user stays signed in and the original request
 *    fails normally.
 *
 * All Android-specific operations are injected as lambdas so this class can be
 * tested as a plain JVM unit test.
 */
class AuthAuthenticator(
    private val getAccessToken:  () -> String?,
    private val getRefreshToken: () -> String?,
    private val saveTokens:      (accessToken: String, refreshToken: String, expiresAt: Long) -> Unit,
    private val doRefresh:       (refreshToken: String) -> RefreshResponse,
) : Authenticator {

    /** Wired by Phase 3c to handle session-expired events (navigate to AuthScreen). */
    var onRefreshFailed: () -> Unit = {}

    @Synchronized
    override fun authenticate(route: Route?, response: Response): Request? {
        // 1. Never refresh for the refresh endpoint itself.
        if (response.request.url.encodedPath.endsWith("/auth/refresh")) return null

        // 2. Give up if we've already retried once (avoids infinite loop).
        if (responseCount(response) >= 2) {
            onRefreshFailed()
            return null
        }

        // 3. If the request had no Authorization header there is no token to
        //    refresh — AuthInterceptor didn't attach one, meaning the user is
        //    not signed in or the endpoint is unauthenticated. Return null so
        //    OkHttp forwards the 401 to the caller without retrying.
        val tokenThatFailed = response.request.header("Authorization")
            ?.removePrefix("Bearer ")
        if (tokenThatFailed == null) return null

        // 5. Single-flight check: if another thread already refreshed while we
        //    were waiting for the lock, the current access token will differ from
        //    the one that caused this 401. Reuse the new token without refreshing.
        val currentToken = getAccessToken()
        if (currentToken != null && currentToken != tokenThatFailed) {
            return response.request.newBuilder()
                .header("Authorization", "Bearer $currentToken")
                .build()
        }

        // 6. Attempt the refresh.
        val refreshToken = getRefreshToken() ?: run {
            onRefreshFailed()
            return null
        }

        return try {
            val refreshed = doRefresh(refreshToken)
            saveTokens(refreshed.accessToken, refreshed.refreshToken, refreshed.expiresAt)
            response.request.newBuilder()
                .header("Authorization", "Bearer ${refreshed.accessToken}")
                .build()
        } catch (e: TokenRevokedException) {
            // Server explicitly rejected the token (401/403) — session is dead.
            onRefreshFailed()
            null
        } catch (e: Exception) {
            // Network error, timeout, 5xx — keep the user signed in and let the
            // original request fail normally. Do NOT fire onRefreshFailed.
            null
        }
    }

    /** Counts how many 401 responses are chained on this call (OkHttp retry depth). */
    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
