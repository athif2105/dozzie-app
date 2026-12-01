package com.athif.dozzie

import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class AuthInterceptorTest {

    private val fakeToken = "fake.access.token.xyz"

    /** Minimal chain that records the request passed to proceed() and returns a 200. */
    private fun fakeChain(url: String, out: AtomicReference<Request>): Interceptor.Chain {
        val original = Request.Builder().url(url).build()
        return object : Interceptor.Chain {
            override fun request(): Request = original
            override fun proceed(request: Request): Response {
                out.set(request)
                return Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .build()
            }
            override fun connection(): Connection? = null
            override fun call(): okhttp3.Call = throw UnsupportedOperationException()
            override fun connectTimeoutMillis(): Int = 0
            override fun withConnectTimeout(t: Int, u: TimeUnit): Interceptor.Chain = this
            override fun readTimeoutMillis(): Int = 0
            override fun withReadTimeout(t: Int, u: TimeUnit): Interceptor.Chain = this
            override fun writeTimeoutMillis(): Int = 0
            override fun withWriteTimeout(t: Int, u: TimeUnit): Interceptor.Chain = this
        }
    }

    @Test
    fun `header is attached to regular requests when token is available`() {
        val interceptor = AuthInterceptor(accessToken = { fakeToken })
        val captured = AtomicReference<Request>()

        interceptor.intercept(fakeChain("http://10.0.2.2:8000/pet/data", captured))

        assertEquals("Bearer $fakeToken", captured.get().header("Authorization"))
    }

    @Test
    fun `header is omitted when no token is stored`() {
        val interceptor = AuthInterceptor(accessToken = { null })
        val captured = AtomicReference<Request>()

        interceptor.intercept(fakeChain("http://10.0.2.2:8000/pet/data", captured))

        assertNull(captured.get().header("Authorization"))
    }

    @Test
    fun `header is omitted for the auth-google endpoint`() {
        val interceptor = AuthInterceptor(accessToken = { fakeToken })
        val captured = AtomicReference<Request>()

        interceptor.intercept(fakeChain("http://10.0.2.2:8000/auth/google", captured))

        assertNull(captured.get().header("Authorization"))
    }

    @Test
    fun `header is omitted for the auth-refresh endpoint`() {
        val interceptor = AuthInterceptor(accessToken = { fakeToken })
        val captured = AtomicReference<Request>()

        interceptor.intercept(fakeChain("http://10.0.2.2:8000/auth/refresh", captured))

        assertNull(captured.get().header("Authorization"))
    }

    @Test
    fun `header is omitted for auth-google with path prefix`() {
        val interceptor = AuthInterceptor(accessToken = { fakeToken })
        val captured = AtomicReference<Request>()

        interceptor.intercept(fakeChain("http://10.0.2.2:8000/api/v1/auth/google", captured))

        assertNull(captured.get().header("Authorization"))
    }

    @Test
    fun `header is omitted for auth-refresh with path prefix`() {
        val interceptor = AuthInterceptor(accessToken = { fakeToken })
        val captured = AtomicReference<Request>()

        interceptor.intercept(fakeChain("http://10.0.2.2:8000/api/v1/auth/refresh", captured))

        assertNull(captured.get().header("Authorization"))
    }
}
