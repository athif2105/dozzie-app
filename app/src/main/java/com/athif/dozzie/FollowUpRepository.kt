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
    val chatId: String? = null,     // null = no saved chat yet for this session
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

// ── Pure helpers (shared by result-sheet and home chat, testable in isolation) ─

/** True when the user may send: not blank, ≤1000 chars, not in-flight, no cooldown. */
internal fun canSendFollowUp(text: String, inFlight: Boolean, cooldownActive: Boolean): Boolean =
    text.isNotBlank() && !inFlight && !cooldownActive && text.length <= 1000

/** Build history from a completed thread (drop the latest [UserMsg, Thinking/Error] pair). */
internal fun buildFollowUpHistory(thread: List<ChatItem>): List<FollowUpHistoryItem> =
    thread.dropLast(2)
        .mapNotNull { item -> when (item) {
            is ChatItem.UserMsg      -> FollowUpHistoryItem("user",      item.text)
            is ChatItem.AssistantMsg -> FollowUpHistoryItem("assistant", item.text)
            else -> null
        } }
        .takeLast(8)

/**
 * Apply a completed outcome to the current [ChatState].
 * Returns null for SessionExpired (caller must handle close + notify).
 * [ttsIdSupplier] is called only on Success to get the next unique TTS id.
 * [onCooldownExpired] is called on the service scope after 3 s to clear the cooldown.
 */
internal fun applyFollowUpOutcome(
    chat: ChatState,
    outcome: FollowUpOutcome,
    question: String,
    ttsIdSupplier: () -> Int,
    onCooldownExpired: () -> Unit,
): ChatState? {
    val withoutThinking = chat.thread.dropLast(1)
    return when (outcome) {
        is FollowUpOutcome.Success -> chat.copy(
            thread   = withoutThinking + ChatItem.AssistantMsg(outcome.reply, ttsIdSupplier()),
            inFlight = false,
        )
        is FollowUpOutcome.Failure.Cooldown -> {
            onCooldownExpired()
            chat.copy(
                thread         = withoutThinking + ChatItem.ErrorMsg(FollowUpErrorKind.Cooldown, question),
                inFlight       = false,
                cooldownActive = true,
            )
        }
        is FollowUpOutcome.Failure.DailyLimit -> chat.copy(
            thread   = withoutThinking + ChatItem.ErrorMsg(FollowUpErrorKind.DailyLimit, null),
            inFlight = false,
        )
        is FollowUpOutcome.Failure.SessionExpired -> null
        else -> chat.copy(
            thread   = withoutThinking + ChatItem.ErrorMsg(FollowUpErrorKind.NoNetwork, question),
            inFlight = false,
        )
    }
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
        context: FollowUpContext?,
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
