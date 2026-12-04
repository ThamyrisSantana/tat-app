package br.vendas.app.data

import br.vendas.app.domain.Customer
import br.vendas.app.domain.Installment
import br.vendas.app.domain.Money
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseItem
import br.vendas.app.domain.PurchaseSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDate

class SyncChangesTest {

    private val day = LocalDate.of(2026, 12, 1)

    private fun customer(id: String, name: String = id) = CustomerRecord(Customer(id, name, "+5527999990000", null), active = true)

    private fun purchase(id: String, paid: Long = 0, productName: String = "Bloco") = Purchase(
        id = id,
        customerId = "ana",
        purchaseDate = day,
        paymentType = PaymentType.INSTALLMENTS,
        installmentCount = 1,
        total = Money(1000),
        source = PurchaseSource.APP,
        canceledAt = null,
        notes = null,
        items = listOf(PurchaseItem("$id-i", "bloco", productName, 1, Money(1000), Money(1000))),
        installments = listOf(Installment("$id-1", id, 1, Money(1000), day.plusMonths(1), null, Money(paid))),
    )

    private fun payment(id: String) = Payment(id, "ana", Money(500), day, null, emptyList())

    private val base = SalesSnapshot(
        customers = listOf(customer("ana"), customer("bia")),
        products = listOf(Product("bloco", "Bloco", Money(1000), true)),
        purchases = listOf(purchase("p1"), purchase("p2")),
        payments = listOf(payment("pay1")),
    )

    @Test
    fun `no changes keeps the same copy`() {
        val merged = base.withChanges(SyncChanges())
        assertEquals(base, merged)
        assertSame(base.purchases, merged.purchases)
    }

    @Test
    fun `a changed row replaces the old one in place`() {
        val merged = base.withChanges(SyncChanges(purchases = listOf(purchase("p1", paid = 500))))
        assertEquals(listOf("p1", "p2"), merged.purchases.map { it.id })
        assertEquals(Money(500), merged.purchase("p1").paidAmount)
    }

    @Test
    fun `new rows go at the end in the order they came`() {
        val merged = base.withChanges(SyncChanges(purchases = listOf(purchase("p3"), purchase("p4")), customers = listOf(customer("cris"))))
        assertEquals(listOf("p1", "p2", "p3", "p4"), merged.purchases.map { it.id })
        assertEquals(listOf("ana", "bia", "cris"), merged.customers.map { it.customer.id })
    }

    @Test
    fun `deleted rows go away, even when they also came as changed`() {
        val merged = base.withChanges(
            SyncChanges(
                purchases = listOf(purchase("p2", paid = 100), purchase("p9")),
                payments = listOf(payment("pay2")),
                deletedPurchaseIds = setOf("p2", "p9"),
                deletedPaymentIds = setOf("pay1"),
            ),
        )
        assertEquals(listOf("p1"), merged.purchases.map { it.id })
        assertEquals(listOf("pay2"), merged.payments.map { it.id })
    }

    @Test
    fun `the same changes applied twice give the same copy`() {
        val changes = SyncChanges(purchases = listOf(purchase("p1", paid = 500), purchase("p3")), deletedPaymentIds = setOf("pay1"))
        val once = base.withChanges(changes)
        assertEquals(once, once.withChanges(changes))
    }

    @Test
    fun `a renamed product renames the items of sales that did not change`() {
        val merged = base.withChanges(SyncChanges(products = listOf(Product("bloco", "Bloco A5", Money(1200), true))))
        assertEquals(listOf("Bloco A5", "Bloco A5"), merged.purchases.map { it.items.single().productName })
        assertEquals(Money(1000), merged.purchase("p1").items.single().unitPrice)
    }
}
