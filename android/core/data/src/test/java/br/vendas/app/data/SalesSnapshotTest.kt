package br.vendas.app.data

import br.vendas.app.domain.Customer
import br.vendas.app.domain.Installment
import br.vendas.app.domain.Money
import br.vendas.app.domain.MonthDue
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PaymentAllocation
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseItem
import br.vendas.app.domain.PurchaseSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth

class SalesSnapshotTest {

    private val today = LocalDate.of(2026, 12, 1)

    private fun customer(id: String, name: String, active: Boolean = true) =
        CustomerRecord(Customer(id, name, "+5527999990000", notes = null), active)

    private fun installment(purchase: String, number: Int, cents: Long, due: LocalDate, paid: Long = 0) =
        Installment("$purchase-$number", purchase, number, Money(cents), due, paidAt = null, paidAmount = Money(paid))

    private fun purchase(id: String, customer: String, date: LocalDate, installments: List<Installment>, canceled: Boolean = false) =
        Purchase(
            id = id,
            customerId = customer,
            purchaseDate = date,
            paymentType = PaymentType.INSTALLMENTS,
            installmentCount = installments.size,
            total = Money(installments.sumOf { it.amount.cents }),
            source = PurchaseSource.APP,
            canceledAt = if (canceled) OffsetDateTime.now() else null,
            notes = null,
            items = emptyList(),
            installments = installments,
        )

    private val snapshot = SalesSnapshot(
        customers = listOf(customer("ana", "Ana"), customer("bia", "Bia"), customer("old", "Antiga", active = false)),
        products = listOf(Product("p2", "caneca", Money(2500), active = true), Product("p1", "Bloco", Money(1000), active = false)),
        purchases = listOf(
            purchase(
                "a1", "ana", LocalDate.of(2026, 10, 1),
                listOf(
                    installment("a1", 1, 2750, LocalDate.of(2026, 11, 1), paid = 2750),
                    installment("a1", 2, 2750, LocalDate.of(2026, 11, 20), paid = 750),
                    installment("a1", 3, 2750, LocalDate.of(2026, 12, 20)),
                ),
            ),
            purchase("a2", "ana", LocalDate.of(2026, 10, 1), listOf(installment("a2", 1, 5000, LocalDate.of(2027, 1, 5)))),
            purchase("c1", "ana", LocalDate.of(2026, 9, 1), listOf(installment("c1", 1, 9900, LocalDate.of(2026, 10, 1))), canceled = true),
            purchase("b1", "bia", LocalDate.of(2026, 11, 15), listOf(installment("b1", 1, 4000, LocalDate.of(2026, 12, 15)))),
        ),
        payments = listOf(
            Payment("pay1", "ana", Money(2750), LocalDate.of(2026, 11, 1), notes = null, allocations = listOf(PaymentAllocation("a1-1", Money(2750)))),
            Payment("pay2", "ana", Money(750), LocalDate.of(2026, 11, 25), notes = null, allocations = listOf(PaymentAllocation("a1-2", Money(750)))),
            Payment("pay3", "bia", Money(100), LocalDate.of(2026, 11, 26), notes = null, allocations = emptyList()),
        ),
    )

    @Test
    fun `balances count open installments and skip canceled purchases and removed customers`() {
        val balances = snapshot.customerBalances(today)

        assertEquals(listOf("Ana", "Bia"), balances.map { it.name })
        val ana = balances.first()
        // 2000 left of #2 (overdue) + 2750 (#3) + 5000 (a2); the canceled purchase does not count.
        assertEquals(Money(9750), ana.openAmount)
        assertEquals(Money(2000), ana.overdueAmount)
        assertEquals(LocalDate.of(2026, 11, 20), ana.nextDueDate)
        assertEquals(LocalDate.of(2026, 11, 20), ana.oldestOverdueDate)
        assertEquals(MonthDue(YearMonth.of(2026, 12), Money(2750)), ana.monthlyDue)
    }

    @Test
    fun `a removed customer who still owes stays in the balances, marked removed, until paid off`() {
        val owing = snapshot.copy(
            purchases = snapshot.purchases + purchase("o1", "old", LocalDate.of(2026, 10, 1), listOf(installment("o1", 1, 3000, LocalDate.of(2026, 11, 30)))),
        )

        val balances = owing.customerBalances(today)

        assertEquals(listOf("Ana", "Antiga", "Bia"), balances.map { it.name })
        val old = balances.single { it.customerId == "old" }
        assertTrue(old.removed)
        assertTrue(old.isOverdue)
        assertEquals(Money(3000), old.overdueAmount)
        // The same answer as the customer's own screen and the home screen's overdue list.
        assertEquals(old, owing.customerBalance("old", today))
        val open = owing.openInstallmentsDueUntil(today)
        assertTrue(open.any { it.customerId == "old" && it.installment.isOverdue(today) })
        // Início and A receber tag the row "Cadastro removido" from this flag.
        assertTrue(open.filter { it.customerId == "old" }.all { it.customerRemoved })
        assertTrue(open.filter { it.customerId != "old" }.none { it.customerRemoved })
        assertFalse(balances.single { it.customerId == "ana" }.removed)
    }

