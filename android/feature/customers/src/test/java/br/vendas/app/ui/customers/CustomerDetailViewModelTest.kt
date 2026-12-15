package br.vendas.app.ui.customers

import app.cash.turbine.test
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.testing.FakeSalesRepository
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.TEST_TODAY
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import br.vendas.app.testing.fixedClock
import br.vendas.app.ui.common.ErrorKind
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.UserMessages
import br.vendas.app.ui.payments.PaidOff
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/**
 * The customer's page: her balance, sales and payments, and receiving a payment spread over all of
 * her open sales (with "Desfazer" and the paid-off celebration).
 */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class CustomerDetailViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val today = TEST_TODAY
    private val repository = FakeSalesRepository()
    private val messages = UserMessages()
    private val ana = repository.givenCustomer("Ana")
    private val bia = repository.givenCustomer("Bia")
    private val batom = repository.givenProduct("Batom", Money(2500))
    private val bolsa = repository.givenProduct("Bolsa", Money(10000))

    private fun viewModel(customerId: String = ana.id) = CustomerDetailViewModel(repository, messages, customerId, TestTexts, fixedClock())

    private fun sale(customerId: String, productId: String, installments: Int, purchaseDate: LocalDate) =
        NewPurchase(customerId, listOf(NewPurchaseItem(productId, 1)), installments, purchaseDate, firstDueDate = null, notes = null)

    private fun ready(viewModel: CustomerDetailViewModel) = (viewModel.loader.state.value as LoadState.Ready).data

    @Test
    fun `shows her balance, what she bought and paid, only hers`() = runTest {
        // A cash sale from 40 days ago, still unpaid, so it is late.
        repository.givenPurchase(sale(ana.id, batom.id, 1, today.minusDays(40)))
        // R$ 100,00 in two installments, the first due next month, R$ 30,00 already paid.
        repository.givenPurchase(sale(ana.id, bolsa.id, 2, today), paid = Money(3000))
        repository.givenPurchase(sale(bia.id, bolsa.id, 1, today))
        val viewModel = viewModel()

        advanceUntilIdle()

        val detail = ready(viewModel)
        assertEquals(ana, detail.customer)
        assertEquals(2, detail.purchases.size)
        assertEquals(Money(12500), detail.totalBought)
        assertEquals(Money(3000), detail.totalPaid)
        assertEquals(Money(9500), detail.balance.openAmount)
        assertEquals(Money(2500), detail.balance.overdueAmount)
        assertTrue(detail.balance.isOverdue)
        assertEquals(ana.id, detail.paymentContext.customerId)
        assertNull(detail.paymentContext.purchaseId)
        assertEquals(Money(9500), detail.paymentContext.openAmount)
    }

    @Test
    fun `a customer that no longer exists shows that she is gone`() = runTest {
        val viewModel = viewModel(customerId = "customer-removed")

        advanceUntilIdle()

        assertEquals(LoadState.Failed(text(R.string.error_not_found), ErrorKind.GONE), viewModel.loader.state.value)
    }

    @Test
    fun `a first load without internet shows the offline message`() = runTest {
        repository.failNext = IOException("no route to host")
        val viewModel = viewModel()

        advanceUntilIdle()

        assertEquals(LoadState.Failed(text(R.string.error_offline), ErrorKind.OFFLINE), viewModel.loader.state.value)
    }

    @Test
    fun `a payment shows it is done, closes the sheet after, and shows the message`() = runTest {
        repository.givenPurchase(sale(ana.id, bolsa.id, 2, today))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.openSheet()
        assertTrue(viewModel.sheetOpen)

        messages.messages.test {
            viewModel.registerPayment(Money(4000), today, notes = null)
            val message = awaitItem()
            advanceUntilIdle()

            assertEquals(text(R.string.pay_registered, Money(4000).format()), message.text)
            // The sheet stays open while its button says the payment is recorded.
            assertTrue(viewModel.sheetOpen)
            assertTrue(viewModel.paymentDone)
            assertFalse(viewModel.busy)
            viewModel.closeSheet()
            assertFalse(viewModel.sheetOpen)
            assertFalse(viewModel.paymentDone)
            assertNull(viewModel.paidOff)
            assertEquals(Money(6000), ready(viewModel).balance.openAmount)
            assertEquals(1, ready(viewModel).payments.size)
        }
    }

    @Test
    fun `a payment that pays off both of her sales celebrates them`() = runTest {
        repository.givenPurchase(sale(ana.id, batom.id, 1, today.minusDays(10)))
        repository.givenPurchase(sale(ana.id, bolsa.id, 2, today))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.openSheet()

        viewModel.registerPayment(Money(12500), today, notes = null)
        advanceUntilIdle()

        // The celebration waits for the sheet to close.
        assertNull(viewModel.paidOff)
        viewModel.closeSheet()
        assertEquals(PaidOff("Ana", 2, Money(12500)), viewModel.paidOff)
        assertEquals(Money.ZERO, ready(viewModel).balance.openAmount)
        viewModel.dismissPaidOff()
        assertNull(viewModel.paidOff)
    }

    @Test
    fun `ticking installments 1 and 3 under Por parcela pays exactly those`() = runTest {
        // R$ 100,00 in four installments of R$ 25,00, the first due next month.
        repository.givenPurchase(sale(ana.id, bolsa.id, 4, today))
        val viewModel = viewModel()
        advanceUntilIdle()
        val listed = ready(viewModel).paymentContext.installments
        assertEquals(listOf(1, 2, 3, 4), listed.map { it.number })
        assertEquals(listOf(4, 4, 4, 4), listed.map { it.count })
        assertNull(listed.first().purchaseDate)
        viewModel.openSheet()

        viewModel.registerPayment(Money(5000), today, notes = null, installmentIds = listOf(listed[0].id, listed[2].id))
        advanceUntilIdle()

        // With the usual split the second R$ 25,00 would be spread over 2, 3 and 4 instead.
        val left = ready(viewModel).paymentContext.installments
        assertEquals(listOf(2, 4), left.map { it.number })
        assertEquals(listOf(Money(2500), Money(2500)), left.map { it.remaining })
    }

    @Test
    fun `a payment that fails keeps the sheet open with the reason, and opening it again clears it`() = runTest {
        repository.givenPurchase(sale(ana.id, batom.id, 1, today))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.openSheet()

        repository.failNext = IOException("timeout")
        viewModel.registerPayment(Money(2500), today, notes = null)
        assertTrue(viewModel.busy)
        advanceUntilIdle()

        assertEquals(text(R.string.error_offline), viewModel.error)
        assertTrue(viewModel.sheetOpen)
        assertFalse(viewModel.paymentDone)
        assertFalse(viewModel.busy)

        viewModel.openSheet()
        assertNull(viewModel.error)
    }

    @Test
    fun `a payment larger than her balance says how much is open`() = runTest {
        repository.givenPurchase(sale(ana.id, batom.id, 1, today))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.openSheet()

        viewModel.registerPayment(Money(3000), today, notes = null)
        advanceUntilIdle()

        assertEquals(text(R.string.error_payment_exceeds_amount, Money(2500).format()), viewModel.error)
        assertTrue(viewModel.sheetOpen)
    }

    @Test
    fun `deleting a payment gives the money back and leaves the sheet as it was`() = runTest {
        repository.givenPurchase(sale(ana.id, batom.id, 1, today))
        repository.registerPayment(NewPayment(ana.id, Money(1000), today))
        val viewModel = viewModel()
        advanceUntilIdle()
        val payment = ready(viewModel).payments.single()

        viewModel.deletePayment(payment)
        advanceUntilIdle()

        assertTrue(ready(viewModel).payments.isEmpty())
        assertEquals(Money(2500), ready(viewModel).balance.openAmount)
        assertFalse(viewModel.sheetOpen)
        assertNull(viewModel.error)
    }
}
