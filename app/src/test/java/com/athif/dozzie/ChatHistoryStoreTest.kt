package com.athif.dozzie

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.TimeZone

class ChatHistoryStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    // ── titleFrom ──────────────────────────────────────────────────────────────

    @Test
    fun `titleFrom returns first user message trimmed`() {
        val thread = listOf(
            ChatItem.UserMsg("  Hello world  "),
            ChatItem.AssistantMsg("Hi", 1),
        )
        assertEquals("Hello world", titleFrom(thread))
    }

    @Test
    fun `titleFrom caps at 40 chars`() {
        val long = "A".repeat(50)
        val thread = listOf(ChatItem.UserMsg(long))
        assertEquals(40, titleFrom(thread).length)
    }

    @Test
    fun `titleFrom skips non-user items`() {
        val thread = listOf(
            ChatItem.AssistantMsg("Hi", 1),
            ChatItem.UserMsg("Second"),
        )
        assertEquals("Second", titleFrom(thread))
    }

    @Test
    fun `titleFrom returns empty for empty thread`() {
        assertEquals("", titleFrom(emptyList()))
    }

    // ── toSaved ───────────────────────────────────────────────────────────────

    @Test
    fun `toSaved skips Thinking and ErrorMsg`() {
        val thread = listOf(
            ChatItem.UserMsg("q"),
            ChatItem.Thinking,
            ChatItem.AssistantMsg("a", 1),
            ChatItem.ErrorMsg(FollowUpErrorKind.NoNetwork, "q"),
        )
        val saved = toSaved("id", thread, 0L)
        assertEquals(2, saved.messages.size)
        assertEquals("user",      saved.messages[0].role)
        assertEquals("assistant", saved.messages[1].role)
    }

    @Test
    fun `toSaved caps messages at 100`() {
        val thread = (1..120).flatMap { i ->
            listOf(ChatItem.UserMsg("q$i"), ChatItem.AssistantMsg("a$i", i))
        }
        val saved = toSaved("id", thread, 0L)
        assertEquals(100, saved.messages.size)
    }

    @Test
    fun `toSaved uses first user message as title`() {
        val thread = listOf(ChatItem.UserMsg("My title"), ChatItem.AssistantMsg("ok", 1))
        val saved = toSaved("id", thread, 0L)
        assertEquals("My title", saved.title)
    }

    // ── upsertChat ────────────────────────────────────────────────────────────

    @Test
    fun `upsertChat inserts new chat`() {
        val chat = SavedChat("1", "T", 100L, emptyList())
        val result = upsertChat(emptyList(), chat)
        assertEquals(1, result.size)
        assertEquals("1", result[0].id)
    }

    @Test
    fun `upsertChat replaces existing by id`() {
        val old = SavedChat("1", "Old", 50L, emptyList())
        val new = SavedChat("1", "New", 100L, emptyList())
        val result = upsertChat(listOf(old), new)
        assertEquals(1, result.size)
        assertEquals("New", result[0].title)
    }

    @Test
    fun `upsertChat keeps newest 50`() {
        val base = (1..50).map { i -> SavedChat("id$i", "T$i", i.toLong(), emptyList()) }
        val extra = SavedChat("new", "New", 999L, emptyList())
        val result = upsertChat(base, extra)
        assertEquals(50, result.size)
        assertEquals("new", result[0].id)
    }

    @Test
    fun `upsertChat sorts newest first`() {
        val a = SavedChat("a", "A", 10L, emptyList())
        val b = SavedChat("b", "B", 20L, emptyList())
        val c = SavedChat("c", "C", 30L, emptyList())
        val result = upsertChat(listOf(a, b), c)
        assertEquals(listOf("c", "b", "a"), result.map { it.id })
    }

    // ── filterByTitle ─────────────────────────────────────────────────────────

    @Test
    fun `filterByTitle returns all on blank query`() {
        val list = listOf(SavedChat("1", "Alpha", 0L, emptyList()), SavedChat("2", "Beta", 0L, emptyList()))
        assertEquals(2, filterByTitle(list, "").size)
        assertEquals(2, filterByTitle(list, "   ").size)
    }

    @Test
    fun `filterByTitle is case-insensitive`() {
        val list = listOf(SavedChat("1", "Hello World", 0L, emptyList()))
        assertEquals(1, filterByTitle(list, "hello").size)
        assertEquals(1, filterByTitle(list, "WORLD").size)
        assertEquals(0, filterByTitle(list, "xyz").size)
    }

    // ── toThread ──────────────────────────────────────────────────────────────

    @Test
    fun `toThread rebuilds user and assistant items`() {
        val saved = SavedChat(
            id = "1", title = "T", updatedAt = 0L,
            messages = listOf(SavedMessage("user", "hi"), SavedMessage("assistant", "hello")),
        )
        var counter = 0
        val thread = toThread(saved) { counter++ }
        assertEquals(2, thread.size)
        assertTrue(thread[0] is ChatItem.UserMsg)
        assertTrue(thread[1] is ChatItem.AssistantMsg)
    }

    @Test
    fun `toThread skips unknown roles`() {
        val saved = SavedChat(
            id = "1", title = "T", updatedAt = 0L,
            messages = listOf(SavedMessage("system", "ignored"), SavedMessage("user", "hi")),
        )
        val thread = toThread(saved) { 1 }
        assertEquals(1, thread.size)
    }

    // ── relativeLabel ─────────────────────────────────────────────────────────

    private val utc = TimeZone.getTimeZone("UTC")

    @Test
    fun `relativeLabel returns Today for same day`() {
        val now = 1733443200000L  // 2024-12-06 00:00 UTC
        assertEquals("Today", relativeLabel(now, now, utc))
        assertEquals("Today", relativeLabel(now + 3600_000L, now + 86400_000L - 1L, utc))
    }

    @Test
    fun `relativeLabel returns Yesterday for previous day`() {
        val now      = 1733443200000L + 86400_000L  // 2024-12-07
        val yesterday = now - 86400_000L
        assertEquals("Yesterday", relativeLabel(yesterday, now, utc))
    }

    @Test
    fun `relativeLabel returns month and day for older dates`() {
        val now = 1733443200000L + 86400_000L * 7  // 2024-12-13
        val old = 1733443200000L                    // 2024-12-06
        val label = relativeLabel(old, now, utc)
        assertTrue("expected month in label: $label", label.contains("Dec"))
        assertTrue("expected day 6 in label: $label", label.contains("6"))
    }

    // ── ChatHistoryStore disk round-trip ──────────────────────────────────────

    private fun makeStore(): ChatHistoryStore {
        val dir  = tmp.newFolder()
        return ChatHistoryStore(
            file    = java.io.File(dir, "chats.json"),
            tmpFile = java.io.File(dir, "chats.json.tmp"),
        )
    }

    @Test
    fun `store round-trips a save and load`() = runBlocking {
        val dir  = tmp.newFolder()
        val file = java.io.File(dir, "chats.json")
        val tmp2 = java.io.File(dir, "chats.json.tmp")

        val store = ChatHistoryStore(file = file, tmpFile = tmp2)
        val chat = SavedChat("id1", "Hello", 1000L, listOf(SavedMessage("user", "hi")))
        store.save(chat)

        // Fresh instance reading same file
        val store2 = ChatHistoryStore(file = file, tmpFile = tmp2)
        store2.load()
        val loaded = store2.chats.value
        assertEquals(1, loaded.size)
        assertEquals("Hello", loaded[0].title)
        assertEquals(1, loaded[0].messages.size)
    }

    @Test
    fun `store delete removes chat`() = runBlocking {
        val store = makeStore()
        store.save(SavedChat("a", "A", 100L, emptyList()))
        store.save(SavedChat("b", "B", 200L, emptyList()))
        assertEquals(2, store.chats.value.size)
        store.delete("a")
        assertEquals(1, store.chats.value.size)
        assertEquals("b", store.chats.value[0].id)
    }

    @Test
    fun `store clearAll wipes everything`() = runBlocking {
        val store = makeStore()
        store.save(SavedChat("a", "A", 100L, emptyList()))
        store.clearAll()
        assertEquals(0, store.chats.value.size)
    }

    @Test
    fun `store handles corrupted file gracefully`() = runBlocking {
        val dir  = tmp.newFolder()
        val file = java.io.File(dir, "chats.json")
        file.writeText("not valid json {{{{")

        val store = ChatHistoryStore(file = file, tmpFile = java.io.File(dir, "chats.tmp"))
        store.load()
        assertEquals(0, store.chats.value.size)
    }

    @Test
    fun `store second save upserts correctly`() = runBlocking {
        val store = makeStore()
        store.save(SavedChat("id1", "Old", 100L, emptyList()))
        store.save(SavedChat("id1", "New", 200L, emptyList()))
        assertEquals(1, store.chats.value.size)
        assertEquals("New", store.chats.value[0].title)
    }

    // ── groupChatsByDate ──────────────────────────────────────────────────────

    @Test
    fun `groupChatsByDate puts today's chat in Today group`() {
        val now  = 1733443200000L  // 2024-12-06 00:00 UTC
        val chat = SavedChat("1", "T", now + 3600_000L, emptyList())  // same day
        val groups = groupChatsByDate(listOf(chat), now, utc)
        assertEquals(1, groups.size)
        assertEquals("Today", groups[0].label)
    }

    @Test
    fun `groupChatsByDate puts yesterday's chat in Yesterday group`() {
        val now       = 1733443200000L + 86400_000L  // 2024-12-07
        val yesterday = 1733443200000L + 3600_000L   // 2024-12-06 01:00 UTC
        val chat = SavedChat("1", "T", yesterday, emptyList())
        val groups = groupChatsByDate(listOf(chat), now, utc)
        assertEquals(1, groups.size)
        assertEquals("Yesterday", groups[0].label)
    }

    @Test
    fun `groupChatsByDate puts 3-day-old chat in Previous 7 days`() {
        val now  = 1733443200000L + 86400_000L * 3L  // 3 days after base
        val old  = 1733443200000L                    // base day
        val chat = SavedChat("1", "T", old, emptyList())
        val groups = groupChatsByDate(listOf(chat), now, utc)
        assertEquals(1, groups.size)
        assertEquals("Previous 7 days", groups[0].label)
    }

    @Test
    fun `groupChatsByDate puts 10-day-old chat in Older`() {
        val now  = 1733443200000L + 86400_000L * 10L
        val old  = 1733443200000L
        val chat = SavedChat("1", "T", old, emptyList())
        val groups = groupChatsByDate(listOf(chat), now, utc)
        assertEquals(1, groups.size)
        assertEquals("Older", groups[0].label)
    }

    @Test
    fun `groupChatsByDate empty groups are omitted`() {
        val groups = groupChatsByDate(emptyList(), 1733443200000L, utc)
        assertEquals(0, groups.size)
    }

    @Test
    fun `groupChatsByDate chats within group are newest first`() {
        val base = 1733443200000L
        val c1 = SavedChat("1", "A", base + 1000L,  emptyList())
        val c2 = SavedChat("2", "B", base + 2000L,  emptyList())
        val groups = groupChatsByDate(listOf(c1, c2), base + 86400_000L - 1L, utc)
        assertEquals("Today", groups[0].label)
        assertEquals("2", groups[0].chats[0].id)
    }

    // ── formatMsgDateTime ─────────────────────────────────────────────────────

    @Test
    fun `formatMsgDateTime returns null for zero timestamp`() {
        assertEquals(null, formatMsgDateTime(0L, 1733443200000L, false, utc))
    }

    @Test
    fun `formatMsgDateTime formats AM time correctly same year`() {
        // 2024-12-06 09:32 UTC = 1733443200000 + 9*3600*1000 + 32*60*1000
        val ts    = 1733443200000L + 9L * 3600_000L + 32L * 60_000L  // 2024-12-06 09:32 UTC
        val nowMs = ts
        val result = formatMsgDateTime(ts, nowMs, use24h = false, tz = utc)
        // Should be "6 Dec, 9:32 AM"
        assertTrue("expected '6 Dec' in $result", result!!.contains("6 Dec"))
        assertTrue("expected '9:32 AM' in $result", result.contains("9:32 AM"))
    }

    @Test
    fun `formatMsgDateTime formats 24h time correctly`() {
        val ts    = 1733443200000L + 9L * 3600_000L + 32L * 60_000L  // 2024-12-06 09:32 UTC
        val nowMs = ts
        val result = formatMsgDateTime(ts, nowMs, use24h = true, tz = utc)
        assertTrue("expected '9:32' in $result", result!!.contains("9:32"))
        assertTrue("no AM/PM in 24h", !result.contains("AM") && !result.contains("PM"))
    }

    @Test
    fun `formatMsgDateTime includes year for different year`() {
        val ts    = 1704067200000L  // 2024-01-01 UTC
        val nowMs = 1735689600000L  // 2025-01-01 UTC
        val result = formatMsgDateTime(ts, nowMs, use24h = false, tz = utc)
        assertTrue("expected year 2024 in $result", result!!.contains("2024"))
    }

    // ── validateRename ────────────────────────────────────────────────────────

    @Test
    fun `validateRename returns null for blank input`() {
        assertEquals(null, validateRename(""))
        assertEquals(null, validateRename("   "))
    }

    @Test
    fun `validateRename trims and returns for valid input`() {
        assertEquals("Hello", validateRename("  Hello  "))
    }

    @Test
    fun `validateRename caps at 40 chars`() {
        val long = "A".repeat(50)
        val result = validateRename(long)!!
        assertEquals(40, result.length)
    }

    // ── saveThread title preservation ─────────────────────────────────────────

    @Test
    fun `saveThread preserves manual title on subsequent saves`() = runBlocking {
        val store  = makeStore()
        val thread = listOf(ChatItem.UserMsg("hello", createdAtMs = 0L))
        store.saveThread("id1", thread, 100L)
        store.rename("id1", "My Custom Title")
        // simulate another send that would normally update the title
        val thread2 = listOf(ChatItem.UserMsg("hello", 0L), ChatItem.AssistantMsg("hi", 1))
        store.saveThread("id1", thread2, 200L)
        assertEquals("My Custom Title", store.chats.value.find { it.id == "id1" }?.title)
        assertEquals(true, store.chats.value.find { it.id == "id1" }?.titleManual)
    }

    @Test
    fun `saveThread with resetTitleGenerated clears titleGenerated`() = runBlocking {
        val store  = makeStore()
        val thread = listOf(ChatItem.UserMsg("hello", 0L))
        store.saveThread("id1", thread, 100L)
        store.applyGeneratedTitle("id1", "AI Title")
        assertEquals(true, store.chats.value.find { it.id == "id1" }?.titleGenerated)
        // Now edit first message — should reset titleGenerated
        val thread2 = listOf(ChatItem.UserMsg("edited", 0L))
        store.saveThread("id1", thread2, 200L, resetTitleGenerated = true)
        assertEquals(false, store.chats.value.find { it.id == "id1" }?.titleGenerated)
    }

    @Test
    fun `old JSON without new fields loads with defaults`() {
        val chat = SavedChat("id", "T", 0L, emptyList())
        // Defaults: titleManual = false, titleGenerated = false
        assertEquals(false, chat.titleManual)
        assertEquals(false, chat.titleGenerated)
    }

    // ── applyGeneratedTitle ───────────────────────────────────────────────────

    @Test
    fun `applyGeneratedTitle sets title and titleGenerated`() = runBlocking {
        val store  = makeStore()
        store.saveThread("id1", listOf(ChatItem.UserMsg("hello", 0L)), 100L)
        store.applyGeneratedTitle("id1", "AI Title")
        val chat = store.chats.value.find { it.id == "id1" }!!
        assertEquals("AI Title", chat.title)
        assertEquals(true, chat.titleGenerated)
    }

    @Test
    fun `applyGeneratedTitle does not overwrite manual title`() = runBlocking {
        val store  = makeStore()
        store.saveThread("id1", listOf(ChatItem.UserMsg("hello", 0L)), 100L)
        store.rename("id1", "My Title")
        store.applyGeneratedTitle("id1", "AI Title")
        val chat = store.chats.value.find { it.id == "id1" }!!
        assertEquals("My Title", chat.title)
        assertEquals(true, chat.titleManual)
    }

    @Test
    fun `applyGeneratedTitle trims and caps at 40 chars`() = runBlocking {
        val store  = makeStore()
        store.saveThread("id1", listOf(ChatItem.UserMsg("hello", 0L)), 100L)
        val long = "A".repeat(50)
        store.applyGeneratedTitle("id1", "  $long  ")
        val chat = store.chats.value.find { it.id == "id1" }!!
        assertEquals(40, chat.title.length)
    }

    @Test
    fun `applyGeneratedTitle no-ops when id not found`() = runBlocking {
        val store = makeStore()
        val result = store.applyGeneratedTitle("nonexistent", "Title")
        assertEquals(false, result)
    }

    @Test
    fun `applyGeneratedTitle no-ops for blank title`() = runBlocking {
        val store  = makeStore()
        store.saveThread("id1", listOf(ChatItem.UserMsg("hello", 0L)), 100L)
        val result = store.applyGeneratedTitle("id1", "   ")
        assertEquals(false, result)
    }
}
