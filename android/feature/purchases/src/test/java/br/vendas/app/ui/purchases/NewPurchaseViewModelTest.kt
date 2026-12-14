package br.vendas.app.ui.purchases

import app.cash.turbine.test
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.testing.FakeSalesRepository
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import br.vendas.app.testing.fixedClock
import br.vendas.app.ui.common.ErrorKind
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.UserMessages
import br.vendas.app.ui.navigation.NewPurchaseRoute
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.time.LocalDate

/**
 * The new-sale screen: loading what it needs, saving, the "Venda registrada · Desfazer" message
 * and what undo does, failures, and editing a sale that already has payments.
 */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class NewPurchaseViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val repository = FakeSalesRepository()
    private val messages = UserMessages()
    private val batom = repository.givenProduct("Batom", Money(2500))

    private fun newSale(route: NewPurchaseRoute = NewPurchaseRoute()) = NewPurchaseViewModel(repository, messages, route, TestTexts, fixedClock())

    @Test
    fun `a sale from the home screen loads the customers by name and the products`() = runTest {
        repository.givenCustomer("bia")
        repository.givenCustomer("Ana")
        val viewModel = newSale()
        assertTrue(viewModel.loading)

        advanceUntilIdle()

        assertFalse(viewModel.loading)
        assertNull(viewModel.loadFailure)
        assertEquals(listOf("Ana", "bia"), viewModel.customers.map { it.name })
        assertEquals(listOf(batom), viewModel.products)
        assertTrue(viewModel.canChangeCustomer)
    }

    @Test
    fun `a removed customer who still owes is not offered for a new sale`() = runTest {
        repository.givenCustomer("Ana")
        val removed = repository.givenCustomer("Bia")
        repository.givenPurchase(NewPurchase(removed.id, listOf(NewPurchaseItem(batom.id, 1)), 1, LocalDate.of(2026, 11, 1), null, null))
        repository.deactivateCustomer(removed.id)
        val viewModel = newSale()

        advanceUntilIdle()

        assertEquals(listOf("Ana"), viewModel.customers.map { it.name })
    }

    @Test
    fun `a load without internet shows the error and loading again works`() = runTest {
        repository.failNext = IOException("timeout")
        val viewModel = newSale()
        advanceUntilIdle()

        assertEquals(LoadState.Failed(text(R.string.error_offline), ErrorKind.OFFLINE), viewModel.loadFailure)
        assertTrue(viewModel.products.isEmpty())

        viewModel.load()
        advanceUntilIdle()

        assertNull(viewModel.loadFailure)
        assertEquals(listOf(batom), viewModel.products)
    }

    @Test
    fun `saving shows the message with undo, and undo cancels the sale`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val viewModel = newSale(NewPurchaseRoute(customerId = ana.id))
        advanceUntilIdle()
        viewModel.add(batom)
        viewModel.add(batom)

        messages.messages.test {
            viewModel.save()
            val message = awaitItem()
            advanceUntilIdle()

            assertEquals(text(R.string.sale_recorded, Money(5000).format()), message.text)
            assertTrue(viewModel.saved)
            assertFalse(viewModel.hasUnsavedChanges)
            val sale = repository.data.purchases.single()
            assertEquals(listOf(NewPurchaseItem(batom.id, 2)), repository.lastPurchaseInput?.items)
            assertFalse(sale.isCanceled)

            // The app runs this when the seller taps "Desfazer" (RootViewModel.undo).
            assertNotNull(message.undo)
            message.undo?.invoke()

            assertTrue(repository.data.purchase(sale.id).isCanceled)
            assertEquals(text(R.string.sale_canceled), message.undoneText)
        }
    }

    @Test
    fun `a save that fails keeps the sale on screen with the error and shows no message`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val viewModel = newSale(NewPurchaseRoute(customerId = ana.id))
        advanceUntilIdle()
        viewModel.add(batom)

        messages.messages.test {
            repository.failNext = IOException("connection reset")
            viewModel.save()
            advanceUntilIdle()

            expectNoEvents()
        }
        assertEquals(text(R.string.error_offline), viewModel.saveError)
        assertFalse(viewModel.saved)
        assertFalse(viewModel.saving)
        assertTrue(viewModel.hasUnsavedChanges)
        assertTrue(repository.data.purchases.isEmpty())
    }

    @Test
    fun `interest on installments goes into the total, the plan and the saved sale`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val viewModel = newSale(NewPurchaseRoute(customerId = ana.id))
        advanceUntilIdle()
        repeat(12) { viewModel.add(batom) } // R$ 300,00
        viewModel.onInstallments = true
        viewModel.installmentCount = 3
        viewModel.interestText = "10"

        assertEquals(Money(3000), viewModel.interest)
        assertEquals(Money(33000), viewModel.total)
        assertEquals(listOf(Money(11000), Money(11000), Money(11000)), viewModel.plan.map { it.amount })

        viewModel.save()
        advanceUntilIdle()

        assertEquals(1000, repository.lastPurchaseInput?.interestBasisPoints)
        val sale = repository.data.purchases.single()
        assertEquals(Money(33000), sale.total)
        assertEquals(Money(3000), sale.interest)
    }

    @Test
    fun `interest that does not read blocks saving, and a cash sale has none`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val viewModel = newSale(NewPurchaseRoute(customerId = ana.id))
        advanceUntilIdle()
        viewModel.add(batom)
        viewModel.onInstallments = true
        viewModel.interestText = "150"

        viewModel.save()
        advanceUntilIdle()

        assertEquals(text(R.string.sale_interest_invalid), viewModel.saveError)
        assertTrue(repository.data.purchases.isEmpty())

        viewModel.onInstallments = false
        assertEquals(Money.ZERO, viewModel.interest)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(0, repository.lastPurchaseInput?.interestBasisPoints)
        assertEquals(Money(2500), repository.data.purchases.single().total)
    }

    @Test
    fun `saving without a customer asks for one and calls nothing`() = runTest {
        val viewModel = newSale()
        advanceUntilIdle()
        viewModel.add(batom)
        repository.calls.clear()

        viewModel.save()
        advanceUntilIdle()

        assertEquals(text(R.string.sale_choose_customer), viewModel.saveError)
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun `a sale with payments opens locked and saving changes only the date and note`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val date = LocalDate.of(2026, 11, 20)
        val sale = repository.givenPurchase(
            NewPurchase(ana.id, listOf(NewPurchaseItem(batom.id, 4)), installmentCount = 2, purchaseDate = date, firstDueDate = null, notes = null),
            paid = Money(5000),
        )
        val viewModel = newSale(NewPurchaseRoute(purchaseId = sale.id))
        advanceUntilIdle()

        assertTrue(viewModel.locked)
        assertFalse(viewModel.canChangeCustomer)
        assertEquals(Money(10000), viewModel.total)
        assertFalse(viewModel.hasUnsavedChanges)

        viewModel.notes = "Entregar sexta"
        assertTrue(viewModel.hasUnsavedChanges)

        messages.messages.test {
            viewModel.save()
            assertEquals(text(R.string.sale_updated), awaitItem().text)
        }
        advanceUntilIdle()

        assertTrue("updatePurchaseDetails" in repository.calls)
        assertFalse("updatePurchase" in repository.calls)
        assertEquals("Entregar sexta", repository.data.purchase(sale.id).notes)
        assertTrue(viewModel.saved)
    }
}
