package br.vendas.app.data.demo

import br.vendas.app.data.CustomerHasOpenBalanceException
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The demo mode follows the same rules as public.anonymize_customer (see supabase/tests/privacy.test.mjs). */
class DemoAnonymizeCustomerTest {

    private val repository = DemoRepository()
    private val date = LocalDate.of(2026, 12, 1)

    private suspend fun anaWithSale(phone: String, count: Int = 2): Pair<String, String> {
        val ana = repository.createCustomer(CustomerInput("Ana Lima", phone, "Rua das Flores, 10"))
        val bloco = repository.createProduct("Bloco anônimo $phone", Money(3000))
        val sale = repository.createPurchase(
            NewPurchase(ana.id, listOf(NewPurchaseItem(bloco.id, 2)), count, date, firstDueDate = null, notes = "Entregar na casa da mãe"),
        )
        return ana.id to sale
    }

    @Test
    fun `refused while an installment is open`() = runBlocking {
        val (ana, _) = anaWithSale("+5521900007001")

        assertThrows(CustomerHasOpenBalanceException::class.java) {
            runBlocking { repository.anonymizeCustomer(ana) }
        }
        assertEquals("Ana Lima", repository.customer(ana).name)
    }

    @Test
    fun `paid off - name, number and notes are gone and amounts stay`() = runBlocking {
        val (ana, sale) = anaWithSale("+5521900007002")
        repository.registerPayment(NewPayment(ana, Money(3000), date, notes = "Pix da Ana"))
        repository.registerPayment(NewPayment(ana, Money(3000), date))
        val totalBefore = repository.purchase(sale).total

        repository.anonymizeCustomer(ana)

        val customer = repository.customer(ana)
        assertEquals(Customer.ANONYMIZED_NAME, customer.name)
        assertEquals("", customer.phone)
        assertNull(customer.notes)
        assertTrue(customer.isAnonymized)
        assertFalse(repository.customerBalances().any { it.customerId == ana })
        assertNull(repository.purchase(sale).notes)
        assertTrue(repository.paymentsOfCustomer(ana).all { it.notes == null })
        assertEquals(2, repository.paymentsOfCustomer(ana).size)
        assertEquals(totalBefore, repository.purchase(sale).total)
        assertEquals(2, repository.purchase(sale).installments.size)
    }

    @Test
    fun `the number is free again for a new customer`() = runBlocking {
        val (ana, sale) = anaWithSale("+5521900007003")
        repository.cancelPurchase(sale)

        repository.anonymizeCustomer(ana)

        assertTrue(repository.createCustomer(CustomerInput("Bia", "+5521900007003", null)).id.isNotEmpty())
    }
}
