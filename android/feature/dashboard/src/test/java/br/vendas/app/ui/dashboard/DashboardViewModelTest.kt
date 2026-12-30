package br.vendas.app.ui.dashboard

import app.cash.turbine.test
import br.vendas.app.core.ui.R
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.DailyReminder
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.reminders.ReminderEntry
import br.vendas.app.reminders.ReminderInbox
import br.vendas.app.reminders.ReminderInboxStore
import br.vendas.app.testing.FakeSalesRepository
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.TEST_TODAY
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import br.vendas.app.testing.fixedClock
import br.vendas.app.ui.common.ErrorKind
import br.vendas.app.ui.common.LoadState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/** The home screen: what is open, late and due this week, the bell's unread dot, and pull to refresh. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class DashboardViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private class MemoryStore(var saved: List<ReminderEntry> = emptyList()) : ReminderInboxStore {
        override fun load() = saved

        override fun save(entries: List<ReminderEntry>) {
            saved = entries
        }
    }

    private val today = TEST_TODAY
    private val repository = FakeSalesRepository()
    private val shop = MutableStateFlow(ShopSettings(name = "Loja da Ana"))
    private val inbox = ReminderInbox(MemoryStore())
    private val bolsa = repository.givenProduct("Bolsa", Money(10000))
    private val batom = repository.givenProduct("Batom", Money(2500))

    private fun viewModel() = DashboardViewModel(repository, shop, inbox, TestTexts, fixedClock())

    private fun sale(customerId: String, product: String, installments: Int, purchaseDate: LocalDate, firstDue: LocalDate? = null) =
        NewPurchase(customerId, listOf(NewPurchaseItem(product, 1)), installments, purchaseDate, firstDue, notes = null)

    @Test
    fun `sums what is open, what is late and what is due in the next seven days`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val bia = repository.givenCustomer("Bia")
        val cris = repository.givenCustomer("Cris")
        // Two installments of R$ 50,00: the first ten days late, the second weeks away.
        repository.givenPurchase(sale(ana.id, bolsa.id, 2, today.minusDays(40), firstDue = today.minusDays(10)))
        // Cash, due today: still open and due this week.
        repository.givenPurchase(sale(bia.id, batom.id, 1, today))
        // Paid in full: not open at all.
        repository.givenPurchase(sale(cris.id, batom.id, 1, today.minusDays(3)), paid = Money(2500))
        val viewModel = viewModel()

        advanceUntilIdle()

        val data = (viewModel.loader.state.value as LoadState.Ready).data
        assertEquals(Money(12500), data.totalOpen)
        assertEquals(Money(5000), data.overdueTotal)
        assertEquals(Money(2500), data.dueSoonTotal)
        // Ana's second installment, weeks away.
        assertEquals(Money(5000), data.laterTotal)
        assertEquals(listOf("Ana"), data.overdue.map { it.customerName })
        assertEquals(listOf(today.minusDays(10)), data.overdue.map { it.installment.dueDate })
        assertEquals(listOf("Bia"), data.upcoming.map { it.customerName })
    }

    @Test
    fun `an installment due in eight days is open but not due this week`() = runTest {
        val ana = repository.givenCustomer("Ana")
        repository.givenPurchase(sale(ana.id, batom.id, 2, today.minusDays(20), firstDue = today.plusDays(8)))
        val viewModel = viewModel()

        advanceUntilIdle()

        val data = (viewModel.loader.state.value as LoadState.Ready).data
        assertEquals(Money(2500), data.totalOpen)
        assertEquals(Money.ZERO, data.dueSoonTotal)
        assertEquals(Money(2500), data.laterTotal)
        assertTrue(data.upcoming.isEmpty())
        assertTrue(data.overdue.isEmpty())
    }

    @Test
    fun `with no sales everything is zero`() = runTest {
        val viewModel = viewModel()

        advanceUntilIdle()

        val data = (viewModel.loader.state.value as LoadState.Ready).data
        assertEquals(Money.ZERO, data.totalOpen)
        assertEquals(Money.ZERO, data.overdueTotal)
        assertTrue(data.overdue.isEmpty() && data.upcoming.isEmpty())
    }

    @Test
    fun `a first load without internet shows the offline message`() = runTest {
        repository.failNext = IOException("no route to host")
        val viewModel = viewModel()

        advanceUntilIdle()

        assertEquals(LoadState.Failed(text(R.string.error_offline), ErrorKind.OFFLINE), viewModel.loader.state.value)
    }

    @Test
    fun `a new sale elsewhere in the app updates the totals`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(Money.ZERO, (viewModel.loader.state.value as LoadState.Ready).data.totalOpen)

        repository.createPurchase(sale(ana.id, batom.id, 1, today))
        advanceUntilIdle()

        assertEquals(Money(2500), (viewModel.loader.state.value as LoadState.Ready).data.totalOpen)
    }

    @Test
    fun `pull to refresh asks the server and stops the spinner, even offline`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.refresh()
        assertTrue(viewModel.refreshing)
        advanceUntilIdle()
        assertFalse(viewModel.refreshing)
        assertEquals(1, repository.calls.count { it == "refresh" })

        repository.failNext = IOException("timeout")
        viewModel.refresh()
        advanceUntilIdle()
        assertFalse(viewModel.refreshing)
        // The offline banner tells the user; the data on screen stays.
        assertTrue(viewModel.loader.state.value is LoadState.Ready)
    }

    @Test
    fun `the bell counts unread reminders and clears when they are read`() = runTest {
        val reminder = DailyReminder(1, Money(2500), 0, Money.ZERO)
        inbox.add(today.minusDays(1), reminder)
        inbox.add(today, reminder)
        val viewModel = viewModel()

        viewModel.unreadNotices.test {
            assertEquals(2, awaitItem())
            inbox.markAllRead()
            assertEquals(0, awaitItem())
        }
    }

    @Test
    fun `shows the shop from the settings`() {
        val viewModel = viewModel()

        assertEquals("Loja da Ana", viewModel.settings.value.name)
        shop.value = ShopSettings(name = "Ana Cosméticos")
        assertEquals("Ana Cosméticos", viewModel.settings.value.name)
    }
}
