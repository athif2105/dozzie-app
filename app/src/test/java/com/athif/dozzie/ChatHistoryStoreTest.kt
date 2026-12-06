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
}
