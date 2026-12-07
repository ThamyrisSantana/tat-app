package br.vendas.app.data

import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.PaymentExceedsOpenAmountException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

/** The offline queue's order, retry and refusal rules (docs/adr/0009-offline-writes.md). */
class PendingQueueTest {

    /** The queue as kept in Room, in a list: what survives the app being closed. */
    private class ListStore : PendingStore {
        val rows = mutableListOf<PendingOperation>()
        override suspend fun load() = rows.toList()
        override suspend fun add(operation: PendingOperation) {
            rows += operation
        }
        override suspend fun markRefused(id: String, refusal: Refusal) {
            rows.replaceAll { if (it.write.id == id) it.copy(refusal = refusal) else it }
        }
        override suspend fun remove(id: String) {
            rows.removeAll { it.write.id == id }
        }
        override suspend fun clear() = rows.clear()
    }

    /** A server that records what it receives once per id, as the SQL functions do with p_id. */
    private class Server {
        val recorded = linkedMapOf<String, PendingWrite>()
        var online = true
        var refuse: Exception? = null
        var calls = 0

        suspend fun send(write: PendingWrite) {
            calls++
            if (!online) throw IOException("no connection")
            refuse?.let { throw it }
            recorded.putIfAbsent(write.id, write)
        }
    }

    private val day = LocalDate.of(2026, 12, 7)
    private fun payment(id: String, cents: Long = 1000) = PendingPayment(id, NewPayment("ana", Money(cents), day))

    private val store = ListStore()
    private val queue = PendingQueue(store)
    private val server = Server()

    @Test
    fun sendsOldestFirstAndEmptiesTheQueue() = runTest {
        queue.add(payment("a"), Instant.parse("2026-12-07T10:00:00Z"))
        queue.add(payment("b"), Instant.parse("2026-12-07T10:01:00Z"))

        val result = queue.flush(server::send)

        assertEquals(listOf("a", "b"), server.recorded.keys.toList())
        assertEquals(2, result.sent)
        assertFalse(result.waitingToRetry)
        assertTrue(queue.current().isEmpty())
        assertTrue(store.rows.isEmpty())
    }

    @Test
    fun offlineKeepsEverythingForLater() = runTest {
        queue.add(payment("a"))
        server.online = false

        val result = queue.flush(server::send)

        assertTrue(result.waitingToRetry)
        assertEquals(0, result.sent)
        assertEquals(listOf("a"), store.rows.map { it.write.id })
        assertNull(store.rows.single().refusal)
    }

    @Test
    fun aPaymentSentTwiceAfterALostAnswerIsRecordedOnce() = runTest {
        queue.add(payment("a"))
        // The server records it, but the answer never reaches the phone.
        var first = true
        queue.flush { write ->
            server.send(write)
            if (first) {
                first = false
                throw IOException("answer lost")
            }
        }
        assertEquals(listOf("a"), store.rows.map { it.write.id })

        // Back online, the same id goes again; the server ignores it the second time.
        queue.flush(server::send)

        assertEquals(2, server.calls)
        assertEquals(1, server.recorded.size)
        assertTrue(queue.current().isEmpty())
    }

    @Test
    fun aRefusalIsKeptAndBlocksTheWritesAfterIt() = runTest {
        queue.add(payment("a"))
        queue.add(payment("b"))
        server.refuse = PaymentExceedsOpenAmountException(null)

        val result = queue.flush(server::send)

        assertEquals("a", result.refused?.first)
        assertEquals(Refusal.PAYMENT_EXCEEDS_OPEN_AMOUNT, store.rows.first().refusal)
        assertEquals(1, server.calls)

        // Not sent again by itself, and "b" keeps waiting behind it.
        server.refuse = null
        queue.flush(server::send)
        assertEquals(1, server.calls)
        assertEquals(listOf("a", "b"), queue.current().map { it.write.id })

        // Once the seller discards it, the next one goes.
        queue.discard("a")
        queue.flush(server::send)
        assertEquals(listOf("b"), server.recorded.keys.toList())
        assertTrue(queue.current().isEmpty())
    }

    @Test
    fun undoBeforeSendingTakesItOutOfTheQueue() = runTest {
        queue.add(payment("a"))

        assertTrue(queue.removeIfNotSent("a"))
        queue.flush(server::send)

        assertEquals(0, server.calls)
    }

    @Test
    fun undoAfterSendingTellsTheCallerToUndoOnTheServer() = runTest {
        queue.add(payment("a"))
        queue.flush(server::send)

        assertFalse(queue.removeIfNotSent("a"))
    }

    @Test
    fun theQueueComesBackAfterTheAppIsClosed() = runTest {
        queue.add(payment("a"))
        queue.add(payment("b"))

        val reopened = PendingQueue(store)

        assertEquals(listOf("a", "b"), reopened.current().map { it.write.id })
    }

    @Test
    fun clearEmptiesTheQueue() = runTest {
        queue.add(payment("a"))
        queue.clear()
        assertTrue(queue.current().isEmpty())
        assertTrue(store.rows.isEmpty())
    }
}
