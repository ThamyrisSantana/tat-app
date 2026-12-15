package br.vendas.app.data

import br.vendas.app.domain.Customer
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.domain.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** How writes waiting in the queue show on screen, and how they are kept as text. */
class PendingWritesTest {

    private val day = LocalDate.of(2026, 12, 7)
    private val base = SalesSnapshot(
        customers = listOf(CustomerRecord(Customer("ana", "Ana", "+5527999990000", null), active = true)),
        products = listOf(Product("bloco", "Bloco", Money(3000), active = true)),
        purchases = emptyList(),
    )
    private val sale = PendingSale("sale-1", NewPurchase("ana", listOf(NewPurchaseItem("bloco", 1)), 3, day, null, "na feira"))
    private fun operation(write: PendingWrite, refusal: Refusal? = null) = PendingOperation(write, Instant.EPOCH, refusal)

    @Test
    fun aSaleInTheQueueShowsWithItsInstallments() {
        val shown = base.withPending(listOf(operation(sale)))

        val purchase = shown.purchase("sale-1")
        assertEquals(Money(3000), purchase.total)
        assertEquals(listOf(Money(1000), Money(1000), Money(1000)), purchase.installments.map { it.amount })
        assertEquals(Money(3000), shown.customerBalance("ana", day).openAmount)
    }

    @Test
    fun aSaleWithInterestInTheQueueShowsItsInterest() {
        val withInterest = sale.copy(input = sale.input.copy(interestBasisPoints = 1000))

        val purchase = base.withPending(listOf(operation(withInterest))).purchase("sale-1")

        assertEquals(Money(300), purchase.interest)
        assertEquals(Money(3300), purchase.total)
        assertEquals(listOf(Money(1100), Money(1100), Money(1100)), purchase.installments.map { it.amount })
    }

    @Test
    fun aPaymentOnASaleInTheQueuePaysItsInstallments() {
        val payment = PendingPayment("pay-1", NewPayment("ana", Money(1000), day, purchaseId = "sale-1"))

        val shown = base.withPending(listOf(operation(sale), operation(payment)))

        assertEquals(Money(2000), shown.customerBalance("ana", day).openAmount)
        assertEquals(listOf("pay-1"), shown.payments.map { it.id })
    }

    @Test
    fun theSameSaleGetsTheSameInstallmentIdsEveryTime() {
        val first = base.withPending(listOf(operation(sale))).purchase("sale-1").installments.map { it.id }
        val again = base.withPending(listOf(operation(sale))).purchase("sale-1").installments.map { it.id }
        assertEquals(first, again)
    }

    @Test
    fun refusedWritesAndWritesThatNoLongerFitAreLeftOut() {
        val removedProduct = PendingSale("sale-2", NewPurchase("ana", listOf(NewPurchaseItem("gone", 1)), 1, day, null, null))
        val tooMuch = PendingPayment("pay-1", NewPayment("ana", Money(99_999), day))

        val shown = base.withPending(listOf(operation(sale, Refusal.OTHER), operation(removedProduct), operation(tooMuch)))

        assertEquals(base, shown)
    }

    @Test
    fun pendingInfoNamesTheCustomerAndTheAmount() {
        val payment = PendingPayment("pay-1", NewPayment("ana", Money(1000), day))
        val operations = listOf(operation(sale), operation(payment, Refusal.PAYMENT_EXCEEDS_OPEN_AMOUNT))

        val info = pendingInfo(operations, base.withPending(operations))

        assertEquals(listOf(Money(3000), Money(1000)), info.map { it.amount })
        assertEquals(listOf("Ana", "Ana"), info.map { it.customerName })
        assertEquals(listOf(null, Refusal.PAYMENT_EXCEEDS_OPEN_AMOUNT), info.map { it.refusal })
    }

    @Test
    fun writesSurviveTheTripThroughText() {
        val payment = PendingPayment(
            "pay-1",
            NewPayment("ana", Money(1234), day, purchaseId = "sale-1", installmentId = "i-2", notes = "pix"),
        )
        val withInterest = sale.copy(input = sale.input.copy(interestBasisPoints = 250))
        val ticked = PendingPayment("pay-2", NewPayment("ana", Money(4000), day, installmentIds = listOf("i-1", "i-3")))
        listOf(sale, payment, ticked, sale.copy(input = sale.input.copy(firstDueDate = day.plusDays(10), notes = null)), withInterest).forEach { write ->
            val text = PendingWriteCodec.encode(write)
            assertEquals(write, PendingWriteCodec.decode(write.id, PendingWriteCodec.kind(write), text))
        }
    }

    @Test
    fun aPaymentQueuedBeforeTickedInstallmentsStillReads() {
        val old = """{"customerId":"ana","amountCents":1000,"paidOn":"$day"}"""

        val write = PendingWriteCodec.decode("pay-1", PendingWriteCodec.PAYMENT, old) as PendingPayment

        assertEquals(emptyList<String>(), write.input.installmentIds)
    }

    @Test
    fun anUnknownKindIsRejected() {
        val error = runCatching { PendingWriteCodec.decode("x", "refund", "{}") }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }
}
