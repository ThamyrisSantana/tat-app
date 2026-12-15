package br.vendas.app.data

import br.vendas.app.domain.Customer
import br.vendas.app.domain.InstallmentNotOpenException
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.domain.PaymentExceedsOpenAmountException
import br.vendas.app.domain.Product
import br.vendas.app.testing.FakePendingSender
import br.vendas.app.testing.FakeSalesDao
import br.vendas.app.testing.FakeSalesRemote
import br.vendas.app.testing.InMemoryPendingStore
import br.vendas.app.testing.fixedClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Sales and payments without internet, end to end through the repository (docs/adr/0009-offline-writes.md). */
class OfflineFirstRepositoryTest {

    private val day = LocalDate.of(2026, 12, 7)
    private val server = FakeSalesRemote(
        SalesSnapshot(
            customers = listOf(CustomerRecord(Customer("ana", "Ana", "+5527999990000", null), active = true)),
            products = listOf(Product("bloco", "Bloco", Money(3000), active = true)),
            purchases = emptyList(),
        ),
    )
    private val store = InMemoryPendingStore()
    private val sender = FakePendingSender()
    private val repository = OfflineFirstRepository(server, FakeSalesDao(), PendingQueue(store), sender, fixedClock(day))

    private val sale = NewPurchase("ana", listOf(NewPurchaseItem("bloco", 1)), 3, day, null, null)

    /** Loads the copy while online, then loses the connection. */
    private suspend fun goOffline() {
        repository.snapshot()
        server.online = false
        repository.refresh()
        assertTrue(repository.syncStatus.value.offline)
    }

    @Test
    fun onlineASaleGoesStraightToTheServer() = runTest {
        repository.snapshot()

        val id = repository.createPurchase(sale)

        assertEquals(listOf(id), server.data.purchases.map { it.id })
        assertTrue(repository.pendingWrites.value.isEmpty())
        assertEquals(Money(3000), repository.purchase(id).total)
    }

    @Test
    fun offlineASaleIsKeptShownAndSentWhenTheConnectionReturns() = runTest {
        goOffline()

        val id = repository.createPurchase(sale)

        // Saved without waiting for the network, shown at once, and handed to WorkManager.
        assertTrue(server.writeCalls.isEmpty())
        assertEquals(Money(3000), repository.customerBalance("ana").openAmount)
        assertEquals(1, repository.pendingWrites.value.size)
        assertEquals(1, sender.scheduled)

        server.online = true
        val result = repository.sendPending()

        assertEquals(1, result.sent)
        assertEquals(listOf(id), server.data.purchases.map { it.id })
        assertTrue(repository.pendingWrites.value.isEmpty())
        assertEquals(Money(3000), repository.customerBalance("ana").openAmount)
    }

    @Test
    fun aPaymentOnASaleMadeOfflineFollowsIt() = runTest {
        goOffline()
        val saleId = repository.createPurchase(sale)
        repository.registerPayment(NewPayment("ana", Money(1000), day, purchaseId = saleId))
        assertEquals(Money(2000), repository.customerBalance("ana").openAmount)

        server.online = true
        repository.sendPending()

        assertEquals(1, server.data.payments.size)
        assertEquals(Money(2000), repository.customerBalance("ana").openAmount)
    }

    @Test
    fun aWriteWhoseAnswerWasLostIsRecordedOnce() = runTest {
        repository.snapshot()
        server.loseNextAnswer = true

        val id = repository.createPurchase(sale)

        // The server has it, but the phone does not know: it stays queued and is sent again.
        assertEquals(1, repository.pendingWrites.value.size)
        repository.sendPending()

        assertEquals(listOf(id, id), server.writeCalls)
        assertEquals(1, server.data.purchases.size)
        assertTrue(repository.pendingWrites.value.isEmpty())
    }

    @Test
    fun aRefusalOfTheWriteBeingSavedIsShownOnTheFormAndNotQueued() = runTest {
        repository.snapshot()
        repository.createPurchase(sale)
        server.refuseNext = PaymentExceedsOpenAmountException(null)

        val error = runCatching { repository.registerPayment(NewPayment("ana", Money(1000), day)) }.exceptionOrNull()

        assertTrue(error is PaymentExceedsOpenAmountException)
        assertTrue(repository.pendingWrites.value.isEmpty())
        assertTrue(server.data.payments.isEmpty())
    }

    @Test
    fun offlineTickedInstallmentsArePaidAloneAndSentAsOnePayment() = runTest {
        goOffline()
        val saleId = repository.createPurchase(sale)
        val (first, second, third) = repository.purchase(saleId).installments

        repository.registerPayment(NewPayment("ana", Money(2000), day, installmentIds = listOf(third.id, first.id)))

        val shown = repository.purchase(saleId).installments
        assertEquals(listOf(Money(1000), Money(0), Money(1000)), shown.map { it.paidAmount })
        server.online = true
        repository.sendPending()
        assertEquals(1, server.data.payments.size)
        assertEquals(setOf(first.id, third.id), server.data.payments.single().allocations.map { it.installmentId }.toSet())
        assertEquals(Money(0), repository.purchase(saleId).installments.first { it.id == second.id }.paidAmount)
    }

