package br.vendas.app.ui.receipt

import br.vendas.app.core.ui.R
import br.vendas.app.data.ShopSettings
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
import br.vendas.app.ui.common.formatShort
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The receipt: the sale with its customer, under the shop's name. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class ReceiptViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val repository = FakeSalesRepository()
    private val shop = MutableStateFlow(ShopSettings(name = "Loja da Ana", phone = "+5521999998888"))
    private val ana = repository.givenCustomer("Ana")
    private val batom = repository.givenProduct("Batom", Money(2500))

    private fun viewModel(purchaseId: String, charge: Boolean = false) = ReceiptViewModel(repository, shop, purchaseId, TestTexts, charge)

    @Test
    fun `loads the sale with its customer and the shop`() = runTest {
        val sale = repository.givenPurchase(NewPurchase(ana.id, listOf(NewPurchaseItem(batom.id, 2)), 1, TEST_TODAY, null, null))
        val viewModel = viewModel(sale.id)

        advanceUntilIdle()

        assertEquals(LoadState.Ready(ReceiptData(sale, ana)), viewModel.loader.state.value)
        assertEquals("Loja da Ana", viewModel.settings.value.name)
    }

    @Test
    fun `a sale deleted meanwhile shows that it is gone`() = runTest {
        val viewModel = viewModel("purchase-deleted")

        advanceUntilIdle()

        assertEquals(LoadState.Failed(text(R.string.error_not_found), ErrorKind.GONE), viewModel.loader.state.value)
    }

    @Test
    fun `the receipt goes with a thank-you to the customer's first name`() {
        val sale = repository.givenPurchase(NewPurchase(ana.id, listOf(NewPurchaseItem(batom.id, 1)), 1, TEST_TODAY, null, null))
        val customer = ana.copy(name = "Ana Maria")

        val caption = viewModel(sale.id).caption(ReceiptData(sale, customer), TEST_TODAY)

        assertEquals(text(R.string.receipt_caption, "Ana", TEST_TODAY.formatShort()), caption)
    }

    @Test
    fun `charging lists what is still open, late ones first, with the open total`() {
        val bought = TEST_TODAY.minusMonths(2)
        // Three installments of R$ 25,00: the first paid, the second late, the third still to come.
        val sale = repository.givenPurchase(
            NewPurchase(ana.id, listOf(NewPurchaseItem(batom.id, 3)), 3, bought, TEST_TODAY.minusDays(40), null),
            paid = Money(2500),
        )
        val (_, late, next) = sale.installments.sortedBy { it.number }

        val caption = viewModel(sale.id, charge = true).caption(ReceiptData(sale, ana), TEST_TODAY)

        val lines = listOf(
            text(R.string.charge_line_overdue, 2, 3, late.remaining.format(), late.dueDate.formatShort()),
            text(R.string.charge_line, 3, 3, next.remaining.format(), next.dueDate.formatShort()),
        ).joinToString("\n")
        assertEquals(text(R.string.charge_caption, "Ana", bought.formatShort(), lines, Money(5000).format()), caption)
    }
}
