package br.vendas.app.reminders

import br.vendas.app.domain.DailyReminder
import br.vendas.app.domain.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReminderInboxTest {

    private class MemoryStore(var saved: List<ReminderEntry> = emptyList()) : ReminderInboxStore {
        var saves = 0

        override fun load() = saved

        override fun save(entries: List<ReminderEntry>) {
            saved = entries
            saves++
        }
    }

    private val day = LocalDate.of(2026, 12, 8)
    private val reminder = DailyReminder(1, Money(6666), 2, Money(4000))

    @Test
    fun `a new reminder is kept unread, newest first`() {
        val store = MemoryStore()
        val inbox = ReminderInbox(store)
        inbox.add(day.minusDays(1), reminder)
        inbox.add(day, reminder)
        assertEquals(listOf(day, day.minusDays(1)), inbox.entries.value.map { it.day })
        assertTrue(inbox.entries.value.none { it.read })
        assertEquals(inbox.entries.value, store.saved)
    }

    @Test
    fun `a second reminder on the same day replaces the first`() {
        val inbox = ReminderInbox(MemoryStore())
        inbox.add(day, reminder)
        inbox.markAllRead()
        val later = reminder.copy(dueTodayCustomers = 3)
        inbox.add(day, later)
        assertEquals(listOf(ReminderEntry(day, later, read = false)), inbox.entries.value)
    }

    @Test
    fun `keeps only the last thirty`() {
        val inbox = ReminderInbox(MemoryStore())
        repeat(ReminderInbox.MAX_ENTRIES + 5) { inbox.add(day.minusDays(it.toLong()), reminder) }
        assertEquals(ReminderInbox.MAX_ENTRIES, inbox.entries.value.size)
        assertEquals(day, inbox.entries.value.first().day)
    }

    @Test
    fun `marking read saves once and does nothing when all are read`() {
        val store = MemoryStore(listOf(ReminderEntry(day, reminder)))
        val inbox = ReminderInbox(store)
        inbox.markAllRead()
        assertTrue(store.saved.single().read)
        inbox.markAllRead()
        assertEquals(1, store.saves)
    }

    @Test
    fun `clear empties the list`() {
        val store = MemoryStore(listOf(ReminderEntry(day, reminder)))
        ReminderInbox(store).clear()
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun `an entry survives being written and read back`() {
        val entry = ReminderEntry(day, reminder, read = true)
        assertEquals(entry, ReminderEntryCodec.decode(ReminderEntryCodec.encode(entry)))
        assertFalse(ReminderEntryCodec.decode(ReminderEntryCodec.encode(entry.copy(read = false)))!!.read)
    }

    @Test
    fun `a broken line is left out`() {
        assertNull(ReminderEntryCodec.decode(""))
        assertNull(ReminderEntryCodec.decode("2026-12-08;x;1;0;0;false"))
        assertNull(ReminderEntryCodec.decode("2026-12-08;1;1;0;0"))
    }
}
