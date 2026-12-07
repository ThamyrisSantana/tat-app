package br.vendas.app.ui.payments

import org.junit.Assert.assertEquals
import org.junit.Test

class JoinNumbersTest {

    private fun join(vararg numbers: Int) = joinNumbers(numbers.toList(), " e ") { from, to -> "$from a $to" }

    @Test
    fun `one or two numbers are listed`() {
        assertEquals("3", join(3))
        assertEquals("3 e 4", join(4, 3))
    }

    @Test
    fun `three or more in a row become a range`() {
        assertEquals("3 a 5", join(5, 3, 4))
        assertEquals("2 a 12", join(*(2..12).toList().toIntArray()))
    }

    @Test
    fun `gaps are listed one by one and repeats once`() {
        assertEquals("1, 3 e 5", join(1, 3, 5))
        assertEquals("2 e 3", join(2, 3, 3))
    }
}
