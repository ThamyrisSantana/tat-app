package br.vendas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.OffsetDateTime

class PurchaseTotalsTest {

    private val day = LocalDate.of(2026, 11, 1)

    private fun installment(purchase: String, number: Int, cents: Long, paid: Long = 0, paidAt: OffsetDateTime? = null) =
        Installment("$purchase-$number", purchase, number, Money(cents), day, paidAt = paidAt, paidAmount = if (paidAt != null) Money(cents) else Money(paid))

    private fun purchase(id: String, installments: List<Installment>, type: PaymentType = PaymentType.INSTALLMENTS, canceled: Boolean = false) =
        Purchase(
            id = id,
            customerId = "ana",
            purchaseDate = day,
            paymentType = type,
            installmentCount = installments.size,
            total = Money(installments.sumOf { it.amount.cents }),
            source = PurchaseSource.APP,
            canceledAt = if (canceled) OffsetDateTime.now() else null,
            notes = null,
            items = emptyList(),
            installments = installments,
        )

    private val purchases = listOf(
        // R$ 469,00 in two installments, R$ 100,00 paid on the first (the case in the owner's screenshot).
        purchase("kit", listOf(installment("kit", 1, 23450, paid = 10000), installment("kit", 2, 23450))),
        // R$ 50,00 paid in cash.
        purchase("cash", listOf(installment("cash", 1, 5000, paidAt = OffsetDateTime.now())), type = PaymentType.CASH),
        // Canceled sale: never counts.
        purchase("old", listOf(installment("old", 1, 9900)), canceled = true),
    )

    @Test
    fun `total paid adds partial payments and cash sales, leaving canceled sales out`() {
        assertEquals(Money(15000), purchases.totalPaid())
    }

    @Test
    fun `total bought leaves canceled sales out`() {
        assertEquals(Money(51900), purchases.totalBought())
    }

    @Test
    fun `a customer with no purchases paid and bought nothing`() {
        assertEquals(Money.ZERO, emptyList<Purchase>().totalPaid())
        assertEquals(Money.ZERO, emptyList<Purchase>().totalBought())
    }
}
