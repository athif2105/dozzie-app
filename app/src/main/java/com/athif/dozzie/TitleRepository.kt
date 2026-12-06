package com.athif.dozzie

import android.content.Context
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed class TitleOutcome {
    data class Success(val title: String) : TitleOutcome()
    sealed class Failure : TitleOutcome() {
        object RateLimited : Failure()   // 429 — disable for session
        object Skipped     : Failure()   // transient errors, can retry next time
    }
}

class TitleRepository(
    private val service: TitleApiService,
) {
    companion object {
        fun create(context: Context): TitleRepository =
            TitleRepository(ApiClient.getAskRetrofit(context).create(TitleApiService::class.java))
    }

    suspend fun generateTitle(question: String, reply: String): TitleOutcome = try {
        val response = service.generateTitle(TitleRequest(question, reply))
        TitleOutcome.Success(response.title)
    } catch (e: CancellationException) {
        throw e  // never swallow coroutine cancellation
    } catch (e: HttpException) {
        if (e.code() == 429) TitleOutcome.Failure.RateLimited
        else TitleOutcome.Failure.Skipped
    } catch (_: SocketTimeoutException) {
        TitleOutcome.Failure.Skipped
    } catch (_: InterruptedIOException) {
        TitleOutcome.Failure.Skipped
    } catch (_: UnknownHostException) {
        TitleOutcome.Failure.Skipped
    } catch (_: IOException) {
        TitleOutcome.Failure.Skipped
    } catch (_: Exception) {
        TitleOutcome.Failure.Skipped
    }
}
