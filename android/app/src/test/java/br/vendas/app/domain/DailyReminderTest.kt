package br.vendas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DailyReminderTest {

    private val today = LocalDate.of(2026, 12, 7)

    private fun open(customer: String, amount: Long, due: LocalDate, paid: Long = 0) = OpenInstallment(
        installment = Installment("$customer-$due-$amount", "p-$customer", 1, Money(amount), due, paidAt = null, paidAmount = Money(paid)),
        customerId = customer,
        customerName = customer,
        installmentCount = 3,
    )

    @Test
    fun `nothing open means an empty reminder`() {
        val reminder = DailyReminder.from(emptyList(), today)
        assertTrue(reminder.isEmpty)
        assertEquals(Money.ZERO, reminder.dueTodayAmount)
        assertEquals(Money.ZERO, reminder.overdueAmount)
    }

    @Test
    fun `counts customers due today and late, with what is still owed`() {
        val reminder = DailyReminder.from(
            listOf(
                open("ana", 5_000, today),
                open("ana", 5_000, today), // two installments, one customer
                open("bia", 3_000, today, paid = 1_000), // partly paid: only the rest counts
                open("carla", 4_000, today.minusDays(1)),
                open("dora", 2_500, today.minusMonths(2)),
            ),
            today,
        )
        assertEquals(DailyReminder(2, Money(12_000), 2, Money(6_500)), reminder)
    }

    @Test
    fun `a customer with an installment today and one late counts in both`() {
        val reminder = DailyReminder.from(listOf(open("ana", 1_000, today), open("ana", 2_000, today.minusDays(30))), today)
        assertEquals(1, reminder.dueTodayCustomers)
        assertEquals(1, reminder.overdueCustomers)
    }

    @Test
    fun `paid and future installments are left out`() {
        val reminder = DailyReminder.from(
            listOf(open("ana", 1_000, today, paid = 1_000), open("bia", 1_000, today.plusDays(1))),
            today,
        )
        assertTrue(reminder.isEmpty)
    }

    private val zone = ZoneId.of("America/Sao_Paulo")

    private fun at(hour: Int, minute: Int = 0) = ZonedDateTime.of(today.atTime(hour, minute), zone)

    @Test
    fun `before the hour the reminder runs the same day`() {
        assertEquals(Duration.ofMinutes(90), delayUntilNextReminder(at(7, 30), 9))
    }

    @Test
    fun `at or after the hour the reminder runs the next day`() {
        assertEquals(Duration.ofHours(24), delayUntilNextReminder(at(9), 9))
        assertEquals(Duration.ofHours(23), delayUntilNextReminder(at(10), 9))
    }

    @Test
    fun `late at night it waits until the next morning`() {
        assertEquals(Duration.ofMinutes(9 * 60 + 15), delayUntilNextReminder(at(23, 45), 9))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `an hour out of range is refused`() {
        delayUntilNextReminder(at(8), 24)
    }
}
