package br.vendas.app.data.demo

import br.vendas.app.data.PurchaseHasPaymentsException
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.domain.PaymentType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

/** The demo mode follows the same editing rules as public.update_purchase (see supabase/tests/purchases.test.mjs). */
class DemoEditPurchaseTest {

    private val repository = DemoRepository()
    private val date = LocalDate.of(2026, 12, 1)

    private fun sale(customerId: String, vararg items: Pair<String, Int>, count: Int = 1, interest: Int = 0) = NewPurchase(
        customerId = customerId,
        items = items.map { NewPurchaseItem(it.first, it.second) },
        installmentCount = count,
        purchaseDate = date,
        firstDueDate = null,
        notes = null,
        interestBasisPoints = interest,
    )

    @Test
    fun `interest is added on installments and dropped on cash, as in purchases_test_mjs`() = runBlocking {
        val ana = repository.createCustomer(CustomerInput("Ana Teste", "+5521900009999", null))
        val bloco = repository.createProduct("Bloco teste", Money(2000))
        val id = repository.createPurchase(sale(ana.id, bloco.id to 3, count = 2, interest = 1000))

        repository.purchase(id).let {
            assertEquals(Money(600), it.interest)
            assertEquals(Money(6600), it.total)
            assertEquals(Money(6000), it.subtotal)
        }

        repository.updatePurchase(id, sale(ana.id, bloco.id to 2, count = 2, interest = 1000))
        repository.purchase(id).let {
            assertEquals(Money(4400), it.total)
            assertEquals(listOf(Money(2200), Money(2200)), it.installments.map { installment -> installment.amount })
        }

        repository.updatePurchase(id, sale(ana.id, bloco.id to 2, count = 1, interest = 1000))
        repository.purchase(id).let {
            assertEquals(0, it.interestBasisPoints)
            assertEquals(Money.ZERO, it.interest)
            assertEquals(Money(4000), it.total)
        }
    }

    @Test
    fun `a cash sale becomes installments and kept items keep their price`() = runBlocking {
        val ana = repository.createCustomer(CustomerInput("Ana Teste", "+5521900001111", null))
        val bloco = repository.createProduct("Bloco teste", Money(2000))
        val caneta = repository.createProduct("Caneta teste", Money(500))
        val id = repository.createPurchase(sale(ana.id, bloco.id to 1))
        repository.updateProduct(bloco.id, bloco.name, Money(2500), active = true)

        repository.updatePurchase(id, sale(ana.id, bloco.id to 2, caneta.id to 1, count = 3))

        val purchase = repository.purchase(id)
        assertEquals(PaymentType.INSTALLMENTS, purchase.paymentType)
        assertEquals(Money(4500), purchase.total)
        assertEquals(listOf(Money(1500), Money(1500), Money(1500)), purchase.installments.map { it.amount })
        assertEquals(LocalDate.of(2027, 1, 1), purchase.installments.first().dueDate)
        assertEquals(Money(2000), purchase.items.first { it.productId == bloco.id }.unitPrice)
    }

    @Test
    fun `with a payment only the date and the note change`() = runBlocking {
        val ana = repository.createCustomer(CustomerInput("Ana Teste", "+5521900002222", null))
        val bloco = repository.createProduct("Bloco teste", Money(2000))
        val id = repository.createPurchase(sale(ana.id, bloco.id to 3, count = 3))
        repository.registerPayment(NewPayment(ana.id, Money(1000), date, purchaseId = id))

        assertThrows(PurchaseHasPaymentsException::class.java) {
            runBlocking { repository.updatePurchase(id, sale(ana.id, bloco.id to 4, count = 3)) }
        }

        repository.updatePurchaseDetails(id, date.minusDays(1), notes = "Entregue")
        val purchase = repository.purchase(id)
        assertEquals(date.minusDays(1), purchase.purchaseDate)
        assertEquals("Entregue", purchase.notes)
        assertEquals(Money(6000), purchase.total)
        assertEquals(Money(1000), purchase.paidAmount)
    }

    @Test
    fun `installments can become cash again`() = runBlocking {
        val ana = repository.createCustomer(CustomerInput("Ana Teste", "+5521900003333", null))
        val bloco = repository.createProduct("Bloco teste", Money(2000))
        val id = repository.createPurchase(sale(ana.id, bloco.id to 2, count = 2))

        repository.updatePurchase(id, sale(ana.id, bloco.id to 1))

        val purchase = repository.purchase(id)
        assertEquals(PaymentType.CASH, purchase.paymentType)
        assertEquals(emptyList<Any>(), purchase.installments)
        assertNull(purchase.notes)
    }
}
