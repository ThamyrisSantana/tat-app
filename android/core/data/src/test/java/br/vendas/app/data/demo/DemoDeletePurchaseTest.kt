package br.vendas.app.data.demo

import br.vendas.app.data.PurchaseHasPaymentsException
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

/** The demo mode follows the same rules as public.delete_purchase (see supabase/tests/purchases.test.mjs). */
class DemoDeletePurchaseTest {

    private val repository = DemoRepository()
    private val date = LocalDate.of(2026, 12, 1)

    private fun sale(customerId: String, productId: String, count: Int) = NewPurchase(
        customerId = customerId,
        items = listOf(NewPurchaseItem(productId, 3)),
        installmentCount = count,
        purchaseDate = date,
        firstDueDate = null,
        notes = null,
    )

    @Test
    fun `a sale without payments disappears`() = runBlocking {
        val ana = repository.createCustomer(CustomerInput("Ana Teste", "+5521900004444", null))
        val bloco = repository.createProduct("Bloco teste", Money(2000))
        val id = repository.createPurchase(sale(ana.id, bloco.id, count = 3))

        repository.deletePurchase(id)

        assertFalse(repository.purchasesOfCustomer(ana.id).any { it.id == id })
    }

    @Test
    fun `a canceled sale can be deleted`() = runBlocking {
        val ana = repository.createCustomer(CustomerInput("Ana Teste", "+5521900005555", null))
        val bloco = repository.createProduct("Bloco teste", Money(2000))
        val id = repository.createPurchase(sale(ana.id, bloco.id, count = 1))
        repository.cancelPurchase(id)

        repository.deletePurchase(id)

        assertFalse(repository.purchasesOfCustomer(ana.id).any { it.id == id })
    }

    @Test
    fun `a sale with payments is kept until they are removed`() = runBlocking {
        val ana = repository.createCustomer(CustomerInput("Ana Teste", "+5521900006666", null))
        val bloco = repository.createProduct("Bloco teste", Money(2000))
        val id = repository.createPurchase(sale(ana.id, bloco.id, count = 3))
        val paymentId = repository.registerPayment(NewPayment(ana.id, Money(1000), date, purchaseId = id))

        assertThrows(PurchaseHasPaymentsException::class.java) {
            runBlocking { repository.deletePurchase(id) }
        }
        assertEquals(Money(6000), repository.purchase(id).total)

        repository.deletePayment(paymentId)
        repository.deletePurchase(id)
        assertFalse(repository.purchasesOfCustomer(ana.id).any { it.id == id })
    }
}
