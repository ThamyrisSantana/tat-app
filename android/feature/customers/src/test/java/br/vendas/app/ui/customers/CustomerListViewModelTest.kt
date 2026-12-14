package br.vendas.app.ui.customers

import br.vendas.app.core.ui.R
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.testing.FakeSalesRepository
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.TEST_TODAY
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import br.vendas.app.ui.common.ErrorKind
import br.vendas.app.ui.common.LoadState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** The customers list: its balances, the filter it opens with, the filters, and pull to refresh. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class CustomerListViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val today = TEST_TODAY
    private val repository = FakeSalesRepository()
    private val batom = repository.givenProduct("Batom", Money(2500))

    private fun viewModel(overdueOnly: Boolean = false) = CustomerListViewModel(repository, overdueOnly, TestTexts)

    private fun cashSale(customerId: String, daysAgo: Long, paid: Money = Money.ZERO) = repository.givenPurchase(
        NewPurchase(customerId, listOf(NewPurchaseItem(batom.id, 1)), 1, today.minusDays(daysAgo), null, null),
        paid = paid,
    )

    @Test
    fun `opens with every customer, or only the late ones from the home screen`() {
        assertEquals(CustomerFilter.ALL, viewModel().initialFilter)
        assertEquals(CustomerFilter.OVERDUE, viewModel(overdueOnly = true).initialFilter)
    }

    @Test
    fun `lists each customer with what she owes, and the filters split them`() = runTest {
        val late = repository.givenCustomer("Ana")
        val onTime = repository.givenCustomer("Bia")
        val settled = repository.givenCustomer("Cris")
        cashSale(late.id, daysAgo = 5)
        repository.givenPurchase(
            NewPurchase(onTime.id, listOf(NewPurchaseItem(batom.id, 1)), 2, today, null, null),
        )
        cashSale(settled.id, daysAgo = 5, paid = Money(2500))
        val viewModel = viewModel()

        advanceUntilIdle()

        val balances = (viewModel.loader.state.value as LoadState.Ready).data
        assertEquals(setOf("Ana", "Bia", "Cris"), balances.map { it.name }.toSet())
        fun named(filter: CustomerFilter) = balances.filter(filter::accepts).map { it.name }.toSet()
        assertEquals(setOf("Ana", "Bia", "Cris"), named(CustomerFilter.ALL))
        assertEquals(setOf("Ana"), named(CustomerFilter.OVERDUE))
        assertEquals(setOf("Bia"), named(CustomerFilter.ON_TIME))
        assertEquals(setOf("Cris"), named(CustomerFilter.SETTLED))
    }

    @Test
    fun `a removed customer who is late stays in the overdue list until paid off`() = runTest {
        val late = repository.givenCustomer("Ana")
        val settled = repository.givenCustomer("Bia")
        cashSale(late.id, daysAgo = 1)
        cashSale(settled.id, daysAgo = 5, paid = Money(2500))
        repository.deactivateCustomer(late.id)
        repository.deactivateCustomer(settled.id)
        val viewModel = viewModel(overdueOnly = true)

        advanceUntilIdle()

        val balances = (viewModel.loader.state.value as LoadState.Ready).data
        assertEquals(listOf("Ana"), balances.map { it.name })
        val ana = balances.single()
        assertTrue(ana.removed)
        assertTrue(CustomerFilter.OVERDUE.accepts(ana))
        assertEquals(Money(2500), ana.overdueAmount)
    }

    @Test
    fun `a first load without internet shows the offline message`() = runTest {
        repository.failNext = IOException("no route to host")
        val viewModel = viewModel()

        advanceUntilIdle()

        assertEquals(LoadState.Failed(text(R.string.error_offline), ErrorKind.OFFLINE), viewModel.loader.state.value)
    }

    @Test
    fun `pull to refresh asks the server and stops the spinner, even offline`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.refresh()
        assertTrue(viewModel.refreshing)
        advanceUntilIdle()
        assertFalse(viewModel.refreshing)

        repository.failNext = IOException("timeout")
        viewModel.refresh()
        advanceUntilIdle()
        assertFalse(viewModel.refreshing)
        assertEquals(2, repository.calls.count { it == "refresh" })
        assertTrue(viewModel.loader.state.value is LoadState.Ready)
    }
}
