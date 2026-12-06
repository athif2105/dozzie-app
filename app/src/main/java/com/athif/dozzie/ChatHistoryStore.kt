package com.athif.dozzie

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.TimeZone

// ── DTOs ─────────────────────────────────────────────────────────────────────

data class SavedMessage(
    @SerializedName("role") val role: String,  // "user" | "assistant"
    @SerializedName("text") val text: String,
    @SerializedName("at")   val at:   Long?  = null,
)

data class SavedChat(
    @SerializedName("id")        val id:        String,
    @SerializedName("title")     val title:     String,
    @SerializedName("updatedAt") val updatedAt: Long,
    @SerializedName("messages")  val messages:  List<SavedMessage>,
)

// internal wrapper for Gson round-trip
private data class ChatHistoryFile(
    @SerializedName("chats") val chats: List<SavedChat>,
)

// ── Pure helpers (top-level, testable without Android) ───────────────────────

/** Title = first user message text, trimmed, capped at 40 chars. */
internal fun titleFrom(thread: List<ChatItem>): String {
    val first = thread.filterIsInstance<ChatItem.UserMsg>().firstOrNull()?.text?.trim() ?: ""
    return if (first.length > 40) first.take(40) else first
}

/** Serialise a thread to a SavedChat. Skips Thinking, ErrorMsg; caps at 100 messages. */
internal fun toSaved(id: String, thread: List<ChatItem>, now: Long): SavedChat {
    val messages = thread.mapNotNull { item ->
        when (item) {
            is ChatItem.UserMsg      -> SavedMessage("user",      item.text)
            is ChatItem.AssistantMsg -> SavedMessage("assistant", item.text, at = item.createdAtMs)
            else -> null
        }
    }.takeLast(100)
    return SavedChat(
        id        = id,
        title     = titleFrom(thread),
        updatedAt = now,
        messages  = messages,
    )
}

/** Insert or replace by id; keep newest 50; newest first. */
internal fun upsertChat(list: List<SavedChat>, chat: SavedChat): List<SavedChat> =
    (listOf(chat) + list.filter { it.id != chat.id })
        .sortedByDescending { it.updatedAt }
        .take(50)

/** Filter by title, case-insensitive. */
internal fun filterByTitle(list: List<SavedChat>, query: String): List<SavedChat> =
    if (query.isBlank()) list
    else list.filter { it.title.contains(query.trim(), ignoreCase = true) }

/** Rebuild a ChatItem thread from a SavedChat. ttsIdSupplier must be a counter. */
internal fun toThread(saved: SavedChat, ttsIdSupplier: () -> Int): List<ChatItem> =
    saved.messages.mapNotNull { msg ->
        when (msg.role) {
            "user"      -> ChatItem.UserMsg(msg.text)
            "assistant" -> ChatItem.AssistantMsg(
                text        = msg.text,
                ttsId       = ttsIdSupplier(),
                createdAtMs = msg.at ?: saved.updatedAt,
            )
            else        -> null
        }
    }

/**
 * Human-readable time label: "Today", "Yesterday", or "MMM d" (e.g. "Dec 5").
 * [tz] is injected so tests are not midnight-flaky.
 */
internal fun relativeLabel(ts: Long, now: Long, tz: TimeZone = TimeZone.getDefault()): String {
    val cal = Calendar.getInstance(tz).apply { timeInMillis = now }
    val todayDayOfYear = cal.get(Calendar.DAY_OF_YEAR)
    val todayYear      = cal.get(Calendar.YEAR)

    val then = Calendar.getInstance(tz).apply { timeInMillis = ts }
    val thenDayOfYear  = then.get(Calendar.DAY_OF_YEAR)
    val thenYear       = then.get(Calendar.YEAR)

    return when {
        thenYear == todayYear && thenDayOfYear == todayDayOfYear          -> "Today"
        thenYear == todayYear && thenDayOfYear == todayDayOfYear - 1      -> "Yesterday"
        thenYear == todayYear - 1 && thenDayOfYear == 365 &&
            todayDayOfYear == 1                                            -> "Yesterday"
        else -> {
            val month = then.getDisplayName(Calendar.MONTH, Calendar.SHORT, java.util.Locale.getDefault()) ?: ""
            val day   = then.get(Calendar.DAY_OF_MONTH)
            "$month $day"
        }
    }
}

// ── Validate a parsed SavedChat (Gson can produce null in non-null fields) ───

private fun SavedChat?.isValid(): Boolean =
    this != null && !id.isNullOrBlank() && !title.isNullOrBlank() && messages != null

// ── ChatHistoryStore ──────────────────────────────────────────────────────────

class ChatHistoryStore(
    private val file:    File,
    private val tmpFile: File,
    private val gson:    Gson = Gson(),
) {
    private val mutex   = Mutex()
    private var loaded  = false
    private var _chats  = mutableListOf<SavedChat>()

    private val _flow   = MutableStateFlow<List<SavedChat>>(emptyList())
    val chats: StateFlow<List<SavedChat>> = _flow.asStateFlow()

    companion object {
        @Volatile private var instance: ChatHistoryStore? = null

        fun get(context: Context): ChatHistoryStore = instance ?: synchronized(this) {
            instance ?: ChatHistoryStore(
                file    = File(context.applicationContext.filesDir, "chat_history.json"),
                tmpFile = File(context.applicationContext.filesDir, "chat_history.json.tmp"),
            ).also { instance = it }
        }
    }

    /** Load from disk (no-op if already loaded). Call once on service start. */
    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock { ensureLoadedLocked() }
        _flow.value = _chats.toList()
    }

    /** Upsert a chat and persist. */
    suspend fun save(chat: SavedChat) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            _chats = upsertChat(_chats, chat).toMutableList()
            writeLocked()
        }
        _flow.value = _chats.toList()
    }

    /** Delete a chat by id. */
    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            _chats.removeAll { it.id == id }
            writeLocked()
        }
        _flow.value = _chats.toList()
    }

    /** Wipe all history (sign-out). */
    suspend fun clearAll() = withContext(Dispatchers.IO) {
        mutex.withLock {
            _chats.clear()
            loaded = true
            file.delete()
            tmpFile.delete()
        }
        _flow.value = emptyList()
    }

    // ── Internals ─────────────────────────────────────────────────────────────

    private fun ensureLoadedLocked() {
        if (loaded) return
        loaded = true
        try {
            val text = if (file.exists()) file.readText() else return
            val parsed = gson.fromJson(text, ChatHistoryFile::class.java) ?: return
            _chats = parsed.chats
                .mapNotNull { it.takeIf { c -> c.isValid() } }
                .sortedByDescending { it.updatedAt }
                .take(50)
                .toMutableList()
        } catch (_: Exception) {
            // corrupted file → treat as empty, don't crash
        }
    }

    private fun writeLocked() {
        try {
            val json = gson.toJson(ChatHistoryFile(_chats))
            tmpFile.writeText(json)
            if (!tmpFile.renameTo(file)) {
                file.delete()
                tmpFile.renameTo(file)
            }
        } catch (_: Exception) { /* best-effort */ }
    }
}
