package br.vendas.app.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** "33% a menos" on the yearly offer. */
class YearlySavingTest {
    private fun month(micros: Long) = ProOffer(BillingPeriod.MONTHLY, "", micros)

    private fun year(micros: Long) = ProOffer(BillingPeriod.YEARLY, "", micros)

    @Test
    fun `compares the year with twelve months, rounded down`() {
        // R$ 14,90 a month and R$ 119,90 a year: 32.9% less.
        assertEquals(32, yearlySavingPercent(listOf(month(14_900_000), year(119_900_000))))
    }

    @Test
    fun `says nothing when the year is not cheaper or an offer is missing`() {
        assertNull(yearlySavingPercent(listOf(month(10_000_000), year(120_000_000))))
        assertNull(yearlySavingPercent(listOf(month(10_000_000), year(130_000_000))))
        assertNull(yearlySavingPercent(listOf(year(119_900_000))))
        assertNull(yearlySavingPercent(emptyList()))
    }
}
