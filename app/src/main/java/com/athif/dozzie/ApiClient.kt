package com.athif.dozzie

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    @Volatile private var _retrofit:      Retrofit?          = null
    @Volatile private var _authenticator: AuthAuthenticator? = null
    @Volatile private var _askRetrofit:   Retrofit?          = null
    // A no-auth, short-timeout client for the /health warm-up ping.
    @Volatile private var _healthClient:  OkHttpClient?      = null

    /** Exposes the authenticator so Phase 3c can register onRefreshFailed. */
    val authenticator: AuthAuthenticator?
        get() = _authenticator

    fun getInstance(context: Context): Retrofit =
        _retrofit ?: synchronized(this) {
            _retrofit ?: build(context.applicationContext).also { _retrofit = it }
        }

    /**
     * Returns a Retrofit instance configured with a 40-second read timeout for the
     * /ask endpoint, sharing the same [AuthInterceptor] and [AuthAuthenticator] as
     * the main client.
     */
    fun getAskRetrofit(context: Context): Retrofit =
        _askRetrofit ?: synchronized(this) {
            _askRetrofit ?: buildAsk(context.applicationContext).also { _askRetrofit = it }
        }

    /**
     * Fires a fire-and-forget GET /health to wake the server up early.
     * Must be called from an IO coroutine. Ignores all failures silently.
     */
    fun warmUp() {
        try {
            val client = _healthClient ?: OkHttpClient.Builder()
                .connectTimeout(5L, TimeUnit.SECONDS)
                .readTimeout(5L, TimeUnit.SECONDS)
                .build()
                .also { _healthClient = it }
            val request = Request.Builder()
                .url("${BuildConfig.BASE_URL}health")
                .get()
                .build()
            client.newCall(request).execute().close()
        } catch (_: Exception) { /* intentionally ignored */ }
    }

    private fun buildAsk(appContext: Context): Retrofit {
        // Ensure the main client (and its authenticator) is built first
        getInstance(appContext)
        val auth = _authenticator
        val interceptor = AuthInterceptor(accessToken = { SecureStorage.getAccessToken(appContext) })
        val askClient = OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .apply { if (auth != null) authenticator(auth) }
            // 90s to tolerate a cold Render.com free-tier container waking up.
            .readTimeout(90L, TimeUnit.SECONDS)
            .connectTimeout(30L, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(askClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    private fun build(appContext: Context): Retrofit {
        val interceptor = AuthInterceptor(
            accessToken = { SecureStorage.getAccessToken(appContext) },
        )

        // A bare client used only for the refresh call itself — no authenticator
        // attached, so a 401 from /auth/refresh cannot trigger recursive refresh.
        val refreshClient = OkHttpClient.Builder().build()

        val auth = AuthAuthenticator(
            getAccessToken  = { SecureStorage.getAccessToken(appContext) },
            getRefreshToken = { SecureStorage.getRefreshToken(appContext) },
            saveTokens      = { accessToken, refreshToken, expiresAt ->
                SecureStorage.saveTokens(appContext, accessToken, refreshToken, expiresAt)
            },
            doRefresh       = { refreshToken ->
                // Synchronous Retrofit call — we're already on OkHttp's thread.
                val service = Retrofit.Builder()
                    .baseUrl(BuildConfig.BASE_URL)
                    .client(refreshClient)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                    .create(AuthApiService::class.java)
                val resp = service.refreshTokenCall(RefreshRequest(refreshToken)).execute()
                when {
                    resp.isSuccessful -> resp.body()
                        ?: throw Exception("Empty refresh body")
                    resp.code() == 401 || resp.code() == 403 ->
                        throw TokenRevokedException(resp.code())
                    else ->
                        throw Exception("Refresh failed: ${resp.code()}")
                }
            },
        )
        _authenticator = auth

        val client = OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .authenticator(auth)
            .build()

        return Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
}
