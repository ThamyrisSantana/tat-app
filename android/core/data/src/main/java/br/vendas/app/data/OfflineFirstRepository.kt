package br.vendas.app.data

import br.vendas.app.data.local.SalesDao
import br.vendas.app.data.local.SyncInfoEntity
import br.vendas.app.data.local.toLocalData
import br.vendas.app.data.local.toSnapshot
import br.vendas.app.data.supabase.RemoteChanges
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.InstallmentNotOpenException
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PaymentExceedsOpenAmountException
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseSource
import br.vendas.app.domain.sum
import br.vendas.app.domain.today
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/**
 * Reads come from the copy saved on the phone, refreshed from Supabase when it
 * is older than [STALE_AFTER_MS], downloading only what changed since the last
 * sync. Without internet the saved copy is shown and [syncStatus] says so.
 *
 * New sales and payments go into [queue] with an id made on the phone and are shown at once on
 * top of the copy; they are sent right away when online, or later by [SendPendingWorker]
 * (docs/adr/0009-offline-writes.md). Every other write goes to Supabase first (it fails offline),
 * then the copy is refreshed.
 */
class OfflineFirstRepository @Inject constructor(
    private val remote: SalesRemote,
    private val dao: SalesDao,
    private val queue: PendingQueue,
    private val sender: PendingSender,
    private val clock: Clock,
) : SalesRepository {

    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes.asStateFlow()

    private val _syncStatus = MutableStateFlow(SyncStatus())
    override val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val syncMutex = Mutex()
    private var lastAttemptMs = 0L

    /** The saved copy, loaded from the database once and then kept up to date by [sync]. */
    @Volatile
    private var cached: SalesSnapshot? = null

    /** The last copy with the queue applied, reused while neither changes. */
    @Volatile
    private var withQueue: Triple<SalesSnapshot, List<PendingOperation>, SalesSnapshot>? = null

    private val _pendingWrites = MutableStateFlow<List<PendingWriteInfo>>(emptyList())
    override val pendingWrites: StateFlow<List<PendingWriteInfo>> = _pendingWrites.asStateFlow()

    @Volatile
    private var pendingPublished = false

    /** Pull to refresh downloads everything, so the seller can always get a clean copy. */
    override suspend fun refresh() {
        sync(force = true, full = true)
        _changes.update { it + 1 }
    }

    override suspend fun clearLocalData() {
        // Unsent writes exist only on the phone; the app warns before signing out with any.
        sender.cancel()
        queue.clear()
        _pendingWrites.value = emptyList()
        syncMutex.withLock {
            dao.clearAll()
            cached = null
            lastAttemptMs = 0L
            _syncStatus.value = SyncStatus()
        }
    }

    override suspend fun snapshot(): SalesSnapshot {
        sync(force = false)
        if (!pendingPublished) publishPending()
        return currentSnapshot()
    }

    /** The saved copy with the writes still in the queue applied on top. */
    private suspend fun currentSnapshot(): SalesSnapshot {
        val base = cached ?: dao.load().toSnapshot().also { cached = it }
        val operations = queue.current()
        val saved = withQueue
        return when {
            operations.isEmpty() -> base
            saved != null && saved.first === base && saved.second == operations -> saved.third
            else -> base.withPending(operations).also { withQueue = Triple(base, operations, it) }
        }
    }

    private suspend fun publishPending() {
        pendingPublished = true
        _pendingWrites.value = pendingInfo(queue.current(), currentSnapshot())
    }

    override suspend fun customerBalances(): List<CustomerBalance> = snapshot().customerBalances(clock.today())

    override suspend fun customer(id: String): Customer = snapshot().customer(id)

    override suspend fun customerBalance(id: String): CustomerBalance = snapshot().customerBalance(id, clock.today())

    override suspend fun products(includeInactive: Boolean): List<Product> = snapshot().products(includeInactive)

    override suspend fun purchasesOfCustomer(customerId: String): List<Purchase> = snapshot().purchasesOf(customerId)

    override suspend fun purchase(id: String): Purchase = snapshot().purchase(id)

    override suspend fun openInstallmentsDueUntil(until: LocalDate): List<OpenInstallment> =
        snapshot().openInstallmentsDueUntil(until)

    override suspend fun createCustomer(input: CustomerInput): Customer = write { remote.createCustomer(input) }

    override suspend fun updateCustomer(id: String, input: CustomerInput) = write { remote.updateCustomer(id, input) }

    override suspend fun deactivateCustomer(id: String) = write { remote.deactivateCustomer(id) }

    override suspend fun anonymizeCustomer(id: String) = write { remote.anonymizeCustomer(id) }

    override suspend fun createProduct(name: String, price: Money): Product = write { remote.createProduct(name, price) }

    override suspend fun updateProduct(id: String, name: String, price: Money, active: Boolean) =
        write { remote.updateProduct(id, name, price, active) }

    /** Checked here too, so a sale still waiting in the queue also keeps its product. */
    override suspend fun deleteProduct(id: String) {
        if (snapshot().productInUse(id)) throw ProductInUseException()
        write { remote.deleteProduct(id) }
    }

    override suspend fun createPurchase(input: NewPurchase): String {
        val id = newId()
        // Same checks as the server (items, active products) before it goes into the queue.
        snapshot().buildPurchase(id, input, PurchaseSource.APP)
        queue.add(PendingSale(id, input))
        sendNow(id)
        return id
    }

    override suspend fun updatePurchase(purchaseId: String, input: NewPurchase) {
        ensureSent(purchaseId)
        write { remote.updatePurchase(purchaseId, input) }
    }

    override suspend fun updatePurchaseDetails(purchaseId: String, purchaseDate: LocalDate, notes: String?) {
        ensureSent(purchaseId)
        write { remote.updatePurchaseDetails(purchaseId, purchaseDate, notes) }
    }

    override suspend fun cancelPurchase(purchaseId: String) {
        ensureSent(purchaseId)
        write { remote.cancelPurchase(purchaseId) }
    }

    override suspend fun deletePurchase(purchaseId: String) {
        val operations = queue.current()
        if (operations.any { it.write.id == purchaseId }) {
            // Not on the server yet: deleting it is dropping it from the queue, as long as no
            // payment waiting in the queue goes to it (the same rule as for a sent sale).
            val purchase = currentSnapshot().purchases.firstOrNull { it.id == purchaseId }
            if (purchase?.hasPayments == true) throw PurchaseHasPaymentsException()
            if (queue.removeIfNotSent(purchaseId)) {
                afterQueueChange()
                return
            }
        }
        write { remote.deletePurchase(purchaseId) }
    }

    override suspend fun registerPayment(input: NewPayment): String {
        // Checked here too so the message can say how much is open; the server checks again.
        var candidates = snapshot().allocationCandidates(input.customerId, input.purchaseId)
        if (input.installmentIds.isNotEmpty()) {
            val chosen = input.installmentIds.toSet()
            candidates = candidates.filter { it.installmentId in chosen }
            if (candidates.size != chosen.size) throw InstallmentNotOpenException()
        }
        val open = candidates.map { it.remaining }.sum()
        if (input.amount > open) throw PaymentExceedsOpenAmountException(open)
        val id = newId()
        queue.add(PendingPayment(id, input))
        sendNow(id)
        return id
    }

    override suspend fun deletePayment(paymentId: String) {
        // Undo of a payment still in the queue: it never reaches the server. If it is being sent
        // right now, this waits for that and then removes it on the server instead.
        if (queue.removeIfNotSent(paymentId)) {
            afterQueueChange()
            return
        }
        write { remote.deletePayment(paymentId) }
    }

    override suspend fun discardPendingWrite(id: String) {
        queue.discard(id)
        afterQueueChange()
        // The writes after it were waiting for it.
        if (queue.current().isNotEmpty()) sender.schedule()
    }

    /**
     * Sends the queue, oldest first, and refreshes the copy when something went. Called after each
     * new sale or payment and by [SendPendingWorker]; schedules a retry when something must wait.
     */
    suspend fun sendPending(): FlushResult {
        val result = queue.flush(::send)
        if (result.waitingToRetry) sender.schedule()
        if (result.sent > 0) refreshQuietly()
        afterQueueChange()
        return result
    }

    private suspend fun send(write: PendingWrite) {
        when (write) {
            is PendingSale -> remote.createPurchase(write.input, write.id)
            is PendingPayment -> remote.registerPayment(withServerInstallmentIds(write.input), write.id)
        }
    }

    /**
     * Installments of a sale made offline get their ids on the phone ([installmentId]) and other
     * ids on the server. A payment that names them (ticked, or the one to pay first) while the sale
     * was still in the queue is sent with the server's ids: the queue goes in order, so the sale is
     * on the server by now, and a refresh brings its installments, found again by sale and number.
     * An id still not found is sent as it is, and the server refuses it (`installment_not_open`).
     *
     * @throws IOException when the refresh failed for lack of connection, so the payment is retried later.
     */
    private suspend fun withServerInstallmentIds(input: NewPayment): NewPayment {
        val named = (input.installmentIds + listOfNotNull(input.installmentId)).toSet()
        val known = currentSnapshot().purchases.flatMap { purchase -> purchase.installments.map { it.id } }.toSet()
        if (known.containsAll(named)) return input

        sync(force = true)
        if (_syncStatus.value.offline) throw IOException("No connection to look up the sale's installments")
        val serverIds = currentSnapshot().purchases.flatMap { purchase ->
            purchase.installments.map { installmentId(purchase.id, it.number) to it.id }
        }.toMap()
        return input.copy(
            installmentId = input.installmentId?.let { serverIds[it] ?: it },
            installmentIds = input.installmentIds.map { serverIds[it] ?: it },
        )
    }

    /**
     * Tries to send right away. Offline it only schedules the sending, so saving never waits for a
     * connection timeout. A refusal of this very write is thrown, as an online save always did,
     * and the write leaves the queue: the seller is still on the form and can fix it.
     */
    private suspend fun sendNow(id: String) {
        if (_syncStatus.value.offline) {
            sender.schedule()
            afterQueueChange()
            return
        }
        val refused = sendPending().refused ?: return
        if (refused.first == id) {
            queue.discard(id)
            afterQueueChange()
            throw refused.second
        }
    }

    /** A sale still in the queue can only be changed once the server has it. */
    private suspend fun ensureSent(purchaseId: String) {
        if (queue.current().any { it.write.id == purchaseId }) throw WaitingToBeSentException()
    }

    private suspend fun afterQueueChange() {
        publishPending()
        _changes.update { it + 1 }
    }

    private suspend fun refreshQuietly() {
        // The change is on the server; a failed refresh only means the copy catches up later.
        try {
            sync(force = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Ignored on purpose: the next read retries.
        }
    }

    override suspend fun paymentsOfCustomer(customerId: String): List<Payment> = snapshot().paymentsOf(customerId)

    override suspend fun paymentsOfPurchase(purchaseId: String): List<Payment> = snapshot().paymentsOfPurchase(purchaseId)

    private suspend fun <T> write(block: suspend () -> T): T {
        val result = block()
        refreshQuietly()
        _changes.update { it + 1 }
        return result
    }

    /**
     * Brings the local copy up to date: only what changed since the last sync, or everything when
     * the copy is new, [full] is asked for, a day has passed since the last full download, or the
     * server cannot sync incrementally yet. Network failures are tolerated when a copy exists;
     * other failures (and offline with no copy) are thrown.
     */
    private suspend fun sync(force: Boolean, full: Boolean = false) = syncMutex.withLock {
        val userId = remote.currentUserId()
        val saved = dao.syncInfo()
        // A copy left by another account (e.g. her session expired and someone else signed
        // in) is wiped before anything reads it, even offline.
        val belongsToSomeoneElse = saved != null && userId != null && saved.userId != userId
        if (belongsToSomeoneElse) {
            dao.clearAll()
            cached = null
            _syncStatus.value = SyncStatus()
        }

        val now = clock.millis()
        // Without a saved copy there is nothing to show, so always try again: skipping
        // would show an empty list instead of the error that stopped the last attempt.
        val hasCopy = saved != null && !belongsToSomeoneElse
        if (!force && hasCopy && now - lastAttemptMs < STALE_AFTER_MS) return@withLock
        lastAttemptMs = now

        val savedCopy = if (hasCopy) saved else null
        val lastSynced = savedCopy?.lastSyncedAt?.let(Instant::parse)
        try {
            val cursor = savedCopy?.cursor?.let(Instant::parse)
            val lastFull = savedCopy?.lastFullSyncAt?.let(Instant::parse)
            val fullIsDue = lastFull == null || Duration.between(lastFull, clock.instant()) > FULL_SYNC_EVERY
            val changed = if (!full && cursor != null && !fullIsDue) fetchChangesOrNull(cursor) else null
            val syncedAt = clock.instant()
            val before = if (savedCopy != null) cached ?: dao.load().toSnapshot() else null

            val fresh: SalesSnapshot
            val info: SyncInfoEntity
            if (changed != null && before != null) {
                fresh = before.withChanges(changed.changes)
                info = SyncInfoEntity(
                    lastSyncedAt = syncedAt.toString(),
                    userId = userId,
                    cursor = changed.cursor.toString(),
                    lastFullSyncAt = savedCopy?.lastFullSyncAt,
                )
            } else {
                val remoteCopy = remote.fetchSnapshot()
                fresh = remoteCopy.snapshot
                info = SyncInfoEntity(
                    lastSyncedAt = syncedAt.toString(),
                    userId = userId,
                    cursor = remoteCopy.cursor?.toString(),
                    lastFullSyncAt = syncedAt.toString(),
                )
            }
            if (fresh == before) dao.saveSyncInfo(info) else dao.replaceAll(fresh.toLocalData(), info)
            cached = fresh
            _syncStatus.value = SyncStatus(offline = false, lastSyncedAt = syncedAt)
            // Back online with writes left from before (the app was closed, or offline): send them.
            if (queue.operations.value.any { it.refusal == null }) sender.schedule()
            // Someone else (another phone, the bot) changed the data: reload open screens.
            if (before != null && before != fresh) _changes.update { it + 1 }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!e.isNetworkError()) throw e
            _syncStatus.value = SyncStatus(offline = true, lastSyncedAt = lastSynced)
            if (lastSynced == null) throw e
        }
    }

    /** Changes since [cursor], or null when the server cannot answer that yet (no migration 9). */
    private suspend fun fetchChangesOrNull(cursor: Instant): RemoteChanges? =
        try {
            remote.fetchChanges(cursor)
        } catch (e: PostgrestRestException) {
            null
        }

    private companion object {
        const val STALE_AFTER_MS = 15_000L

        /** A full download now and then repairs anything an incremental sync could have missed. */
        val FULL_SYNC_EVERY: Duration = Duration.ofHours(24)
    }
}

/** True for failures caused by having no connection (as opposed to server or data errors). */
fun Throwable.isNetworkError(): Boolean =
    generateSequence(this) { it.cause }.any {
        it is IOException || it.javaClass.simpleName == "HttpRequestException"
    }
