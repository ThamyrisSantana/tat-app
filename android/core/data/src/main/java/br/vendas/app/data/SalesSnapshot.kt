package br.vendas.app.data

import br.vendas.app.domain.AllocationCandidate
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.Money
import br.vendas.app.domain.MonthDue
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.domain.Payment
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.sum
import java.time.LocalDate
import java.time.YearMonth

/** A customer plus whether they are still active (removed customers keep their history). */
data class CustomerRecord(val customer: Customer, val active: Boolean)

/**
 * All the shop's data at one moment. The demo mode keeps one in memory and the
 * offline cache rebuilds one from the local database; both answer the screens'
 * questions with the same rules here, which mirror the database view
 * public.customer_balances.
 */
data class SalesSnapshot(
    val customers: List<CustomerRecord>,
    val products: List<Product>,
    /** In creation order. */
    val purchases: List<Purchase>,
    val payments: List<Payment> = emptyList(),
) {
    // Built on first use and kept for the life of this snapshot (it never changes).
    private val customersById by lazy { customers.associateBy { it.customer.id } }
    private val purchasesById by lazy { purchases.associateBy { it.id } }

    /** Each customer's purchases, in creation order. */
    private val purchasesByCustomer by lazy { purchases.groupBy { it.customerId } }

    /** Products that any sale has, cancelled ones too: the database keeps them, so they can only be turned off. */
    val productIdsInSales: Set<String> by lazy { purchases.flatMapTo(HashSet()) { purchase -> purchase.items.map { it.productId } } }

    /** True when any sale, cancelled ones too, has the product: the database keeps it then. */
    fun productInUse(productId: String): Boolean = productId in productIdsInSales

    private val paymentsByCustomer by lazy { payments.groupBy { it.customerId } }

    /** The last answer of [customerBalances]: several screens ask for it with the same date. */
    @Volatile
    private var balances: Pair<LocalDate, List<CustomerBalance>>? = null

    /**
     * Active customers, plus removed ones that still owe: the overdue list, Início and A receber
     * must agree on who is late, and a debt does not vanish when the customer is removed.
     */
    fun customerBalances(today: LocalDate): List<CustomerBalance> {
        balances?.let { (day, list) -> if (day == today) return list }
        return customers
            .map { balanceOf(it, today) }
            .filter { !it.removed || it.openAmount > Money.ZERO }
            .sortedBy { it.name.lowercase() }
            .also { balances = today to it }
    }

    fun customer(id: String): Customer = customersById[id]?.customer ?: throw NotFoundException()

    fun customerBalance(id: String, today: LocalDate): CustomerBalance =
        balanceOf(customersById[id] ?: throw NotFoundException(), today)

    /** True while a sale of the customer that was not cancelled has an installment not fully paid. */
    fun owesSomething(customerId: String): Boolean =
        purchasesByCustomer[customerId].orEmpty().any { purchase -> !purchase.isCanceled && purchase.installments.any { !it.isPaid } }

    /**
     * This snapshot after [customerId] was anonymised, as the database function `anonymize_customer` does it:
     * the name becomes [Customer.ANONYMIZED_NAME], number and notes are erased, the customer is hidden,
     * and her sales and payments lose their notes. Amounts are untouched.
     */
    fun anonymized(customerId: String): SalesSnapshot = copy(
        customers = customers.map {
            if (it.customer.id == customerId) {
                CustomerRecord(Customer(customerId, Customer.ANONYMIZED_NAME, phone = "", notes = null), active = false)
            } else {
                it
            }
        },
        purchases = purchases.map { if (it.customerId == customerId) it.copy(notes = null) else it },
        payments = payments.map { if (it.customerId == customerId) it.copy(notes = null) else it },
    )

    val customerNames: Map<String, String> by lazy { customers.associate { it.customer.id to it.customer.name } }

    fun products(includeInactive: Boolean): List<Product> =
        products.filter { includeInactive || it.active }.sortedBy { it.name.lowercase() }

    fun purchasesOf(customerId: String): List<Purchase> =
        purchasesByCustomer[customerId].orEmpty().withIndex()
            .sortedWith(compareByDescending<IndexedValue<Purchase>> { it.value.purchaseDate }.thenByDescending { it.index })
            .map { it.value }

    fun purchase(id: String): Purchase = purchasesById[id] ?: throw NotFoundException()

    /** Payments of a customer, newest first. */
    fun paymentsOf(customerId: String): List<Payment> =
        paymentsByCustomer[customerId].orEmpty().sortedByDescending { it.paidOn }

    /** Payments that paid at least part of the purchase's installments, newest first. */
    fun paymentsOfPurchase(purchaseId: String): List<Payment> {
        val installmentIds = purchase(purchaseId).installments.map { it.id }.toSet()
        return payments.filter { payment -> payment.allocations.any { it.installmentId in installmentIds } }
            .sortedByDescending { it.paidOn }
    }

    /**
     * Purchases that [paymentId] finished paying off: nothing is left open and the payment paid part of them.
     * A payment only goes to unpaid installments, so each of these was still open before it.
     */
    fun purchasesSettledBy(paymentId: String): List<Purchase> {
        val payment = payments.firstOrNull { it.id == paymentId } ?: return emptyList()
        val installmentIds = payment.allocations.map { it.installmentId }.toSet()
        return purchases.filter { purchase ->
            !purchase.isCanceled && purchase.openAmount <= Money.ZERO && purchase.installments.any { it.id in installmentIds }
        }
    }

    /** Installments that can receive a payment from [customerId] (only [purchaseId]'s when given). */
    fun allocationCandidates(customerId: String, purchaseId: String?): List<AllocationCandidate> =
        purchases.withIndex()
            .filter { (_, p) -> p.customerId == customerId && !p.isCanceled && (purchaseId == null || p.id == purchaseId) }
            .flatMap { (order, p) ->
                p.installments.filterNot { it.isPaid }
                    .map { AllocationCandidate(it.id, it.remaining, it.dueDate, order, it.number) }
            }

    fun openInstallmentsDueUntil(until: LocalDate): List<OpenInstallment> {
        val names = customerNames
        return purchases.filterNot { it.isCanceled }
            .flatMap { purchase ->
                purchase.installments
                    .filter { !it.isPaid && !it.dueDate.isAfter(until) }
                    .map {
                        OpenInstallment(
                            installment = it,
                            customerId = purchase.customerId,
                            customerName = names[purchase.customerId].orEmpty(),
                            installmentCount = purchase.installmentCount,
                            customerRemoved = customersById[purchase.customerId]?.active == false,
                        )
                    }
            }
            .sortedBy { it.installment.dueDate }
    }

    private fun balanceOf(record: CustomerRecord, today: LocalDate): CustomerBalance {
        val customer = record.customer
        val open = purchasesByCustomer[customer.id].orEmpty()
            .filter { !it.isCanceled }
            .flatMap { it.installments }
            .filterNot { it.isPaid }
        val overdue = open.filter { it.isOverdue(today) }
        val coming = open.filterNot { it.isOverdue(today) }
        val firstMonth = coming.minOfOrNull { YearMonth.from(it.dueDate) }
        return CustomerBalance(
            customerId = customer.id,
            name = customer.name,
            phone = customer.phone,
            openAmount = open.map { it.remaining }.sum(),
            overdueAmount = overdue.map { it.remaining }.sum(),
            nextDueDate = open.minOfOrNull { it.dueDate },
            oldestOverdueDate = overdue.minOfOrNull { it.dueDate },
            monthlyDue = firstMonth?.let { month ->
                MonthDue(month, coming.filter { YearMonth.from(it.dueDate) == month }.map { it.remaining }.sum())
            },
            removed = !record.active,
        )
    }

    companion object {
        val EMPTY = SalesSnapshot(emptyList(), emptyList(), emptyList(), emptyList())
    }
}

class NotFoundException : Exception("Record not found")
