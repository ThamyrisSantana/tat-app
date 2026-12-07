package br.vendas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Mirrors supabase/tests/payments.test.mjs, which checks the same rule in the database. */
class PaymentAllocatorTest {

    private val today = LocalDate.of(2026, 12, 1)

    private fun installment(number: Int, cents: Long = 2000, due: LocalDate = today.plusMonths(number.toLong()), order: Int = 0) =
        AllocationCandidate("i$number", Money(cents), due, purchaseOrder = order, number = number)

    private val first = installment(1)
    private val second = installment(2)
    private val third = installment(3)
    private val fourth = installment(4)

    private fun allocate(cents: Long, candidates: List<AllocationCandidate>, preferred: String? = null) =
        PaymentAllocator.allocate(Money(cents), candidates, paidOn = today, preferredInstallmentId = preferred)
            .associate { it.installmentId to it.amount.cents }

    @Test
    fun `exact installment amount pays the oldest one`() {
        assertEquals(mapOf("i1" to 2000L), allocate(2000, listOf(third, first, second)))
    }

    @Test
    fun `paying less leaves the installment partly open`() {
        assertEquals(mapOf("i1" to 1200L), allocate(1200, listOf(first, second, third)))
    }

    @Test
    fun `with only one future installment, the extra goes to it`() {
        assertEquals(mapOf("i1" to 2000L, "i2" to 500L), allocate(2500, listOf(first, second)))
    }

    @Test
    fun `the extra is split equally over the future installments`() {
        assertEquals(
            mapOf("i1" to 2000L, "i2" to 500L, "i3" to 500L, "i4" to 500L),
            allocate(3500, listOf(first, second, third, fourth)),
        )
    }

    @Test
    fun `cents that do not divide go to the earliest installments`() {
        assertEquals(mapOf("i1" to 2000L, "i2" to 1L), allocate(2001, listOf(first, second, third)))
        assertEquals(mapOf("i1" to 2000L, "i2" to 334L, "i3" to 333L, "i4" to 333L), allocate(3000, listOf(first, second, third, fourth)))
    }

    @Test
    fun `the chosen installment is paid first`() {
        assertEquals(mapOf("i3" to 1500L), allocate(1500, listOf(first, second, third), preferred = "i3"))
    }

    @Test
    fun `an installment needing less than its share is settled and the others share the rest`() {
        val partlyPaid = third.copy(remaining = Money(500))
        assertEquals(mapOf("i1" to 2000L, "i2" to 1500L, "i3" to 500L), allocate(4000, listOf(first, second, partlyPaid)))
    }

    @Test
    fun `overdue installments are paid in full before the rest is split`() {
        val overdue1 = installment(1, due = today.minusDays(45))
        val overdue2 = installment(2, due = today.minusDays(15))
        val future3 = installment(3, due = today.plusDays(15))
        val future4 = installment(4, due = today.plusDays(45))
        assertEquals(
            mapOf("i1" to 2000L, "i2" to 2000L, "i3" to 1500L, "i4" to 1500L),
            allocate(7000, listOf(overdue1, overdue2, future3, future4)),
        )
    }

    @Test
    fun `older purchases come first on the same due date`() {
        val newer = AllocationCandidate("n1", Money(1000), first.dueDate, purchaseOrder = 1, number = 1)
        assertEquals(mapOf("i1" to 2000L, "n1" to 500L), allocate(2500, listOf(newer, first)))
    }

    @Test
    fun `paying everything settles all installments`() {
        assertEquals(mapOf("i1" to 2000L, "i2" to 2000L, "i3" to 2000L), allocate(6000, listOf(first, second, third)))
    }

    @Test(expected = PaymentExceedsOpenAmountException::class)
    fun `paying more than what is open is refused`() {
        allocate(6001, listOf(first, second, third))
    }
}
