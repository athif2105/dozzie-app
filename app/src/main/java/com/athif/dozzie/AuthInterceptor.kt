package com.athif.dozzie

import okhttp3.Interceptor
import okhttp3.Response

/**
 * OkHttp interceptor that attaches "Authorization: Bearer <token>" to every
 * outgoing request, except the auth endpoints that don't need it.
 *
 * The token is provided via a lambda so the interceptor has no Android
 * dependency and can be tested as a plain JVM unit test.
 *
 * Phase 3c will add sign-out and session-expired handling.
 */
class AuthInterceptor(
    private val accessToken: () -> String?,
) : Interceptor {

    // These paths handle unauthenticated sign-in flows — attaching a stale
    // or missing token to them would cause unnecessary 401s.
    // Use endsWith so the check works even when the base URL has a path prefix.
    private val excluded = setOf("/auth/google", "/auth/refresh")

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        if (excluded.any { request.url.encodedPath.endsWith(it) }) {
            return chain.proceed(request)
        }

        val token = accessToken()
        val outgoing = if (token != null) {
            request.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            request
        }

        return chain.proceed(outgoing)
    }
}
