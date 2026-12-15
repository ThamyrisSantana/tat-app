package br.vendas.app.domain

import java.time.Clock
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId

/** The shop's time zone: decides what "today" and "overdue" mean. */
val SHOP_ZONE: ZoneId = ZoneId.of("America/Sao_Paulo")

/**
 * The real clock in the shop's time zone. Code gets a [Clock] injected (Hilt provides this one) so a
 * test can fix the day; only defaults and previews use it directly.
 */
val SHOP_CLOCK: Clock = Clock.system(SHOP_ZONE)

/** Today's date on [this] clock, in the clock's zone (the shop's, for [SHOP_CLOCK]). */
fun Clock.today(): LocalDate = LocalDate.now(this)

data class Customer(
    val id: String,
    val name: String,
    /** WhatsApp number in E.164 format; empty once the customer was anonymised. */
    val phone: String,
    val notes: String?,
) {
    /** The customer asked to be forgotten: name, number and notes were erased for good (LGPD). */
    val isAnonymized: Boolean get() = phone.isEmpty()

    companion object {
        /** The name the database function `anonymize_customer` gives an anonymised customer. */
        const val ANONYMIZED_NAME = "Cliente anônimo"
    }
}

/** What is due in one month. */
data class MonthDue(val month: YearMonth, val amount: Money)

/** What a customer owes, as listed on the Customers screen. */
data class CustomerBalance(
    val customerId: String,
    val name: String,
    val phone: String,
    val openAmount: Money,
    val overdueAmount: Money,
    val nextDueDate: LocalDate?,
    /** Due date of the oldest overdue installment, to say how late the customer is. */
    val oldestOverdueDate: LocalDate? = null,
    /** What is due in the first month (this month or later) that has open installments. */
    val monthlyDue: MonthDue? = null,
    /**
     * The customer was removed but still owes: they stay in the lists until paid off, and cannot
     * get new sales (the database refuses them).
     */
    val removed: Boolean = false,
) {
    val isOverdue: Boolean get() = overdueAmount > Money.ZERO

    fun daysOverdue(today: LocalDate): Long =
        oldestOverdueDate?.let { java.time.temporal.ChronoUnit.DAYS.between(it, today) } ?: 0
}

data class CustomerInput(
    val name: String,
    /** Already normalized to E.164. */
    val phone: String,
    val notes: String?,
)

data class Product(
    val id: String,
    val name: String,
    val price: Money,
    val active: Boolean,
)

enum class PaymentType { CASH, INSTALLMENTS }

enum class PurchaseSource { APP, WHATSAPP }

data class Purchase(
    val id: String,
    val customerId: String,
    val purchaseDate: LocalDate,
    val paymentType: PaymentType,
    val installmentCount: Int,
    val total: Money,
    val source: PurchaseSource,
    val canceledAt: OffsetDateTime?,
    val notes: String?,
    val items: List<PurchaseItem>,
    val installments: List<Installment>,
    /** Interest added on top of the items, in basis points (1050 = 10.5%); only on installments. */
    val interestBasisPoints: Int = 0,
    /** What the interest added, in money; [total] already includes it. */
    val interest: Money = Money.ZERO,
) {
    val isCanceled: Boolean get() = canceledAt != null

    /** What the items cost, before interest. */
    val subtotal: Money get() = total - interest

    val hasInterest: Boolean get() = interest > Money.ZERO || interestBasisPoints > 0

    val openAmount: Money
        get() = if (isCanceled) Money.ZERO else installments.map { it.remaining }.sum()

    val paidAmount: Money get() = installments.map { it.paidAmount }.sum()

    /** True when any amount was paid: payments must be removed before canceling. */
    val hasPayments: Boolean get() = installments.any { it.paidAmount > Money.ZERO }

    /** The regular installment value (the last one may differ by a few cents). */
    val installmentAmount: Money? get() = installments.firstOrNull()?.amount
}

/** What a customer bought, canceled sales left out. */
fun List<Purchase>.totalBought(): Money = filterNot { it.isCanceled }.map { it.total }.sum()

