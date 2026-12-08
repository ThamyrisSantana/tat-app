package br.vendas.app.domain

import java.time.LocalDate
import java.time.YearMonth

data class MonthlySales(val month: YearMonth, val total: Money, val count: Int)

data class ProductSales(val productId: String, val name: String, val quantity: Int, val total: Money)

data class CustomerSales(val customerId: String, val name: String, val total: Money, val purchaseCount: Int)

/** Sales and money received in a run of months: one month, or a whole year. */
data class PeriodReport(
    val total: Money,
    val purchaseCount: Int,
    /** Distinct customers who bought in the month. */
    val customerCount: Int,
    val averageTicket: Money,
    val cashTotal: Money,
    val installmentsTotal: Money,
    /** Interest included in [total] (sales in installments with interest). */
    val interestTotal: Money = Money.ZERO,
    /** Payments received in the period (from any purchase). */
    val received: Money,
    val topProducts: List<ProductSales>,
    val topCustomers: List<CustomerSales>,
)

/**
 * A year at a glance: the sales of each of its 12 months, its best month, the
 * average per month and how it compares with the year before.
 */
data class YearSummary(
    val year: Int,
    /** January to December, months still to come with zero. */
    val months: List<MonthlySales>,
    /** The month with the most sold, or null when nothing was sold. */
    val bestMonth: MonthlySales?,
    /** Total divided by [monthsCounted]. */
    val monthlyAverage: Money,
    /** From the first month with a sale up to the last month already reached (0 without sales). */
    val monthsCounted: Int,
    /** Sales in the year up to today's date (the whole year when it is over). */
    val yearToDate: Money,
    /** Sales in the year before, over the same days as [yearToDate]. */
    val previousSamePeriod: Money,
    /** Change against [previousSamePeriod] in whole percent, null when there was nothing to compare with. */
    val changePercent: Int?,
)

/** What is still to be received in one month. */
data class ReceivableMonth(val month: YearMonth, val amount: Money, val installmentCount: Int)

data class Receivables(
    val totalOpen: Money,
    val overdue: Money,
    val overdueCount: Int,
    /** From the current month on, one entry per month with open installments. */
    val months: List<ReceivableMonth>,
)

/**
 * Figures for the dashboard, receivables and reports screens. Canceled
 * purchases are left out everywhere.
 */
object Reports {

    fun salesByMonth(purchases: List<Purchase>, months: List<YearMonth>): List<MonthlySales> {
        val byMonth = purchases.filterNot { it.isCanceled }.groupBy { YearMonth.from(it.purchaseDate) }
        return months.map { month ->
            val inMonth = byMonth[month].orEmpty()
            MonthlySales(month, inMonth.map { it.total }.sum(), inMonth.size)
        }
    }

    fun monthReport(
        purchases: List<Purchase>,
        payments: List<Payment>,
        customerNames: Map<String, String>,
        month: YearMonth,
        topCount: Int = 5,
    ): PeriodReport = periodReport(purchases, payments, customerNames, month..month, topCount)

    fun yearReport(
        purchases: List<Purchase>,
        payments: List<Payment>,
        customerNames: Map<String, String>,
        year: Int,
        topCount: Int = 5,
    ): PeriodReport = periodReport(purchases, payments, customerNames, YearMonth.of(year, 1)..YearMonth.of(year, 12), topCount)

