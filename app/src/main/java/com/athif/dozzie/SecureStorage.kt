package com.athif.dozzie

import android.content.Context
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.KeyStore

object SecureStorage {

    private const val FILE_NAME   = "dozzie_secure_prefs"
    private const val MASTER_KEY_ALIAS = "_androidx_security_master_key_"
    private const val TAG = "SecureStorage"

    // Opens EncryptedSharedPreferences, recovering once if the master key or
    // the prefs file is corrupt (e.g. after Auto Backup restores the prefs file
    // but not the Keystore key). Recovery = wipe prefs + stale key → signed out.
    internal fun openPrefs(context: Context, retrying: Boolean = false): android.content.SharedPreferences = try {
        EncryptedSharedPreferences.create(
            context.applicationContext,
            FILE_NAME,
            MasterKey.Builder(context.applicationContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (e: Exception) {
        if (retrying) throw e   // already recovered once — do not loop
        Log.w(TAG, "EncryptedSharedPreferences unavailable, wiping and retrying: ${e::class.simpleName}")
        recover(context.applicationContext)
        openPrefs(context, retrying = true)
    }

    // Deletes the stale prefs file and the orphaned Keystore master key.
    internal fun recover(appContext: Context) {
        appContext.deleteSharedPreferences(FILE_NAME)
        try {
            val ks = KeyStore.getInstance("AndroidKeyStore").also { it.load(null) }
            if (ks.containsAlias(MASTER_KEY_ALIAS)) ks.deleteEntry(MASTER_KEY_ALIAS)
        } catch (e: Exception) {
            Log.w(TAG, "Could not delete stale master key: ${e::class.simpleName}")
        }
    }

    // ── Read ─────────────────────────────────────────────────────────────────

    fun getAccessToken(context: Context): String? =
        openPrefs(context).getString("access_token", null)

    fun getRefreshToken(context: Context): String? =
        openPrefs(context).getString("refresh_token", null)

    fun getAccessTokenExpiresAt(context: Context): Long =
        openPrefs(context).getLong("access_token_expires_at", 0L)

    // ── Write ────────────────────────────────────────────────────────────────

    fun saveTokens(
        context: Context,
        accessToken: String,
        refreshToken: String,
        accessTokenExpiresAt: Long,
    ) {
        openPrefs(context).edit()
            .putString("access_token", accessToken)
            .putString("refresh_token", refreshToken)
            .putLong("access_token_expires_at", accessTokenExpiresAt)
            .apply()
    }

    fun clearTokens(context: Context) {
        openPrefs(context).edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("access_token_expires_at")
            .apply()
    }
}