    @Test
    fun `balances are computed once per day`() {
        assertSame(snapshot.customerBalances(today), snapshot.customerBalances(today))
        assertEquals(Money(0), snapshot.customerBalances(LocalDate.of(2026, 11, 1)).first().overdueAmount)
    }

    @Test
    fun `purchases of a customer come newest first, ties in creation order reversed`() {
        assertEquals(listOf("a2", "a1", "c1"), snapshot.purchasesOf("ana").map { it.id })
        assertEquals(emptyList<Purchase>(), snapshot.purchasesOf("nobody"))
    }

    @Test
    fun `payments are listed per customer and per purchase, newest first`() {
        assertEquals(listOf("pay2", "pay1"), snapshot.paymentsOf("ana").map { it.id })
        assertEquals(listOf("pay2", "pay1"), snapshot.paymentsOfPurchase("a1").map { it.id })
        assertEquals(emptyList<Payment>(), snapshot.paymentsOfPurchase("a2"))
    }

    @Test
    fun `lookups by id find records and throw for unknown ones`() {
        assertEquals("Bia", snapshot.customer("bia").name)
        assertEquals("b1", snapshot.purchase("b1").id)
        assertThrows(NotFoundException::class.java) { snapshot.customer("x") }
        assertThrows(NotFoundException::class.java) { snapshot.purchase("x") }
    }

    @Test
    fun `products are sorted by name and inactive ones are optional`() {
        assertEquals(listOf("caneca"), snapshot.products(includeInactive = false).map { it.name })
        assertEquals(listOf("Bloco", "caneca"), snapshot.products(includeInactive = true).map { it.name })
    }

    @Test
    fun `a product is in use when any sale has it, a canceled one too`() {
        fun item(productId: String) = PurchaseItem("i-$productId", productId, productId, 1, Money(1000), Money(1000))
        val sold = snapshot.copy(
            purchases = listOf(
                purchase("s1", "ana", today, emptyList()).copy(items = listOf(item("p2"))),
                purchase("s2", "bia", today, emptyList(), canceled = true).copy(items = listOf(item("p9"))),
            ),
        )

        assertEquals(setOf("p2", "p9"), sold.productIdsInSales)
        assertTrue(sold.productInUse("p9"))
        assertFalse(sold.productInUse("p1"))
        assertEquals(emptySet<String>(), snapshot.productIdsInSales)
    }

    @Test
    fun `open installments up to a date skip paid and canceled ones`() {
        val open = snapshot.openInstallmentsDueUntil(LocalDate.of(2026, 12, 31))
        assertEquals(listOf("a1-2", "b1-1", "a1-3"), open.map { it.installment.id })
        assertEquals("Ana", open.first().customerName)
    }

    @Test
    fun `allocation candidates are the unpaid installments of open purchases`() {
        assertEquals(listOf("a1-2", "a1-3", "a2-1"), snapshot.allocationCandidates("ana", purchaseId = null).map { it.installmentId })
        assertEquals(listOf("a2-1"), snapshot.allocationCandidates("ana", purchaseId = "a2").map { it.installmentId })
    }

    @Test
    fun `a payment that pays the last open installment settles the purchase`() {
        val paid = purchase("b1", "bia", LocalDate.of(2026, 11, 15), listOf(installment("b1", 1, 4000, LocalDate.of(2026, 12, 15), paid = 4000)))
        val settling = Payment("pay4", "bia", Money(4000), today, notes = null, allocations = listOf(PaymentAllocation("b1-1", Money(4000))))
        val after = snapshot.copy(purchases = snapshot.purchases.map { if (it.id == "b1") paid else it }, payments = snapshot.payments + settling)

        assertEquals(listOf("b1"), after.purchasesSettledBy("pay4").map { it.id })
        // Paid part of a1, which is still open.
        assertEquals(emptyList<Purchase>(), after.purchasesSettledBy("pay2"))
        assertEquals(emptyList<Purchase>(), after.purchasesSettledBy("unknown"))
    }
}