    fun periodReport(
        purchases: List<Purchase>,
        payments: List<Payment>,
        customerNames: Map<String, String>,
        period: ClosedRange<YearMonth>,
        topCount: Int = 5,
    ): PeriodReport {
        val inMonth = purchases.filter { !it.isCanceled && YearMonth.from(it.purchaseDate) in period }
        val total = inMonth.map { it.total }.sum()
        val topProducts = inMonth.flatMap { it.items }
            .groupBy { it.productId }
            .map { (productId, items) ->
                ProductSales(productId, items.last().productName, items.sumOf { it.quantity }, items.map { it.subtotal }.sum())
            }
            .sortedWith(compareByDescending<ProductSales> { it.quantity }.thenByDescending { it.total })
            .take(topCount)
        val topCustomers = inMonth.groupBy { it.customerId }
            .map { (customerId, list) ->
                CustomerSales(customerId, customerNames[customerId].orEmpty(), list.map { it.total }.sum(), list.size)
            }
            .sortedByDescending { it.total }
            .take(topCount)
        return PeriodReport(
            total = total,
            purchaseCount = inMonth.size,
            customerCount = inMonth.map { it.customerId }.distinct().size,
            averageTicket = if (inMonth.isEmpty()) Money.ZERO else Money(total.cents / inMonth.size),
            cashTotal = inMonth.filter { it.paymentType == PaymentType.CASH }.map { it.total }.sum(),
            installmentsTotal = inMonth.filter { it.paymentType == PaymentType.INSTALLMENTS }.map { it.total }.sum(),
            interestTotal = inMonth.map { it.interest }.sum(),
            received = payments.filter { YearMonth.from(it.paidOn) in period }.map { it.amount }.sum(),
            topProducts = topProducts,
            topCustomers = topCustomers,
        )
    }

    fun yearSummary(purchases: List<Purchase>, year: Int, today: LocalDate): YearSummary {
        val months = salesByMonth(purchases, monthsOf(year))
        val total = months.map { it.total }.sum()
        val lastReached = minOf(YearMonth.of(year, 12), YearMonth.from(today))
        val firstWithSale = months.firstOrNull { it.count > 0 }?.month
        val monthsCounted = if (firstWithSale == null || firstWithSale > lastReached) 0
        else (lastReached.year * 12 + lastReached.monthValue) - (firstWithSale.year * 12 + firstWithSale.monthValue) + 1
        // The current year is compared up to today's date, so a year still running is not set against a full one.
        val end = if (year < today.year) LocalDate.of(year, 12, 31) else today
        val active = purchases.filterNot { it.isCanceled }
        val yearToDate = active.filter { it.purchaseDate.year == year && it.purchaseDate <= end }.map { it.total }.sum()
        val previousEnd = end.minusYears(1)
        val previous = active.filter { it.purchaseDate.year == year - 1 && it.purchaseDate <= previousEnd }.map { it.total }.sum()
        return YearSummary(
            year = year,
            months = months,
            bestMonth = months.filter { it.count > 0 }.maxByOrNull { it.total.cents },
            monthlyAverage = if (monthsCounted == 0) Money.ZERO else Money(total.cents / monthsCounted),
            monthsCounted = monthsCounted,
            yearToDate = yearToDate,
            previousSamePeriod = previous,
            changePercent = if (previous.cents <= 0) null
            else Math.round((yearToDate.cents - previous.cents) * 100.0 / previous.cents).toInt(),
        )
    }

    fun receivables(purchases: List<Purchase>, today: LocalDate): Receivables {
        val open = purchases.filterNot { it.isCanceled }.flatMap { it.installments }.filterNot { it.isPaid }
        val overdue = open.filter { it.isOverdue(today) }
        // Installments not overdue are due today or later, so they fall in this month or after.
        val months = open.filterNot { it.isOverdue(today) }
            .groupBy { YearMonth.from(it.dueDate) }
            .map { (month, list) -> ReceivableMonth(month, list.map { it.remaining }.sum(), list.size) }
            .sortedBy { it.month }
        return Receivables(
            totalOpen = open.map { it.remaining }.sum(),
            overdue = overdue.map { it.remaining }.sum(),
            overdueCount = overdue.size,
            months = months,
        )
    }

    /** January to December of [year]. */
    fun monthsOf(year: Int): List<YearMonth> = (1..12).map { YearMonth.of(year, it) }

    /** The last [count] months up to and including [last], oldest first. */
    fun monthsUpTo(last: YearMonth, count: Int): List<YearMonth> = (count - 1 downTo 0).map { last.minusMonths(it.toLong()) }
}
