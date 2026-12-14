package br.vendas.app.ui.purchases

import app.cash.turbine.test
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.domain.Purchase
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
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/**
 * The sale's detail screen: loading it, paying from it (with "Desfazer" and the paid-off
 * celebration), cancelling and deleting it, and what the seller sees when one of those fails.
 */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class PurchaseDetailViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val today = TEST_TODAY
    private val repository = FakeSalesRepository()
    private val messages = UserMessages()
    private val ana = repository.givenCustomer("Ana")
    private val bolsa = repository.givenProduct("Bolsa", Money(10000))

    /** R$ 100,00 in two installments of R$ 50,00, the first due in ten days. */
    private val sale: Purchase = repository.givenPurchase(
        NewPurchase(ana.id, listOf(NewPurchaseItem(bolsa.id, 1)), 2, today, today.plusDays(10), notes = null),
    )

    private fun viewModel(purchaseId: String = sale.id) = PurchaseDetailViewModel(repository, messages, purchaseId, TestTexts, fixedClock())

    private fun TestScope.loaded(): Pair<PurchaseDetailViewModel, PurchaseDetail> {
        val viewModel = viewModel()
        advanceUntilIdle()
        return viewModel to (viewModel.loader.state.value as LoadState.Ready).data
    }

    @Test
    fun `loads the sale with its customer and no payments yet`() = runTest {
        val (_, detail) = loaded()

        assertEquals(sale.id, detail.purchase.id)
        assertEquals(ana, detail.customer)
        assertTrue(detail.payments.isEmpty())
        assertEquals(Money(10000), detail.purchase.openAmount)
    }

    @Test
    fun `a sale that no longer exists shows that it is gone`() = runTest {
        val viewModel = viewModel(purchaseId = "purchase-deleted")
        advanceUntilIdle()

        assertEquals(LoadState.Failed(text(R.string.error_not_found), ErrorKind.GONE), viewModel.loader.state.value)
    }

    @Test
    fun `paying an installment opens the sheet for that sale and installment, and closing it clears it`() = runTest {
        val (viewModel, detail) = loaded()
        val second = detail.purchase.installments[1]

        viewModel.openPayment(detail, second)

        val context = viewModel.paymentContext
        assertNotNull(context)
        assertEquals(ana.id, context?.customerId)
        assertEquals(sale.id, context?.purchaseId)
        assertEquals(second.id, context?.installmentId)
        assertEquals(Money(10000), context?.openAmount)

        viewModel.closePayment()
        assertNull(viewModel.paymentContext)
    }

    @Test
    fun `a payment shows it is done, closes the sheet after, shows the message with undo, and undo takes it back`() = runTest {
        val (viewModel, detail) = loaded()
        viewModel.openPayment(detail, detail.purchase.installments.first())

        messages.messages.test {
            viewModel.registerPayment(Money(5000), today, notes = null)
            val message = awaitItem()
            advanceUntilIdle()

            assertEquals(text(R.string.pay_registered, Money(5000).format()), message.text)
            // The sheet stays open while its button says the payment is recorded.
            assertNotNull(viewModel.paymentContext)
            assertTrue(viewModel.paymentDone)
            viewModel.closePayment()
            assertNull(viewModel.paymentContext)
            assertFalse(viewModel.paymentDone)
            assertFalse(viewModel.busy)
            assertNull(viewModel.error)
            // Half paid: nothing to celebrate yet.
            assertNull(viewModel.paidOff)
            val reloaded = (viewModel.loader.state.value as LoadState.Ready).data
            assertEquals(Money(5000), reloaded.purchase.openAmount)
            assertEquals(1, reloaded.payments.size)

            // The app runs this when the seller taps "Desfazer".
            message.undo?.invoke()
            advanceUntilIdle()

            assertEquals(text(R.string.pay_undone), message.undoneText)
            assertTrue(repository.data.payments.isEmpty())
            assertEquals(Money(10000), repository.data.purchase(sale.id).openAmount)
        }
    }

    @Test
    fun `a payment that settles the sale celebrates it until dismissed`() = runTest {
        val (viewModel, detail) = loaded()
        viewModel.openPayment(detail, installment = null)

        viewModel.registerPayment(Money(10000), today, notes = "Pagou tudo")
        advanceUntilIdle()

        // The celebration waits for the sheet to close.
        assertNull(viewModel.paidOff)
        viewModel.closePayment()
        assertEquals(PaidOff("Ana", 1, Money(10000)), viewModel.paidOff)
        viewModel.dismissPaidOff()
        assertNull(viewModel.paidOff)
    }

    @Test
    fun `a payment without internet keeps the sheet open with the error`() = runTest {
        val (viewModel, detail) = loaded()
        viewModel.openPayment(detail, installment = null)

        repository.failNext = IOException("timeout")
        viewModel.registerPayment(Money(5000), today, notes = null)
        assertTrue(viewModel.busy)
        advanceUntilIdle()

        assertEquals(text(R.string.error_offline), viewModel.error)
        assertNotNull(viewModel.paymentContext)
        assertFalse(viewModel.busy)
        assertTrue(repository.data.payments.isEmpty())
    }

    @Test
    fun `a payment larger than what is open says how much is open`() = runTest {
        val (viewModel, detail) = loaded()
        viewModel.openPayment(detail, installment = null)

        viewModel.registerPayment(Money(15000), today, notes = null)
        advanceUntilIdle()

        assertEquals(text(R.string.error_payment_exceeds_amount, Money(10000).format()), viewModel.error)
        assertNotNull(viewModel.paymentContext)
    }

    @Test
    fun `nothing is paid when the sheet is not open`() = runTest {
        val (viewModel, _) = loaded()

        viewModel.registerPayment(Money(5000), today, notes = null)
        advanceUntilIdle()

        assertFalse("registerPayment" in repository.calls)
    }

    @Test
    fun `opening the sheet again clears the last error`() = runTest {
        val (viewModel, detail) = loaded()
        viewModel.openPayment(detail, installment = null)
        repository.failNext = IOException("timeout")
        viewModel.registerPayment(Money(5000), today, notes = null)
        advanceUntilIdle()
        assertNotNull(viewModel.error)

        viewModel.openPayment(detail, installment = null)

        assertNull(viewModel.error)
    }

    @Test
    fun `deleting a payment from the list gives the money back to the sale`() = runTest {
        val (viewModel, detail) = loaded()
        viewModel.openPayment(detail, installment = null)
        viewModel.registerPayment(Money(5000), today, notes = null)
        advanceUntilIdle()
        val payment = (viewModel.loader.state.value as LoadState.Ready).data.payments.single()

        viewModel.deletePayment(payment)
        advanceUntilIdle()

        val reloaded = (viewModel.loader.state.value as LoadState.Ready).data
        assertTrue(reloaded.payments.isEmpty())
        assertEquals(Money(10000), reloaded.purchase.openAmount)
    }

    @Test
    fun `cancelling a sale without payments marks it cancelled`() = runTest {
        val (viewModel, detail) = loaded()

        viewModel.cancel(detail.purchase)
        advanceUntilIdle()

        assertTrue((viewModel.loader.state.value as LoadState.Ready).data.purchase.isCanceled)
        assertNull(viewModel.error)
    }

    @Test
    fun `a sale with payments cannot be cancelled and says why`() = runTest {
        val (viewModel, detail) = loaded()
        viewModel.openPayment(detail, installment = null)
        viewModel.registerPayment(Money(5000), today, notes = null)
        advanceUntilIdle()

        viewModel.cancel(detail.purchase)
        advanceUntilIdle()

        assertEquals(text(R.string.error_purchase_has_payments), viewModel.error)
        assertFalse(repository.data.purchase(sale.id).isCanceled)
    }

    @Test
    fun `deleting a sale shows the message and closes the screen`() = runTest {
        val (viewModel, detail) = loaded()

        messages.messages.test {
            viewModel.delete(detail.purchase)
            assertTrue(viewModel.deleting)

            assertEquals(text(R.string.sale_deleted), awaitItem().text)
        }
        advanceUntilIdle()
        assertTrue(viewModel.deleted)
        assertTrue(repository.data.purchases.isEmpty())
    }

    @Test
    fun `a delete that fails keeps the screen open with the reason, until dismissed`() = runTest {
        val (viewModel, detail) = loaded()

        repository.failNext = IOException("no route to host")
        viewModel.delete(detail.purchase)
        advanceUntilIdle()

        assertEquals(text(R.string.error_offline), viewModel.deleteError)
        assertFalse(viewModel.deleting)
        assertFalse(viewModel.deleted)
        assertEquals(1, repository.data.purchases.size)

        viewModel.clearDeleteError()
        assertNull(viewModel.deleteError)
    }
}
