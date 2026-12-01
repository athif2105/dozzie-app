package com.athif.dozzie

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_prefs")

object AppPreferences {

    private val ONBOARDING_DONE    = booleanPreferencesKey("onboarding_done")
    private val IS_LOGGED_IN       = booleanPreferencesKey("is_logged_in")
    private val SELECTED_PET       = stringPreferencesKey("selected_pet")
    private val OVERLAY_PROMPT_DONE = booleanPreferencesKey("overlay_prompt_done")
    private val BUBBLE_ENABLED     = booleanPreferencesKey("bubble_enabled")
    private val REST_UNTIL         = longPreferencesKey("rest_until")
    private val MOOD_LEVEL         = floatPreferencesKey("mood_level")
    private val REST_START_MS      = longPreferencesKey("rest_start_ms")
    private val REST_START_MOOD    = floatPreferencesKey("rest_start_mood")
    private val REST_TARGET_MOOD   = floatPreferencesKey("rest_target_mood")
    private val MOOD_LAST_SAVED_MS    = longPreferencesKey("mood_last_saved_ms")
    private val PLAY_HOUR_START_MS    = longPreferencesKey("play_hour_start_ms")
    private val PLAY_ROUNDS_THIS_HOUR = intPreferencesKey("play_rounds_this_hour")
    private val WHACK_BEST            = intPreferencesKey("whack_best")
    // Floating-bubble diameter in dp (Small 120 / Medium 160 / Large 200)
    private val BUBBLE_SIZE_DP        = intPreferencesKey("bubble_size_dp")
    // Sleep window, stored as minutes since midnight so any start/end can be set
    private val BEDTIME_START_MIN     = intPreferencesKey("bedtime_start_min")
    private val BEDTIME_END_MIN       = intPreferencesKey("bedtime_end_min")
    // True while the current rest session is a bedtime sleep (vs a manual nap)
    private val REST_IS_BEDTIME       = booleanPreferencesKey("rest_is_bedtime")
    // One-time repair marker for leftover rest sessions written by older builds
    private val REST_CLEANUP_DONE     = booleanPreferencesKey("rest_cleanup_done")
    // User profile — populated after sign-in (Phase 2); non-sensitive, plain DataStore is fine
    private val PET_CHOSEN            = booleanPreferencesKey("pet_chosen")
    private val DISPLAY_NAME          = stringPreferencesKey("display_name")
    private val EMAIL                 = stringPreferencesKey("email")
    private val PHOTO_URL             = stringPreferencesKey("photo_url")
    private val USER_ID               = stringPreferencesKey("user_id") // Google sub

    fun onboardingDone(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[ONBOARDING_DONE] ?: false }

    fun isLoggedIn(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[IS_LOGGED_IN] ?: false }

    // Empty string = not yet chosen
    fun selectedPet(context: Context): Flow<String> =
        context.dataStore.data.map { it[SELECTED_PET] ?: "" }

    fun petChosen(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[PET_CHOSEN] ?: false }

    fun overlayPromptDone(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[OVERLAY_PROMPT_DONE] ?: false }

    fun bubbleEnabled(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[BUBBLE_ENABLED] ?: false }

    suspend fun setOnboardingDone(context: Context, value: Boolean) {
        context.dataStore.edit { it[ONBOARDING_DONE] = value }
    }

    suspend fun setLoggedIn(context: Context, value: Boolean) {
        context.dataStore.edit { it[IS_LOGGED_IN] = value }
    }

    suspend fun setSelectedPet(context: Context, pet: String) {
        context.dataStore.edit { it[SELECTED_PET] = pet }
    }

    suspend fun setPetChosen(context: Context, value: Boolean) {
        context.dataStore.edit { it[PET_CHOSEN] = value }
    }

    /** Clears pet selection — called on sign-out so a new user gets the picker. */
    suspend fun clearPetChoice(context: Context) {
        context.dataStore.edit {
            it.remove(PET_CHOSEN)
            it.remove(SELECTED_PET)
        }
    }

    suspend fun setOverlayPromptDone(context: Context, value: Boolean) {
        context.dataStore.edit { it[OVERLAY_PROMPT_DONE] = value }
    }

