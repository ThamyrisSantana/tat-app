package br.vendas.app.ui.notices

import br.vendas.app.domain.DailyReminder
import br.vendas.app.domain.Money
import br.vendas.app.reminders.ReminderEntry
import br.vendas.app.reminders.ReminderInbox
import br.vendas.app.reminders.ReminderInboxStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NoticesViewModelTest {

    private class MemoryStore(var saved: List<ReminderEntry>) : ReminderInboxStore {
        override fun load() = saved

        override fun save(entries: List<ReminderEntry>) {
            saved = entries
        }
    }

    private val today = LocalDate.of(2026, 12, 8)
    private val reminder = DailyReminder(1, Money(6666), 0, Money(0))

    @Test
    fun `opening marks everything read, clears the notification and keeps the new tag`() {
        val store = MemoryStore(
            listOf(ReminderEntry(today, reminder), ReminderEntry(today.minusDays(1), reminder, read = true)),
        )
        var dismissed = 0
        val viewModel = NoticesViewModel(ReminderInbox(store)) { dismissed++ }

        viewModel.markRead()

        assertTrue(store.saved.all { it.read })
        assertEquals(1, dismissed)
        assertEquals(setOf(today), viewModel.newDays)

        // Coming back to the screen keeps what was new on this visit.
        viewModel.markRead()
        assertEquals(setOf(today), viewModel.newDays)
    }
}
