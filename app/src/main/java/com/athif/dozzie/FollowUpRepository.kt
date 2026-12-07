package com.athif.dozzie

import android.content.Context
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

// ── Rating enum ───────────────────────────────────────────────────────────────

enum class Rating { NONE, UP, DOWN }

// ── Chat item types ───────────────────────────────────────────────────────────

sealed class ChatItem {
    data class UserMsg(
        val text:        String,
        val createdAtMs: Long = System.currentTimeMillis(),
    ) : ChatItem()
    data class AssistantMsg(
        val text:        String,
        val ttsId:       Int,
        val rating:      Rating  = Rating.NONE,
        val createdAtMs: Long    = System.currentTimeMillis(),
        val animate:     Boolean = false,  // true only for fresh network replies; not persisted
    ) : ChatItem()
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
    object Slow       : FollowUpErrorKind()
    object Busy       : FollowUpErrorKind()
}

// ── Chat state ────────────────────────────────────────────────────────────────

data class ChatState(
    val thread: List<ChatItem> = emptyList(),
    val inFlight: Boolean = false,
    val cooldownActive: Boolean = false,
    val chatId: String? = null,
)

// ── Outcome types ─────────────────────────────────────────────────────────────

sealed class FollowUpOutcome {
    data class Success(val reply: String) : FollowUpOutcome()
    sealed class Failure : FollowUpOutcome() {
        object Cooldown       : Failure()
        object DailyLimit     : Failure()
        object NoNetwork      : Failure()
        object Slow           : Failure()
        object Busy           : Failure()
        object SessionExpired : Failure()
        object UpstreamError  : Failure()
    }
}

// ── Error mapping ─────────────────────────────────────────────────────────────

internal fun mapFollowUpHttpError(code: Int, body: String): FollowUpOutcome.Failure = when {
    code == 401        -> FollowUpOutcome.Failure.SessionExpired
    code == 429        -> if ("Rate limit exceeded" in body) FollowUpOutcome.Failure.DailyLimit
                         else FollowUpOutcome.Failure.Cooldown
    code in 500..599   -> FollowUpOutcome.Failure.Busy
    else               -> FollowUpOutcome.Failure.UpstreamError
}

// ── Pure helpers ──────────────────────────────────────────────────────────────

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
 * [ttsIdSupplier] is called only on Success.
 * [nowMs] is used as the AssistantMsg timestamp (defaults to wall clock).
 */
internal fun applyFollowUpOutcome(
    chat:              ChatState,
    outcome:           FollowUpOutcome,
    question:          String,
    ttsIdSupplier:     () -> Int,
    onCooldownExpired: () -> Unit,
    nowMs:             Long = System.currentTimeMillis(),
): ChatState? {
    val withoutThinking = chat.thread.dropLast(1)
    return when (outcome) {
        is FollowUpOutcome.Success -> chat.copy(
            thread   = withoutThinking + ChatItem.AssistantMsg(outcome.reply, ttsIdSupplier(), createdAtMs = nowMs, animate = true),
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
        is FollowUpOutcome.Failure.NoNetwork -> chat.copy(
            thread   = withoutThinking + ChatItem.ErrorMsg(FollowUpErrorKind.NoNetwork, question),
            inFlight = false,
        )
        is FollowUpOutcome.Failure.Slow -> chat.copy(
            thread   = withoutThinking + ChatItem.ErrorMsg(FollowUpErrorKind.Slow, question),
            inFlight = false,
        )
        is FollowUpOutcome.Failure.Busy,
        is FollowUpOutcome.Failure.UpstreamError -> chat.copy(
            thread   = withoutThinking + ChatItem.ErrorMsg(FollowUpErrorKind.Busy, question),
            inFlight = false,
        )
        is FollowUpOutcome.Failure.SessionExpired -> null
    }
}

/** Toggle rating: tap active → NONE, tap inactive → that rating. */
internal fun toggleRating(current: Rating, tapped: Rating): Rating =
    if (current == tapped) Rating.NONE else tapped

/** Replace the rating on the AssistantMsg with the given ttsId. */
internal fun applyRating(thread: List<ChatItem>, ttsId: Int, r: Rating): List<ChatItem> =
    thread.map { item ->
        if (item is ChatItem.AssistantMsg && item.ttsId == ttsId) item.copy(rating = r)
        else item
    }

/**
 * Prepare to regenerate the last assistant reply.
 * Returns (new state ending in Thinking, question text) or null if the guard fails.
 */
internal fun prepareRegenerate(chat: ChatState): Pair<ChatState, String>? {
    if (chat.inFlight || chat.cooldownActive) return null
    val last      = chat.thread.lastOrNull() as? ChatItem.AssistantMsg ?: return null
    val prevUser  = chat.thread.dropLast(1).lastOrNull() as? ChatItem.UserMsg ?: return null
    val newThread = chat.thread.dropLast(1) + ChatItem.Thinking
    return Pair(chat.copy(thread = newThread, inFlight = true), prevUser.text)
}

/**
 * Prepare to edit the last user message.
 * Truncates from the last UserMsg onwards and appends UserMsg(newText) + Thinking.
 * Returns (new state, newText) or null if the guard fails or no UserMsg exists.
 */
internal fun prepareEdit(chat: ChatState, newText: String): Pair<ChatState, String>? {
    if (chat.inFlight || chat.cooldownActive) return null
    val lastUserIdx = chat.thread.indexOfLast { it is ChatItem.UserMsg }
    if (lastUserIdx < 0) return null
    val newThread = chat.thread.take(lastUserIdx) + ChatItem.UserMsg(newText) + ChatItem.Thinking
    return Pair(chat.copy(thread = newThread, inFlight = true), newText)
}

/**
 * Remove the Thinking item if it is the last item in the thread and clear inFlight.
 * Idempotent: safe to call when Thinking is already gone.
 */
internal fun applyStop(chat: ChatState): ChatState =
    if (chat.thread.lastOrNull() is ChatItem.Thinking)
        chat.copy(thread = chat.thread.dropLast(1), inFlight = false)
    else
        chat.copy(inFlight = false)

/**
 * Human-readable age label for a reply timestamp.
 * "just now" < 1 min, "Nm ago" < 1 h, "Nh ago" < 24 h, "MMM d" beyond.
 */
internal fun replyAgeLabel(createdAt: Long, now: Long): String {
    val diffMs  = (now - createdAt).coerceAtLeast(0L)
    val diffMin = diffMs / 60_000L
    return when {
        diffMs  < 60_000L       -> "just now"
        diffMin < 60L           -> "${diffMin}m ago"
        diffMin < 24 * 60L      -> "${diffMin / 60}h ago"
        else -> {
            val cal = java.util.Calendar.getInstance()
            cal.timeInMillis = createdAt
            val month = cal.getDisplayName(
                java.util.Calendar.MONTH, java.util.Calendar.SHORT, java.util.Locale.getDefault()
            ) ?: ""
            val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
            "$month $day"
        }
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
        // SocketTimeoutException extends InterruptedIOException; callTimeout fires as plain InterruptedIOException
        if (e is SocketTimeoutException || e is InterruptedIOException) FollowUpOutcome.Failure.Slow
        else if (e is UnknownHostException) FollowUpOutcome.Failure.NoNetwork
        else FollowUpOutcome.Failure.NoNetwork
    } catch (_: Exception) {
        FollowUpOutcome.Failure.UpstreamError
    }
}
