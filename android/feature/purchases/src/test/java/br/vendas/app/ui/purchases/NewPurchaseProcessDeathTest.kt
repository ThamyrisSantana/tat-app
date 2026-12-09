package br.vendas.app.ui.purchases

import androidx.lifecycle.SavedStateHandle
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.testing.FakeSalesRepository
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.fixedClock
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
 * A sale being typed survives Android killing the app in the background.
 *
 * When that happens Android keeps only what the screen put in its `SavedStateHandle` (written to a
 * Bundle), and builds a new ViewModel with a handle holding those values. [keptAfterDeath] does
 * the same: it copies the saved values into a fresh handle and builds a new ViewModel over it, so
 * nothing that lived only in memory (Compose state, the old ViewModel) comes back.
 */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class NewPurchaseProcessDeathTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val repository = FakeSalesRepository()
    private val messages = UserMessages()
    private val batom = repository.givenProduct("Batom", Money(2500))
    private val perfume = repository.givenProduct("Perfume", Money(8990))

    private fun newSale(route: NewPurchaseRoute = NewPurchaseRoute(), handle: SavedStateHandle = SavedStateHandle()) =
        NewPurchaseViewModel(repository, messages, route, TestTexts, fixedClock(), handle)

    /** Only the values a Bundle would keep, in a new handle, read by a new ViewModel. */
    private fun keptAfterDeath(handle: SavedStateHandle) = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })

    private fun afterProcessDeath(handle: SavedStateHandle, route: NewPurchaseRoute = NewPurchaseRoute()) =
        newSale(route, keptAfterDeath(handle))

    @Test
    fun `a new sale comes back whole after the app is killed`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val handle = SavedStateHandle()
        val before = newSale(handle = handle)
        advanceUntilIdle()
        before.selectCustomer(repository.customerBalances().single { it.customerId == ana.id })
        before.add(batom)
        before.add(batom)
        before.add(perfume)
        before.purchaseDate = LocalDate.of(2026, 12, 5)
        before.onInstallments = true
        before.installmentCount = 3
        before.customFirstDueDate = LocalDate.of(2027, 1, 10)
        before.notes = "Entregar sexta"
        before.interestText = "2,5"

        // One String: always fits in the Bundle Android saves.
        assertTrue(handle.get<Any?>(SAVED_SALE_KEY) is String)

        val after = afterProcessDeath(handle)
        advanceUntilIdle()

        assertEquals(ana, after.customer)
        assertEquals(listOf(batom.id to 2, perfume.id to 1), after.cart.map { it.product.id to it.quantity })
        assertEquals("2,5", after.interestText)
        assertEquals(Money(13990), after.subtotal)
        assertEquals(Money(14340), after.total)
        assertEquals(LocalDate.of(2026, 12, 5), after.purchaseDate)
        assertTrue(after.onInstallments)
        assertEquals(3, after.installmentCount)
        assertEquals(LocalDate.of(2027, 1, 10), after.firstDueDate)
        assertEquals("Entregar sexta", after.notes)
        assertTrue(after.hasUnsavedChanges)
        assertEquals(listOf(batom, perfume), after.products)

        after.save()
        advanceUntilIdle()

        assertTrue(after.saved)
        val input = repository.lastPurchaseInput
        assertEquals(listOf(NewPurchaseItem(batom.id, 2), NewPurchaseItem(perfume.id, 1)), input?.items)
        assertEquals(3, input?.installmentCount)
        assertEquals(LocalDate.of(2027, 1, 10), input?.firstDueDate)
        assertEquals("Entregar sexta", input?.notes)
        assertEquals(250, input?.interestBasisPoints)
    }

    @Test
    fun `without saved state the screen opens empty, as before`() = runTest {
        val viewModel = newSale()
        advanceUntilIdle()

        assertNull(viewModel.customer)
        assertTrue(viewModel.cart.isEmpty())
        assertFalse(viewModel.hasUnsavedChanges)
    }

    @Test
    fun `a removed item stays removed after the app is killed`() = runTest {
        val handle = SavedStateHandle()
        val before = newSale(handle = handle)
        advanceUntilIdle()
        before.add(batom)
        before.add(perfume)
        before.changeQuantity(before.cart.first(), -1)

        val after = afterProcessDeath(handle)
        advanceUntilIdle()

        assertEquals(listOf(perfume.id), after.cart.map { it.product.id })
    }

    @Test
    fun `a sale opened from a customer keeps that customer`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val route = NewPurchaseRoute(customerId = ana.id)
        val handle = SavedStateHandle()
        val before = newSale(route, handle)
        advanceUntilIdle()
        before.add(perfume)

        val after = afterProcessDeath(handle, route)
        advanceUntilIdle()

        assertEquals(ana, after.customer)
        assertEquals(listOf(perfume.id), after.cart.map { it.product.id })
    }

    @Test
    fun `a load that fails after the app is killed keeps the sale for the next try`() = runTest {
        val handle = SavedStateHandle()
        val before = newSale(handle = handle)
        advanceUntilIdle()
        before.add(batom)
        before.notes = "Pagar no Pix"

        repository.failNext = IOException("timeout")
        val handleAfter = keptAfterDeath(handle)
        val after = newSale(handle = handleAfter)
        advanceUntilIdle()
        assertNotNull(after.loadFailure)

        // Killed again before the seller tries again: the sale is still saved.
        val afterTwice = afterProcessDeath(handleAfter)
        advanceUntilIdle()

        assertNull(afterTwice.loadFailure)
        assertEquals(listOf(batom.id), afterTwice.cart.map { it.product.id })
        assertEquals("Pagar no Pix", afterTwice.notes)
    }

    @Test
    fun `an edit comes back with the changes and still knows the original`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val sale = repository.givenPurchase(
            NewPurchase(ana.id, listOf(NewPurchaseItem(batom.id, 1)), installmentCount = 1, purchaseDate = LocalDate.of(2026, 11, 20), firstDueDate = null, notes = null),
        )
        val route = NewPurchaseRoute(purchaseId = sale.id)
        val handle = SavedStateHandle()
        val before = newSale(route, handle)
        advanceUntilIdle()
        before.add(batom)

        val after = afterProcessDeath(handle, route)
        advanceUntilIdle()

        assertEquals(2, after.cart.single().quantity)
        assertTrue(after.hasUnsavedChanges)

        after.changeQuantity(after.cart.single(), -1)
        assertFalse(after.hasUnsavedChanges)
    }

    @Test
    fun `an edit with payments takes back only the date and the note`() = runTest {
        val ana = repository.givenCustomer("Ana")
        val sale = repository.givenPurchase(
            NewPurchase(ana.id, listOf(NewPurchaseItem(batom.id, 4)), installmentCount = 2, purchaseDate = LocalDate.of(2026, 11, 20), firstDueDate = null, notes = null),
            paid = Money(5000),
        )
        val route = NewPurchaseRoute(purchaseId = sale.id)
        val handle = SavedStateHandle()
        val before = newSale(route, handle)
        advanceUntilIdle()
        before.notes = "Entregar sexta"

        val after = afterProcessDeath(handle, route)
        advanceUntilIdle()

        assertTrue(after.locked)
        assertEquals("Entregar sexta", after.notes)
        assertEquals(Money(10000), after.total)
        assertTrue(after.hasUnsavedChanges)
    }

    @Test
    fun `saved state that cannot be read is ignored`() = runTest {
        val handle = SavedStateHandle(mapOf(SAVED_SALE_KEY to "{not json"))
        val viewModel = newSale(handle = handle)
        advanceUntilIdle()

        assertNull(viewModel.loadFailure)
        assertTrue(viewModel.cart.isEmpty())
    }
}
