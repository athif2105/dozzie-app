package com.athif.dozzie

import android.content.Context
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

// ── Chat item types ───────────────────────────────────────────────────────────

sealed class ChatItem {
    data class UserMsg(val text: String) : ChatItem()
    data class AssistantMsg(val text: String, val ttsId: Int) : ChatItem()
    object Thinking : ChatItem() {
        override fun equals(other: Any?) = other is Thinking
        override fun hashCode() = javaClass.hashCode()
        override fun toString() = "Thinking"
    }
    data class ErrorMsg(
        val kind: FollowUpErrorKind,
        val retryQuestion: String?,  // null = no retry (DailyLimit)
    ) : ChatItem()
}

sealed class FollowUpErrorKind {
    object Cooldown   : FollowUpErrorKind()
    object DailyLimit : FollowUpErrorKind()
    object NoNetwork  : FollowUpErrorKind()
}

// ── Chat state (embedded in CircleState.Result) ───────────────────────────────

data class ChatState(
    val thread: List<ChatItem> = emptyList(),
    val inFlight: Boolean = false,
    val cooldownActive: Boolean = false,
)

// ── Outcome types ─────────────────────────────────────────────────────────────

sealed class FollowUpOutcome {
    data class Success(val reply: String) : FollowUpOutcome()
    sealed class Failure : FollowUpOutcome() {
        object Cooldown       : Failure()
        object DailyLimit     : Failure()
        object NoNetwork      : Failure()
        object SessionExpired : Failure()
        object UpstreamError  : Failure()
    }
}

// ── Pure helper: map HTTP 429 body detail to Cooldown vs DailyLimit ───────────

internal fun mapFollowUpHttpError(code: Int, body: String): FollowUpOutcome.Failure = when (code) {
    401  -> FollowUpOutcome.Failure.SessionExpired
    429  -> if ("Rate limit exceeded" in body) FollowUpOutcome.Failure.DailyLimit
            else FollowUpOutcome.Failure.Cooldown
    else -> FollowUpOutcome.Failure.UpstreamError
}

// ── Repository ────────────────────────────────────────────────────────────────

class FollowUpRepository(
    private val service: FollowUpApiService,
) {
    companion object {
        fun create(context: Context): FollowUpRepository =
            FollowUpRepository(ApiClient.getAskRetrofit(context).create(FollowUpApiService::class.java))
    }

    suspend fun followUp(
        question: String,
        context: FollowUpContext,
        history: List<FollowUpHistoryItem>,
    ): FollowUpOutcome = try {
        val response = service.followUp(FollowUpRequest(question, context, history))
        FollowUpOutcome.Success(response.reply)
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        val body = try { e.response()?.errorBody()?.string() ?: "" } catch (_: Exception) { "" }
        mapFollowUpHttpError(e.code(), body)
    } catch (e: IOException) {
        if (e.message == "Canceled" || e.message == "canceled")
            throw CancellationException("HTTP call cancelled", e)
        if (e is SocketTimeoutException) FollowUpOutcome.Failure.NoNetwork
        else FollowUpOutcome.Failure.NoNetwork
    } catch (_: Exception) {
        FollowUpOutcome.Failure.UpstreamError
    }
}
