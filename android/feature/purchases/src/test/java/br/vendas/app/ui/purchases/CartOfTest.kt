package br.vendas.app.ui.purchases

import br.vendas.app.domain.Money
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseItem
import br.vendas.app.domain.PurchaseSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

class CartOfTest {

    private fun item(productId: String, name: String, quantity: Int, price: Long) =
        PurchaseItem("i-$productId-$quantity", productId, name, quantity, Money(price), Money(price * quantity))

    private fun purchase(vararg items: PurchaseItem) = Purchase(
        id = "p1",
        customerId = "c1",
        purchaseDate = LocalDate.of(2026, 12, 3),
        paymentType = PaymentType.CASH,
        installmentCount = 1,
        total = Money(items.sumOf { it.subtotal.cents }),
        source = PurchaseSource.APP,
        canceledAt = null,
        notes = null,
        items = items.toList(),
        installments = emptyList(),
    )

    @Test
    fun `items keep the price they were sold for`() {
        val products = listOf(Product("a", "Hidratante", Money(19990), active = true))
        val cart = cartOf(purchase(item("a", "Hidratante", 2, 16990)), products)
        assertEquals(1, cart.size)
        assertEquals(Money(16990), cart[0].unitPrice)
        assertEquals(Money(33980), cart[0].subtotal)
    }

    @Test
    fun `a product that is gone is rebuilt from the item`() {
        val cart = cartOf(purchase(item("x", "Brinco", 1, 17992)), products = emptyList())
        assertEquals("Brinco", cart[0].product.name)
        assertFalse(cart[0].product.active)
        assertEquals(Money(17992), cart[0].subtotal)
    }

    @Test
    fun `the same product twice becomes one row`() {
        val cart = cartOf(purchase(item("a", "Calcinha", 2, 1890), item("a", "Calcinha", 3, 1890)), products = emptyList())
        assertEquals(1, cart.size)
        assertEquals(5, cart[0].quantity)
    }
}
