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
    @SerializedName("id")             val id:             String,
    @SerializedName("title")          val title:          String,
    @SerializedName("updatedAt")      val updatedAt:      Long,
    @SerializedName("messages")       val messages:       List<SavedMessage>,
    @SerializedName("titleManual")    val titleManual:    Boolean = false,
    @SerializedName("titleGenerated") val titleGenerated: Boolean = false,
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
            is ChatItem.UserMsg      -> SavedMessage("user",      item.text, at = item.createdAtMs.takeIf { it > 0L })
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
            "user"      -> ChatItem.UserMsg(
                text        = msg.text,
                createdAtMs = msg.at ?: 0L,  // 0 = unknown; tap card hides the date line
            )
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

// ── Chat grouping by date ─────────────────────────────────────────────────────

data class ChatDateGroup(val label: String, val chats: List<SavedChat>)

/**
 * Group chats into Today / Yesterday / Previous 7 days / Older sections.
 * [now] and [zone] are injected so tests are not midnight-flaky.
 * Each group is newest-first; empty groups are omitted.
 */
internal fun groupChatsByDate(
    chats: List<SavedChat>,
    now:   Long,
    zone:  TimeZone = TimeZone.getDefault(),
): List<ChatDateGroup> {
    fun midnight(ts: Long): Long {
        val c = Calendar.getInstance(zone).apply {
            timeInMillis = ts
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0);       set(Calendar.MILLISECOND, 0)
        }
        return c.timeInMillis
    }
    val nowMidnight  = midnight(now)
    fun daysDiff(ts: Long): Int = ((nowMidnight - midnight(ts)) / 86_400_000L).toInt().coerceAtLeast(0)

    val today = mutableListOf<SavedChat>()
    val yest  = mutableListOf<SavedChat>()
    val week  = mutableListOf<SavedChat>()
    val older = mutableListOf<SavedChat>()
    for (c in chats.sortedByDescending { it.updatedAt }) {
        when (daysDiff(c.updatedAt)) {
            0        -> today.add(c)
            1        -> yest.add(c)
            in 2..7  -> week.add(c)
            else     -> older.add(c)
        }
    }
    return buildList {
        if (today.isNotEmpty()) add(ChatDateGroup("Today",           today))
        if (yest.isNotEmpty())  add(ChatDateGroup("Yesterday",       yest))
        if (week.isNotEmpty())  add(ChatDateGroup("Previous 7 days", week))
        if (older.isNotEmpty()) add(ChatDateGroup("Older",           older))
    }
}

// ── Message date/time label ───────────────────────────────────────────────────

/**
 * Format a message timestamp for the user-bubble tap card.
 * Returns null when [ts] == 0L (timestamp unknown — hide the date line).
 * Example: "6 Dec, 6:32 PM" or "6 Dec 2023, 6:32 PM" if year differs from [nowMs].
 */
internal fun formatMsgDateTime(
    ts:     Long,
    nowMs:  Long,
    use24h: Boolean,
    tz:     TimeZone = TimeZone.getDefault(),
    locale: java.util.Locale = java.util.Locale.getDefault(),
): String? {
    if (ts == 0L) return null
    val tsCal  = Calendar.getInstance(tz).apply { timeInMillis = ts }
    val nowCal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
    val sameYear = tsCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
    val day   = tsCal.get(Calendar.DAY_OF_MONTH)
    val month = tsCal.getDisplayName(Calendar.MONTH, Calendar.SHORT, locale) ?: ""
    val year  = tsCal.get(Calendar.YEAR)
    val h24   = tsCal.get(Calendar.HOUR_OF_DAY)
    val min   = tsCal.get(Calendar.MINUTE).toString().padStart(2, '0')
    val dateStr = if (sameYear) "$day $month" else "$day $month $year"
    val timeStr = if (use24h) "$h24:$min"
                  else { val h12 = if (h24 == 0 || h24 == 12) 12 else h24 % 12
                         val ap  = if (h24 < 12) "AM" else "PM"
                         "$h12:$min $ap" }
    return "$dateStr, $timeStr"
}

// ── Rename validation ─────────────────────────────────────────────────────────

/**
 * Validate and clean a rename input.
 * Returns the trimmed, capped (40 chars) title, or null if blank.
 */
internal fun validateRename(raw: String): String? {
    val trimmed = raw.trim()
    return if (trimmed.isBlank()) null else trimmed.take(40)
}