/**
 * What a customer paid across all her purchases: payments, cash sales and installments marked paid.
 * Canceled sales are left out (a sale with any amount paid cannot be canceled).
 */
fun List<Purchase>.totalPaid(): Money = filterNot { it.isCanceled }.map { it.paidAmount }.sum()

data class PurchaseItem(
    val id: String,
    val productId: String,
    val productName: String,
    val quantity: Int,
    val unitPrice: Money,
    val subtotal: Money,
)

data class Installment(
    val id: String,
    val purchaseId: String,
    val number: Int,
    val amount: Money,
    val dueDate: LocalDate,
    /** Set when the installment is fully paid. */
    val paidAt: OffsetDateTime?,
    /** How much of [amount] was paid so far (payments may cover it partly). */
    val paidAmount: Money = if (paidAt != null) amount else Money.ZERO,
) {
    val remaining: Money get() = amount - paidAmount

    val isPaid: Boolean get() = remaining <= Money.ZERO

    val isPartiallyPaid: Boolean get() = !isPaid && paidAmount > Money.ZERO

    fun isOverdue(today: LocalDate): Boolean = !isPaid && dueDate.isBefore(today)
}

/** Part of a payment applied to one installment. */
data class PaymentAllocation(val installmentId: String, val amount: Money)

/** Money received from a customer, spread over their installments. */
data class Payment(
    val id: String,
    val customerId: String,
    val amount: Money,
    val paidOn: LocalDate,
    val notes: String?,
    val allocations: List<PaymentAllocation>,
) {
    /**
     * What this payment paid, oldest installment first: whole installments, or part of one.
     * Installments missing from [installmentsById] (another purchase's, when listing one purchase) are left out.
     */
    fun coverage(installmentsById: Map<String, Installment>): List<PaymentCoverage> =
        allocations
            .mapNotNull { allocation ->
                installmentsById[allocation.installmentId]?.let { installment -> installment to allocation.amount }
            }
            .sortedWith(compareBy({ it.first.dueDate }, { it.first.number }))
            .map { (installment, amount) -> PaymentCoverage(installment.number, amount, whole = amount >= installment.amount) }
}

/** Part of a payment as the seller reads it: "parcela 2", or "R$ 7,50 da parcela 3" when [whole] is false. */
data class PaymentCoverage(val installmentNumber: Int, val amount: Money, val whole: Boolean)

data class NewPayment(
    val customerId: String,
    val amount: Money,
    val paidOn: LocalDate,
    /** Only this purchase's installments; null spreads over all the customer's purchases. */
    val purchaseId: String? = null,
    /** Installment to pay first. */
    val installmentId: String? = null,
    val notes: String? = null,
    /** Installments the seller ticked: the payment goes only to them. Empty: the usual split. */
    val installmentIds: List<String> = emptyList(),
)

/** An open installment with its customer, for the dashboard and receivables. */
data class OpenInstallment(
    val installment: Installment,
    val customerId: String,
    val customerName: String,
    val installmentCount: Int,
    /** The customer's record was removed while this is still owed (see [CustomerBalance.removed]). */
    val customerRemoved: Boolean = false,
)

data class NewPurchaseItem(val productId: String, val quantity: Int)

data class NewPurchase(
    val customerId: String,
    val items: List<NewPurchaseItem>,
    /** 1 means cash (no installments). */
    val installmentCount: Int,
    val purchaseDate: LocalDate,
    /** Only for installments; null uses the default (one month later). */
    val firstDueDate: LocalDate?,
    val notes: String?,
    /** Interest on top of the items, in basis points (1050 = 10.5%); only with installments. */
    val interestBasisPoints: Int = 0,
)

/** [openAmount] is what could still be paid, when known. */
class PaymentExceedsOpenAmountException(val openAmount: Money?) : Exception("Payment is larger than the open amount")

/** A ticked installment is no longer open for this customer (paid, cancelled or removed meanwhile). */
class InstallmentNotOpenException : Exception("An installment is not open for this customer")