    @Test
    fun aPaymentTickedOnASaleStillInTheQueueIsSentWithTheServersInstallmentIds() = runTest {
        server.ownInstallmentIds = true
        goOffline()
        val saleId = repository.createPurchase(sale)
        val third = repository.purchase(saleId).installments.last()
        repository.registerPayment(NewPayment("ana", Money(1000), day, installmentIds = listOf(third.id)))

        server.online = true
        val result = repository.sendPending()

        assertEquals(2, result.sent)
        val onServer = server.data.purchases.single().installments
        assertEquals(listOf(onServer.last().id), server.data.payments.single().allocations.map { it.installmentId })
        assertEquals(listOf(Money(0), Money(0), Money(1000)), repository.purchase(saleId).installments.map { it.paidAmount })
    }

    @Test
    fun aTickedInstallmentThatIsNotOpenIsRefusedBeforeQueueing() = runTest {
        repository.snapshot()
        val saleId = repository.createPurchase(sale)
        val first = repository.purchase(saleId).installments.first()
        repository.registerPayment(NewPayment("ana", Money(1000), day, installmentIds = listOf(first.id)))

        val error = runCatching {
            repository.registerPayment(NewPayment("ana", Money(1000), day, installmentIds = listOf(first.id)))
        }.exceptionOrNull()

        assertTrue(error is InstallmentNotOpenException)
        assertEquals(1, server.data.payments.size)
    }

    @Test
    fun aRefusalWhileSendingLaterWaitsForTheSeller() = runTest {
        goOffline()
        val saleId = repository.createPurchase(sale)
        server.online = true
        server.refuseNext = PaymentExceedsOpenAmountException(null)

        repository.sendPending()

        val refused = repository.pendingWrites.value.single()
        assertEquals(Refusal.PAYMENT_EXCEEDS_OPEN_AMOUNT, refused.refusal)
        // Not on screen any more, and nothing is discarded until she says so.
        assertTrue(repository.snapshot().purchases.none { it.id == saleId })

        repository.discardPendingWrite(saleId)
        assertTrue(repository.pendingWrites.value.isEmpty())
    }

    @Test
    fun undoingAPaymentStillQueuedNeverReachesTheServer() = runTest {
        repository.snapshot()
        repository.createPurchase(sale)
        server.online = false
        repository.refresh()
        val paymentId = repository.registerPayment(NewPayment("ana", Money(1000), day))

        repository.deletePayment(paymentId)

        assertTrue(server.deletedPayments.isEmpty())
        assertTrue(repository.pendingWrites.value.isEmpty())
        assertEquals(Money(3000), repository.customerBalance("ana").openAmount)
    }

    @Test
    fun undoingAPaymentAlreadySentUndoesItOnTheServer() = runTest {
        repository.snapshot()
        repository.createPurchase(sale)
        val paymentId = repository.registerPayment(NewPayment("ana", Money(1000), day))

        repository.deletePayment(paymentId)

        assertEquals(listOf(paymentId), server.deletedPayments)
    }

    @Test
    fun aQueuedSaleCanBeDeletedButNotEdited() = runTest {
        goOffline()
        val id = repository.createPurchase(sale)

        val edit = runCatching { repository.updatePurchaseDetails(id, day, "nota") }.exceptionOrNull()
        assertTrue(edit is WaitingToBeSentException)
        val cancel = runCatching { repository.cancelPurchase(id) }.exceptionOrNull()
        assertTrue(cancel is WaitingToBeSentException)

        repository.deletePurchase(id)
        assertTrue(repository.pendingWrites.value.isEmpty())
        assertTrue(repository.snapshot().purchases.isEmpty())
    }

    @Test
    fun aQueuedSaleWithAQueuedPaymentCannotBeDeleted() = runTest {
        goOffline()
        val id = repository.createPurchase(sale)
        repository.registerPayment(NewPayment("ana", Money(1000), day, purchaseId = id))

        val error = runCatching { repository.deletePurchase(id) }.exceptionOrNull()

        assertTrue(error is PurchaseHasPaymentsException)
    }

    @Test
    fun signingOutErasesTheQueueAndStopsTheSending() = runTest {
        goOffline()
        repository.createPurchase(sale)

        repository.clearLocalData()

        assertTrue(repository.pendingWrites.value.isEmpty())
        assertTrue(store.rows.isEmpty())
        assertEquals(1, sender.cancelled)
    }

    @Test
    fun writesLeftFromBeforeAreSentOnceOnline() = runTest {
        goOffline()
        repository.createPurchase(sale)
        val scheduledWhileOffline = sender.scheduled

        server.online = true
        repository.refresh()

        assertTrue(sender.scheduled > scheduledWhileOffline)
        assertFalse(repository.syncStatus.value.offline)
        assertNull(repository.pendingWrites.value.single().refusal)
    }
}