    suspend fun setBubbleEnabled(context: Context, value: Boolean) {
        context.dataStore.edit { it[BUBBLE_ENABLED] = value }
    }

    // App-scoped so a dismiss from the bubble's menu still lands after stopSelf()
    fun setBubbleEnabledInBackground(context: Context, value: Boolean) {
        val app = context.applicationContext
        appScope.launch { setBubbleEnabled(app, value) }
    }

    // Adds mood (e.g. +0.15 for a treat fed from the chat panel); clamped 0..1
    // and stamped so offline decay continues correctly from the new value
    fun addMoodInBackground(context: Context, delta: Float) {
        val app = context.applicationContext
        appScope.launch {
            val current = app.dataStore.data.first()[MOOD_LEVEL] ?: 0.72f
            app.dataStore.edit {
                it[MOOD_LEVEL]         = (current + delta).coerceIn(0f, 1f)
                it[MOOD_LAST_SAVED_MS] = System.currentTimeMillis()
            }
        }
    }

    // 0L = not resting, >0 = epoch millis when rest ends
    fun restUntil(context: Context): Flow<Long> =
        context.dataStore.data.map { it[REST_UNTIL] ?: 0L }

    suspend fun setRestUntil(context: Context, value: Long) {
        context.dataStore.edit { it[REST_UNTIL] = value }
    }

    // 0.72f default — matches first-launch moodLevel
    fun moodLevel(context: Context): Flow<Float> =
        context.dataStore.data.map { it[MOOD_LEVEL] ?: 0.72f }

    fun restStartMs(context: Context): Flow<Long> =
        context.dataStore.data.map { it[REST_START_MS] ?: 0L }

    fun restStartMood(context: Context): Flow<Float> =
        context.dataStore.data.map { it[REST_START_MOOD] ?: 0f }

    fun restTargetMood(context: Context): Flow<Float> =
        context.dataStore.data.map { it[REST_TARGET_MOOD] ?: 0f }

    fun moodLastSavedMs(context: Context): Flow<Long> =
        context.dataStore.data.map { it[MOOD_LAST_SAVED_MS] ?: 0L }

    // Always stamps the save time so offline decay can be calculated on next open
    suspend fun setMoodLevel(context: Context, value: Float) {
        context.dataStore.edit {
            it[MOOD_LEVEL]         = value
            it[MOOD_LAST_SAVED_MS] = System.currentTimeMillis()
        }
    }

    // Clears a whole rest session (end time + fill timestamps) in one atomic edit
    suspend fun clearRestSession(context: Context) {
        context.dataStore.edit {
            it[REST_UNTIL] = 0L
            it.remove(REST_START_MS)
            it.remove(REST_START_MOOD)
            it.remove(REST_TARGET_MOOD)
            it.remove(REST_IS_BEDTIME)
        }
    }

    // Writes a whole rest session in one edit so no half-written state is observable
    suspend fun startRestSession(
        context: Context,
        endMs: Long,
        startMs: Long,
        startMood: Float,
        targetMood: Float,
        bedtime: Boolean,
    ) {
        context.dataStore.edit {
            it[REST_UNTIL]       = endMs
            it[REST_START_MS]    = startMs
            it[REST_START_MOOD]  = startMood
            it[REST_TARGET_MOOD] = targetMood
            it[REST_IS_BEDTIME]  = bedtime
        }
    }

    fun restIsBedtime(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[REST_IS_BEDTIME] ?: false }

    // App-scoped so the clear still lands if the screen is torn down immediately
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun clearRestSessionInBackground(context: Context) {
        val app = context.applicationContext
        appScope.launch { clearRestSession(app) }
    }

    fun restCleanupDone(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[REST_CLEANUP_DONE] ?: false }

    suspend fun setRestCleanupDone(context: Context) {
        context.dataStore.edit { it[REST_CLEANUP_DONE] = true }
    }

    fun whackBest(context: Context): Flow<Int> =
        context.dataStore.data.map { it[WHACK_BEST] ?: 0 }

    suspend fun setWhackBest(context: Context, value: Int) {
        context.dataStore.edit { it[WHACK_BEST] = value }
    }

    // ── Sleep window ─────────────────────────────────────────────────────────

