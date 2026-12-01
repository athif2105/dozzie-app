package com.athif.dozzie

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Encrypted storage for session secrets: access token, refresh token and expiry.
 *
 * Backed by Android Keystore (AES-256-GCM). Values are encrypted before they
 * touch disk, so plain DataStore is never used for anything secret.
 *
 * All reads and writes are synchronous SharedPreferences calls.
 * Call from a coroutine (Dispatchers.IO) if used in a latency-sensitive path.
 */
object SecureStorage {

    private const val FILE_NAME = "dozzie_secure_prefs"

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context.applicationContext,
        FILE_NAME,
        MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    // ── Read ─────────────────────────────────────────────────────────────────

    // Used by the auth interceptor (Phase 3) to attach the token to every request
    fun getAccessToken(context: Context): String? =
        prefs(context).getString("access_token", null)

    fun getRefreshToken(context: Context): String? =
        prefs(context).getString("refresh_token", null)

    // Epoch millis; 0 means unknown / not stored
    fun getAccessTokenExpiresAt(context: Context): Long =
        prefs(context).getLong("access_token_expires_at", 0L)

    // ── Write ────────────────────────────────────────────────────────────────

    // Called after a successful sign-in or token refresh (Phase 2 / Phase 3)
    fun saveTokens(
        context: Context,
        accessToken: String,
        refreshToken: String,
        accessTokenExpiresAt: Long,
    ) {
        prefs(context).edit()
            .putString("access_token", accessToken)
            .putString("refresh_token", refreshToken)
            .putLong("access_token_expires_at", accessTokenExpiresAt)
            .apply()
    }

    // Called on sign-out or account deletion (Phase 3)
    fun clearTokens(context: Context) {
        prefs(context).edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("access_token_expires_at")
            .apply()
    }
}
