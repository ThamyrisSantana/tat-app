package br.vendas.app.ui.products

import app.cash.turbine.test
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.domain.Product
import br.vendas.app.testing.FakeSalesRepository
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import br.vendas.app.ui.common.ErrorKind
import br.vendas.app.ui.common.LoadState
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

/** The products screen: its list (an AutoLoader) and the dialog that creates or edits a product. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class ProductListViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val repository = FakeSalesRepository()

    @Test
    fun `shows loading, then every product including the inactive ones, marking those already sold`() = runTest {
        val bolsa = repository.givenProduct("Bolsa", Money(8990))
        val antigo = repository.givenProduct("Perfume antigo", Money(5000), active = false)
        sell(antigo)
        val viewModel = ProductListViewModel(repository, TestTexts)

        viewModel.loader.state.test {
            assertEquals(LoadState.Loading, awaitItem())
            assertEquals(LoadState.Ready(listOf(ProductRow(bolsa, inSales = false), ProductRow(antigo, inSales = true))), awaitItem())
        }
    }

    @Test
    fun `a load without internet shows the offline message and retry loads again`() = runTest {
        repository.givenProduct("Bolsa", Money(8990))
        repository.failNext = IOException("no route to host")
        val viewModel = ProductListViewModel(repository, TestTexts)

        viewModel.loader.state.test {
            assertEquals(LoadState.Loading, awaitItem())
            assertEquals(LoadState.Failed(text(R.string.error_offline), ErrorKind.OFFLINE), awaitItem())

            viewModel.loader.retry()

            assertEquals(LoadState.Loading, awaitItem())
            assertTrue(awaitItem() is LoadState.Ready)
        }
    }

    @Test
    fun `saving a new product closes the dialog and the list reloads with it`() = runTest {
        val viewModel = ProductListViewModel(repository, TestTexts)
        viewModel.loader.state.test {
            assertEquals(LoadState.Loading, awaitItem())
            assertEquals(LoadState.Ready(emptyList<Any>()), awaitItem())

            viewModel.startNew()
            viewModel.save("Batom", Money(2500), active = true)
            assertTrue(viewModel.saving)

            val reloaded = awaitItem() as LoadState.Ready
            assertEquals(listOf("Batom"), reloaded.data.map { it.product.name })
        }
        assertNull(viewModel.draft)
        assertFalse(viewModel.saving)
        assertNull(viewModel.error)
    }

    @Test
    fun `a repeated name keeps the dialog open with the error`() = runTest {
        repository.givenProduct("Batom", Money(2500))
        val viewModel = ProductListViewModel(repository, TestTexts)

        viewModel.startNew()
        viewModel.save("batom", Money(3000), active = true)
        advanceUntilIdle()

        assertEquals(text(R.string.error_duplicate_product), viewModel.error)
        assertNotNull(viewModel.draft)
        assertFalse(viewModel.saving)
        assertEquals(1, repository.data.products.size)
    }

    @Test
    fun `deleting a product never sold removes it and closes both dialogs`() = runTest {
        val bloco = repository.givenProduct("Bloco de notas", Money(2500))
        val viewModel = ProductListViewModel(repository, TestTexts)

        viewModel.edit(ProductRow(bloco, inSales = false))
        assertFalse(viewModel.draft!!.inSales)
        viewModel.askDelete()
        assertTrue(viewModel.confirmingDelete)
        viewModel.delete()
        advanceUntilIdle()

        assertTrue(repository.data.products.isEmpty())
        assertFalse(viewModel.confirmingDelete)
        assertNull(viewModel.draft)
        assertNull(viewModel.error)
    }

    @Test
    fun `a product already in a sale opens with its delete button off, and asking to delete does nothing`() = runTest {
        val bloco = repository.givenProduct("Bloco de notas", Money(2500))
        sell(bloco)
        val viewModel = ProductListViewModel(repository, TestTexts)

        viewModel.edit(ProductRow(bloco, inSales = true))
        assertTrue(viewModel.draft!!.inSales)
        viewModel.askDelete()

        assertFalse(viewModel.confirmingDelete)
        assertFalse("deleteProduct" in repository.calls)
    }

    @Test
    fun `a product sold on another phone since the list loaded is kept, with the reason in the confirmation`() = runTest {
        val bloco = repository.givenProduct("Bloco de notas", Money(2500))
        val viewModel = ProductListViewModel(repository, TestTexts)

        viewModel.edit(ProductRow(bloco, inSales = false))
        viewModel.askDelete()
        sell(bloco)
        viewModel.delete()
        advanceUntilIdle()

        assertEquals(listOf(bloco), repository.data.products)
        assertEquals(text(R.string.error_product_in_use), viewModel.error)
        assertTrue(viewModel.confirmingDelete)
        assertNotNull(viewModel.draft)
        assertFalse(viewModel.saving)
    }

    private fun sell(product: Product) {
        val ana = repository.givenCustomer("Ana")
        repository.givenPurchase(
            NewPurchase(ana.id, listOf(NewPurchaseItem(product.id, 1)), 1, LocalDate.of(2026, 12, 1), firstDueDate = null, notes = null),
        )
    }
}
