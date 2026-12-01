package com.athif.dozzie

import com.google.gson.annotations.SerializedName
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST

// ── Request bodies ────────────────────────────────────────────────────────────

data class GoogleSignInRequest(
    @SerializedName("id_token") val idToken: String,
    @SerializedName("nonce")    val nonce: String,
)

data class RefreshRequest(
    @SerializedName("refresh_token") val refreshToken: String,
)

// ── Response bodies ───────────────────────────────────────────────────────────

data class AuthResponse(
    @SerializedName("access_token")  val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("expires_at")    val expiresAt: Long,   // Unix ms — matches System.currentTimeMillis()
    @SerializedName("user_id")       val userId: String,
    @SerializedName("display_name")  val displayName: String,
    @SerializedName("email")         val email: String,
    @SerializedName("photo_url")     val photoUrl: String?,
)

data class RefreshResponse(
    @SerializedName("access_token")  val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("expires_at")    val expiresAt: Long,
)

// ── Retrofit interface ────────────────────────────────────────────────────────

interface AuthApiService {

    /** Exchange a Google ID token + nonce for Dozzie session tokens. */
    @POST("auth/google")
    suspend fun signInWithGoogle(@Body request: GoogleSignInRequest): AuthResponse

    /** Rotate the refresh token and get a new access token. Suspend version for coroutines. */
    @POST("auth/refresh")
    suspend fun refreshToken(@Body request: RefreshRequest): RefreshResponse

    /**
     * Call-based version used by AuthAuthenticator.
     * Authenticator.authenticate() runs on OkHttp's thread so we use
     * Call<T>.execute() for a blocking call instead of a suspend function.
     */
    @POST("auth/refresh")
    fun refreshTokenCall(@Body request: RefreshRequest): Call<RefreshResponse>

    /** Revoke the refresh token (server-side sign-out). */
    @POST("auth/logout")
    suspend fun logout(@Body request: RefreshRequest)

    /** Revoke all sessions and delete all user data. */
    @DELETE("auth/account")
    suspend fun deleteAccount(@Body request: RefreshRequest)
}
