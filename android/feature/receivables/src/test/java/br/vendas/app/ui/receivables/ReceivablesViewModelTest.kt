package br.vendas.app.ui.receivables

import br.vendas.app.core.ui.R
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.domain.sum
import br.vendas.app.testing.FakeSalesRepository
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.TEST_TODAY
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import br.vendas.app.testing.fixedClock
import br.vendas.app.ui.common.ErrorKind
import br.vendas.app.ui.common.LoadState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.YearMonth

/** "A receber": what is late, and each coming month with its installments. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class ReceivablesViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val today = TEST_TODAY
    private val repository = FakeSalesRepository()
    private val ana = repository.givenCustomer("Ana")
    private val bia = repository.givenCustomer("Bia")
    private val batom = repository.givenProduct("Batom", Money(2500))
    private val bolsa = repository.givenProduct("Bolsa", Money(10000))

    private fun viewModel() = ReceivablesViewModel(repository, TestTexts, fixedClock())

    @Test
    fun `splits what is open into late installments and the coming months`() = runTest {
        // Two installments of R$ 50,00: the first five days late, the second a month later.
        repository.givenPurchase(
            NewPurchase(ana.id, listOf(NewPurchaseItem(bolsa.id, 1)), 2, today.minusDays(35), today.minusDays(5), null),
        )
        // Cash, due today.
        repository.givenPurchase(NewPurchase(bia.id, listOf(NewPurchaseItem(batom.id, 1)), 1, today, null, null))
        // Cancelled sales are left out.
        val canceled = repository.givenPurchase(NewPurchase(bia.id, listOf(NewPurchaseItem(bolsa.id, 1)), 1, today, null, null))
        repository.cancelPurchase(canceled.id)
        val viewModel = viewModel()

        advanceUntilIdle()

        val data = (viewModel.loader.state.value as LoadState.Ready).data
        assertEquals(Money(12500), data.summary.totalOpen)
        assertEquals(Money(5000), data.summary.overdue)
        assertEquals(1, data.summary.overdueCount)
        assertEquals(listOf(today.minusDays(5)), data.overdue.map { it.installment.dueDate })
        assertEquals("Ana", data.overdue.single().customerName)

        // The months start with this one, and each lists exactly the installments it sums.
        assertEquals(YearMonth.from(today), data.months.first().first.month)
        data.months.forEach { (month, installments) ->
            assertEquals(month.amount, installments.map { it.installment.remaining }.sum())
            assertEquals(month.installmentCount, installments.size)
            assertTrue(installments.all { YearMonth.from(it.installment.dueDate) == month.month })
        }
        assertEquals(2, data.months.sumOf { it.second.size })
    }

    @Test
    fun `with nothing open there is nothing late and no months`() = runTest {
        val viewModel = viewModel()

        advanceUntilIdle()

        val data = (viewModel.loader.state.value as LoadState.Ready).data
        assertEquals(Money.ZERO, data.summary.totalOpen)
        assertTrue(data.overdue.isEmpty())
        assertTrue(data.months.isEmpty())
    }

    @Test
    fun `a first load without internet shows the offline message`() = runTest {
        repository.failNext = IOException("no route to host")
        val viewModel = viewModel()

        advanceUntilIdle()

        assertEquals(LoadState.Failed(text(R.string.error_offline), ErrorKind.OFFLINE), viewModel.loader.state.value)
    }
}
