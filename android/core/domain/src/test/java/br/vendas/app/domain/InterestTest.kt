package br.vendas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class InterestTest {

    @Test
    fun `reads what a seller types`() {
        assertEquals(1000, Interest.parsePercent("10"))
        assertEquals(250, Interest.parsePercent("2,5"))
        assertEquals(250, Interest.parsePercent("2.5"))
        assertEquals(375, Interest.parsePercent(" 3,75 % "))
        assertEquals(10_000, Interest.parsePercent("100"))
        assertEquals(0, Interest.parsePercent(""))
        assertEquals(0, Interest.parsePercent("0"))
    }

    @Test
    fun `refuses what the database would refuse`() {
        assertNull(Interest.parsePercent("100,01"))
        assertNull(Interest.parsePercent("-1"))
        assertNull(Interest.parsePercent("2,555"))
        assertNull(Interest.parsePercent("abc"))
        assertNull(Interest.parsePercent("1.000"))
        assertNull(Interest.parsePercent(","))
    }

    @Test
    fun `rounds half up to the cent`() {
        assertEquals(Money(1), Interest.amount(Money(10), 500))
        assertEquals(Money(0), Interest.amount(Money(30), 150))
        assertEquals(Money(3000), Interest.amount(Money(30000), 1000))
        assertEquals(Money.ZERO, Interest.amount(Money(30000), 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `refuses more than 100 percent`() {
        Interest.amount(Money(100), 10_001)
    }

    @Test
    fun `formats for the field and for the database`() {
        val br = Locale.forLanguageTag("pt-BR")
        assertEquals("10", Interest.formatPercent(1000, br))
        assertEquals("2,5", Interest.formatPercent(250, br))
        assertEquals("3,75", Interest.formatPercent(375, br))
        assertEquals("2.5", Interest.formatPercent(250, Locale.ENGLISH))
        assertEquals("10.00", Interest.toDecimal(1000).toString())
        assertEquals("2.50", Interest.toDecimal(250).toString())
        assertEquals("0.00", Interest.toDecimal(0).toString())
    }

    @Test
    fun `a purchase splits its total into items and interest`() {
        val purchase = Purchase(
            id = "p",
            customerId = "c",
            purchaseDate = LocalDate.of(2026, 12, 1),
            paymentType = PaymentType.INSTALLMENTS,
            installmentCount = 3,
            total = Money(33000),
            source = PurchaseSource.APP,
            canceledAt = null,
            notes = null,
            items = emptyList(),
            installments = emptyList(),
            interestBasisPoints = 1000,
            interest = Money(3000),
        )
        assertEquals(Money(30000), purchase.subtotal)
        assertEquals(true, purchase.hasInterest)
    }
}
