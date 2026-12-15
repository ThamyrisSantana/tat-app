package br.vendas.app.data

import br.vendas.app.domain.InstallmentNotOpenException
import br.vendas.app.domain.PaymentExceedsOpenAmountException
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant

/** Where the queue is kept: a Room table in the app, a list in tests. Order is the order of [add]. */
interface PendingStore {
    suspend fun load(): List<PendingOperation>
    suspend fun add(operation: PendingOperation)
    suspend fun markRefused(id: String, refusal: Refusal)
    suspend fun remove(id: String)
    suspend fun clear()
}

/** How a [PendingQueue.flush] ended. */
data class FlushResult(
    val sent: Int,
    /** Something is still waiting because the connection (or the server) failed; try again later. */
    val waitingToRetry: Boolean,
    /** The write the server refused in this flush, with its error, if any. */
    val refused: Pair<String, Throwable>? = null,
)

/**
 * Sales and payments saved on the phone, sent to the server oldest first, one at a time
 * (docs/adr/0009-offline-writes.md). A write leaves the queue only when the server confirmed it.
 *
 * - A network failure (or a server error worth retrying) stops the flush and keeps everything.
 * - A refusal marks the write and stops the flush: later writes may depend on it (a payment on a
 *   sale), so they wait until the seller discards it.
 */
class PendingQueue(private val store: PendingStore) {

    /** Guards [operations] and the store. Never held during a network call. */
    private val state = Mutex()

    /** One flush at a time, and lets [removeIfNotSent] wait for a write being sent. */
    private val sending = Mutex()

    private var loaded = false
    private val _operations = MutableStateFlow<List<PendingOperation>>(emptyList())

    /** The queue, oldest first; empty until the first call loads it. */
    val operations: StateFlow<List<PendingOperation>> = _operations.asStateFlow()

    suspend fun current(): List<PendingOperation> = state.withLock { loadedOperations() }

    suspend fun add(write: PendingWrite, now: Instant = Instant.now()) = state.withLock {
        // Loaded before adding, so a first add does not read the new row back as well.
        val before = loadedOperations()
        val operation = PendingOperation(write, now)
        store.add(operation)
        _operations.value = before + operation
    }

    /**
     * Takes [id] out of the queue if it was not sent, waiting for a flush that may be sending it.
     * Returns false when the server already has it (the caller must undo it there).
     */
    suspend fun removeIfNotSent(id: String): Boolean = sending.withLock { remove(id) }

    /** Discards a refused write so the ones after it can go. */
    suspend fun discard(id: String) {
        remove(id)
    }

    suspend fun clear() = sending.withLock {
        state.withLock {
            store.clear()
            _operations.value = emptyList()
            loaded = true
        }
    }

    /** Sends the queue in order with [send] until it is empty, a write must wait, or one is refused. */
    suspend fun flush(send: suspend (PendingWrite) -> Unit): FlushResult = sending.withLock {
        var sent = 0
        var result: FlushResult? = null
        while (result == null) {
            val next = state.withLock { loadedOperations().firstOrNull() }
            if (next == null || next.refusal != null) {
                result = FlushResult(sent, waitingToRetry = false)
                continue
            }
            val error = trySend(send, next.write)
            when {
                error == null -> {
                    remove(next.write.id)
                    sent++
                }
                error.isRetryable() -> result = FlushResult(sent, waitingToRetry = true)
                else -> {
                    markRefused(next.write.id, error.toRefusal())
                    result = FlushResult(sent, waitingToRetry = false, refused = next.write.id to error)
                }
            }
        }
        result
    }

    /** The error [send] failed with, or null when the server took it. A cancellation is not an error: it goes on up. */
    private suspend fun trySend(send: suspend (PendingWrite) -> Unit, write: PendingWrite): Throwable? =
        runCatching { send(write) }.exceptionOrNull()?.also { if (it is CancellationException) throw it }

    private suspend fun markRefused(id: String, refusal: Refusal) = state.withLock {
        store.markRefused(id, refusal)
        _operations.value = loadedOperations().map { if (it.write.id == id) it.copy(refusal = refusal) else it }
    }

    private suspend fun remove(id: String): Boolean = state.withLock {
        val before = loadedOperations()
        if (before.none { it.write.id == id }) return@withLock false
        store.remove(id)
        _operations.value = before.filterNot { it.write.id == id }
        true
    }

    /** Call with [state] held. */
    private suspend fun loadedOperations(): List<PendingOperation> {
        if (!loaded) {
            _operations.value = store.load()
            loaded = true
        }
        return _operations.value
    }
}

private const val NOT_FOUND = 404
private const val SERVER_ERROR = 500

/** Unauthorized and forbidden (an expired session), request timeout, too many requests. */
private val RETRY_STATUS = setOf(401, 403, 408, 429)

/**
 * True when sending again later can work: no connection, or the server could not answer now
 * (5xx, rate limit, an expired session that the next sign-in refreshes). Anything else is a refusal.
 */
fun Throwable.isRetryable(): Boolean =
    isNetworkError() || (this is RestException && (statusCode >= SERVER_ERROR || statusCode in RETRY_STATUS))

private fun Throwable.toRefusal(): Refusal = when (this) {
    is PaymentExceedsOpenAmountException -> Refusal.PAYMENT_EXCEEDS_OPEN_AMOUNT
    is InstallmentNotOpenException -> Refusal.INSTALLMENT_NOT_OPEN
    is NotFoundException -> Refusal.NOT_FOUND
    is RestException -> if (statusCode == NOT_FOUND) Refusal.NOT_FOUND else Refusal.OTHER
    else -> Refusal.OTHER
}