    fun bedtimeStart(context: Context): Flow<Int> =
        context.dataStore.data.map { it[BEDTIME_START_MIN] ?: Bedtime.DEFAULT_START_MIN }

    fun bedtimeEnd(context: Context): Flow<Int> =
        context.dataStore.data.map { it[BEDTIME_END_MIN] ?: Bedtime.DEFAULT_END_MIN }

    suspend fun setBedtimeWindow(context: Context, startMin: Int, endMin: Int) {
        context.dataStore.edit {
            it[BEDTIME_START_MIN] = startMin.coerceIn(0, 1439)
            it[BEDTIME_END_MIN]   = endMin.coerceIn(0, 1439)
        }
    }

    // App-scoped so the write still lands if the Settings screen is closed immediately
    fun setBedtimeWindowInBackground(context: Context, startMin: Int, endMin: Int) {
        val app = context.applicationContext
        appScope.launch { setBedtimeWindow(app, startMin, endMin) }
    }

    // ── Floating bubble size ─────────────────────────────────────────────────

    fun bubbleSizeDp(context: Context): Flow<Int> =
        context.dataStore.data.map { it[BUBBLE_SIZE_DP] ?: 160 }

    suspend fun setBubbleSizeDp(context: Context, value: Int) {
        context.dataStore.edit { it[BUBBLE_SIZE_DP] = value }
    }

    // App-scoped so the write still lands if the Settings screen closes immediately
    fun setBubbleSizeDpInBackground(context: Context, value: Int) {
        val app = context.applicationContext
        appScope.launch { setBubbleSizeDp(app, value) }
    }

    // ── Delete everything ────────────────────────────────────────────────────

    // ── User profile ─────────────────────────────────────────────────────────

    fun displayName(context: Context): Flow<String> =
        context.dataStore.data.map { it[DISPLAY_NAME] ?: "" }

    fun email(context: Context): Flow<String> =
        context.dataStore.data.map { it[EMAIL] ?: "" }

    fun photoUrl(context: Context): Flow<String> =
        context.dataStore.data.map { it[PHOTO_URL] ?: "" }

    // The Google sub — stable permanent ID for this user
    fun userId(context: Context): Flow<String> =
        context.dataStore.data.map { it[USER_ID] ?: "" }

    // Written after a successful sign-in (Phase 2)
    suspend fun setProfile(
        context: Context,
        displayName: String,
        email: String,
        photoUrl: String,
        userId: String,
    ) {
        context.dataStore.edit {
            it[DISPLAY_NAME] = displayName
            it[EMAIL]        = email
            it[PHOTO_URL]    = photoUrl
            it[USER_ID]      = userId
        }
    }

    /** Clear auth-related profile fields only — used during sign-out. */
    suspend fun clearProfile(context: Context) {
        context.dataStore.edit {
            it.remove(DISPLAY_NAME)
            it.remove(EMAIL)
            it.remove(PHOTO_URL)
            it.remove(USER_ID)
        }
    }

    // ── Delete everything ────────────────────────────────────────────────────

    /** Atomic wipe of every preference — used by the Delete account & data flow. */
    suspend fun deleteAll(context: Context) {
        context.dataStore.edit { it.clear() }
    }

    // +0.05 mood per completed round; capped at +0.25 (5 rounds) per rolling hour
    suspend fun onGameRoundCompleted(context: Context) {
        val prefs     = context.dataStore.data.first()
        val now       = System.currentTimeMillis()
        val hourStart = prefs[PLAY_HOUR_START_MS] ?: 0L
        val rounds    = if (now - hourStart < 3_600_000L) prefs[PLAY_ROUNDS_THIS_HOUR] ?: 0 else 0
        if (rounds >= 5) return   // cap: 5 × 0.05f = 0.25f per rolling hour
        val current   = prefs[MOOD_LEVEL] ?: 0.72f
        context.dataStore.edit {
            it[MOOD_LEVEL]            = (current + 0.05f).coerceAtMost(1f)
            it[MOOD_LAST_SAVED_MS]    = now
            it[PLAY_HOUR_START_MS]    = if (now - hourStart >= 3_600_000L) now else hourStart
            it[PLAY_ROUNDS_THIS_HOUR] = rounds + 1
        }
    }
}