// ── Typewriter reveal helpers ─────────────────────────────────────────────────

/**
 * Returns text up to and including the [visibleWords]-th word (1-based).
 * Words are runs of non-whitespace; original spacing between them is preserved.
 * Returns the full [text] when [visibleWords] ≥ actual word count.
 * Returns "" when [visibleWords] ≤ 0 or [text] is empty.
 */
internal fun revealPrefix(text: String, visibleWords: Int): String {
    if (visibleWords <= 0 || text.isEmpty()) return ""
    var count = 0
    var i     = 0
    val len   = text.length
    while (i < len) {
        while (i < len && text[i].isWhitespace()) i++
        if (i == len) break
        while (i < len && !text[i].isWhitespace()) i++
        count++
        if (count >= visibleWords) return text.substring(0, i)
    }
    return text
}

/** Delay (ms) between words so the full reveal takes ~2500ms; clamped to [15, 45] ms. */
internal fun revealDelayMs(wordCount: Int): Long =
    (2500L / maxOf(wordCount, 1)).coerceIn(15L, 45L)

/** Pure gate: should a reply animate at all? */
internal fun shouldAnimateReveal(animate: Boolean, finished: Boolean, animEnabled: Boolean): Boolean =
    animate && !finished && animEnabled

/**
 * Target alpha values for the thread edge fades.
 * reverseLayout=true: canScrollForward = older content hidden above (top fade),
 * canScrollBackward = newer content hidden below (bottom fade, only while scrolled up).
 * Returns Pair(topAlpha, bottomAlpha) each 0f or 1f.
 */
internal fun threadFadeAlphas(canScrollForward: Boolean, canScrollBackward: Boolean): Pair<Float, Float> =
    Pair(if (canScrollForward) 1f else 0f, if (canScrollBackward) 1f else 0f)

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

    /**
     * Merge-safe save: persists the thread for [id] without overwriting a manually
     * set or AI-generated title.  Call instead of save(toSaved(...)) from the service.
     * [resetTitleGenerated] should be true when the first user message was edited.
     */
    suspend fun saveThread(
        id:                  String,
        thread:              List<ChatItem>,
        now:                 Long,
        resetTitleGenerated: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureLoadedLocked()
            val existing = _chats.find { it.id == id }
            val base     = toSaved(id, thread, now)
            val merged = when {
                existing?.titleManual == true -> base.copy(
                    title          = existing.title,
                    titleManual    = true,
                    titleGenerated = existing.titleGenerated,
                )
                existing?.titleGenerated == true && !resetTitleGenerated -> base.copy(
                    title          = existing.title,
                    titleGenerated = true,
                )
                resetTitleGenerated -> base.copy(titleGenerated = false, titleManual = false)
                else                -> base
            }
            _chats = upsertChat(_chats, merged).toMutableList()
            writeLocked()
        }
        _flow.value = _chats.toList()
    }

    /**
     * Rename a chat and mark it manual so the AI title never overwrites it.
     * Does not bump updatedAt so the chat does not reorder in the list.
     */
    suspend fun rename(id: String, newTitle: String): Boolean {
        val trimmed = validateRename(newTitle) ?: return false
        withContext(Dispatchers.IO) {
            mutex.withLock {
                ensureLoadedLocked()
                val idx = _chats.indexOfFirst { it.id == id }
                if (idx >= 0) {
                    _chats[idx] = _chats[idx].copy(title = trimmed, titleManual = true)
                    writeLocked()
                }
            }
            _flow.value = _chats.toList()
        }
        return true
    }

    /**
     * Apply an AI-generated title.  No-op when: chat not found, chat deleted,
     * or titleManual is already set.  Does not bump updatedAt.
     */
    suspend fun applyGeneratedTitle(id: String, title: String): Boolean {
        val trimmed = title.trim().take(40)
        if (trimmed.isBlank()) return false
        var applied = false
        withContext(Dispatchers.IO) {
            mutex.withLock {
                ensureLoadedLocked()
                val idx = _chats.indexOfFirst { it.id == id }
                if (idx >= 0 && !_chats[idx].titleManual) {
                    _chats[idx] = _chats[idx].copy(title = trimmed, titleGenerated = true)
                    writeLocked()
                    applied = true
                }
            }
            _flow.value = _chats.toList()
        }
        return applied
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
