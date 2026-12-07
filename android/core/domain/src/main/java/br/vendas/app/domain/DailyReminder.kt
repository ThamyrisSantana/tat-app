package br.vendas.app.domain

import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * What the morning reminder says: how many customers have an installment due today and how many
 * are late, with the amounts still owed. Counts customers, not installments, because the seller
 * charges people. A customer with one installment due today and another late counts in both.
 */
data class DailyReminder(
    val dueTodayCustomers: Int,
    val dueTodayAmount: Money,
    val overdueCustomers: Int,
    val overdueAmount: Money,
) {
    val isEmpty: Boolean get() = dueTodayCustomers == 0 && overdueCustomers == 0

    companion object {
        /**
         * Builds the reminder from the open installments due until [today] (the repository already
         * leaves out canceled sales and paid installments; they are filtered again here so the rule
         * holds on its own). Installments due after today are ignored.
         */
        fun from(open: List<OpenInstallment>, today: LocalDate): DailyReminder {
            val unpaid = open.filterNot { it.installment.isPaid }
            val dueToday = unpaid.filter { it.installment.dueDate == today }
            val overdue = unpaid.filter { it.installment.isOverdue(today) }
            return DailyReminder(
                dueTodayCustomers = dueToday.map { it.customerId }.distinct().size,
                dueTodayAmount = dueToday.map { it.installment.remaining }.sum(),
                overdueCustomers = overdue.map { it.customerId }.distinct().size,
                overdueAmount = overdue.map { it.installment.remaining }.sum(),
            )
        }
    }
}

/**
 * Time from [now] to the next [hour]:00, in [now]'s zone. When it is exactly [hour]:00 or later,
 * that is tomorrow's, so a reminder that just ran does not run again.
 */
fun delayUntilNextReminder(now: ZonedDateTime, hour: Int): Duration {
    require(hour in 0 until HOURS_IN_DAY) { "hour must be 0..23" }
    var next = now.toLocalDate().atTime(hour, 0).atZone(now.zone)
    if (!next.isAfter(now)) next = now.toLocalDate().plusDays(1).atTime(hour, 0).atZone(now.zone)
    return Duration.between(now, next)
}

private const val HOURS_IN_DAY = 24
