package br.vendas.app.ui.purchases

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UnsavedSaleTest {

    private val today = LocalDate.of(2026, 12, 3)

    private fun unsaved(
        cartIsEmpty: Boolean = true,
        notes: String = "",
        onInstallments: Boolean = false,
        purchaseDate: LocalDate = today,
        customFirstDueDate: LocalDate? = null,
    ) = hasUnsavedSale(cartIsEmpty, notes, onInstallments, purchaseDate, customFirstDueDate, today)

    @Test
    fun `an untouched sale leaves without asking`() {
        assertFalse(unsaved())
    }

    @Test
    fun `blank notes do not count`() {
        assertFalse(unsaved(notes = "   "))
    }

    @Test
    fun `products, notes, installments or changed dates ask first`() {
        assertTrue(unsaved(cartIsEmpty = false))
        assertTrue(unsaved(notes = "Entregar sexta"))
        assertTrue(unsaved(onInstallments = true))
        assertTrue(unsaved(purchaseDate = today.minusDays(2)))
        assertTrue(unsaved(customFirstDueDate = today.plusDays(10)))
    }
}
