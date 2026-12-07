package br.vendas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PaymentCoverageTest {

    private fun installment(number: Int, cents: Long, purchase: String = "p") =
        Installment("$purchase-$number", purchase, number, Money(cents), LocalDate.of(2026, 12, 1).plusMonths(number.toLong()), paidAt = null)

    private val installments = listOf(installment(1, 2750), installment(2, 2750), installment(3, 2750)).associateBy { it.id }

    private fun payment(vararg allocations: Pair<String, Long>) = Payment(
        id = "pay",
        customerId = "c",
        amount = Money(allocations.sumOf { it.second }),
        paidOn = LocalDate.of(2026, 12, 1),
        notes = null,
        allocations = allocations.map { (id, cents) -> PaymentAllocation(id, Money(cents)) },
    )

    @Test
    fun `a payment that settles one installment and part of the next says so, oldest first`() {
        val coverage = payment("p-3" to 750, "p-2" to 2750).coverage(installments)

        assertEquals(
            listOf(PaymentCoverage(2, Money(2750), whole = true), PaymentCoverage(3, Money(750), whole = false)),
            coverage,
        )
    }

    @Test
    fun `installments of other purchases are left out`() {
        val coverage = payment("p-1" to 2750, "other-1" to 1000).coverage(installments)

        assertEquals(listOf(PaymentCoverage(1, Money(2750), whole = true)), coverage)
    }

    @Test
    fun `a payment with no allocations covers nothing`() {
        assertEquals(emptyList<PaymentCoverage>(), payment().coverage(installments))
    }
}
