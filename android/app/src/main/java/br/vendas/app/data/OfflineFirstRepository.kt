package br.vendas.app.data

import br.vendas.app.data.local.SalesDao
import br.vendas.app.data.local.SyncInfoEntity
import br.vendas.app.data.local.toLocalData
import br.vendas.app.data.local.toSnapshot
import br.vendas.app.data.supabase.RemoteChanges
import br.vendas.app.data.supabase.SupabaseRemoteDataSource
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PaymentExceedsOpenAmountException
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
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
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/**
 * Reads come from the copy saved on the phone, refreshed from Supabase when it
 * is older than [STALE_AFTER_MS], downloading only what changed since the last
 * sync. Without internet the saved copy is shown and [syncStatus] says so. Writes always go to Supabase first (they fail offline),
 * then the copy is refreshed.
 */
class OfflineFirstRepository @Inject constructor(
    private val remote: SupabaseRemoteDataSource,
    private val dao: SalesDao,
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

    /** Pull to refresh downloads everything, so the seller can always get a clean copy. */
    override suspend fun refresh() {
        sync(force = true, full = true)
        _changes.update { it + 1 }
    }

    override suspend fun clearLocalData() {
        syncMutex.withLock {
            dao.clearAll()
            cached = null
            lastAttemptMs = 0L
            _syncStatus.value = SyncStatus()
        }
    }

    override suspend fun snapshot(): SalesSnapshot {
        sync(force = false)
        return cached ?: dao.load().toSnapshot().also { cached = it }
    }

    override suspend fun customerBalances(): List<CustomerBalance> = snapshot().customerBalances(today())

    override suspend fun customer(id: String): Customer = snapshot().customer(id)

    override suspend fun customerBalance(id: String): CustomerBalance = snapshot().customerBalance(id, today())

    override suspend fun products(includeInactive: Boolean): List<Product> = snapshot().products(includeInactive)

    override suspend fun purchasesOfCustomer(customerId: String): List<Purchase> = snapshot().purchasesOf(customerId)

    override suspend fun purchase(id: String): Purchase = snapshot().purchase(id)

    override suspend fun openInstallmentsDueUntil(until: LocalDate): List<OpenInstallment> =
        snapshot().openInstallmentsDueUntil(until)

    override suspend fun createCustomer(input: CustomerInput): Customer = write { remote.createCustomer(input) }

    override suspend fun updateCustomer(id: String, input: CustomerInput) = write { remote.updateCustomer(id, input) }

    override suspend fun deactivateCustomer(id: String) = write { remote.deactivateCustomer(id) }

    override suspend fun createProduct(name: String, price: Money): Product = write { remote.createProduct(name, price) }

    override suspend fun updateProduct(id: String, name: String, price: Money, active: Boolean) =
        write { remote.updateProduct(id, name, price, active) }

    override suspend fun createPurchase(input: NewPurchase): String = write { remote.createPurchase(input) }

    override suspend fun updatePurchase(purchaseId: String, input: NewPurchase) = write { remote.updatePurchase(purchaseId, input) }

    override suspend fun updatePurchaseDetails(purchaseId: String, purchaseDate: LocalDate, notes: String?) =
        write { remote.updatePurchaseDetails(purchaseId, purchaseDate, notes) }

    override suspend fun cancelPurchase(purchaseId: String) = write { remote.cancelPurchase(purchaseId) }

    override suspend fun deletePurchase(purchaseId: String) = write { remote.deletePurchase(purchaseId) }

    override suspend fun registerPayment(input: NewPayment): String {
        // Checked here too so the message can say how much is open; the server checks again.
        val open = snapshot().allocationCandidates(input.customerId, input.purchaseId).map { it.remaining }.sum()
        if (input.amount > open) throw PaymentExceedsOpenAmountException(open)
        return write { remote.registerPayment(input) }
    }

    override suspend fun deletePayment(paymentId: String) = write { remote.deletePayment(paymentId) }

    override suspend fun paymentsOfCustomer(customerId: String): List<Payment> = snapshot().paymentsOf(customerId)

    override suspend fun paymentsOfPurchase(purchaseId: String): List<Payment> = snapshot().paymentsOfPurchase(purchaseId)

    private suspend fun <T> write(block: suspend () -> T): T {
        val result = block()
        // The change is on the server; a failed refresh only means the copy catches up later.
        try {
            sync(force = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Ignored on purpose: the next read retries.
        }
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

        val now = System.currentTimeMillis()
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
            val fullIsDue = lastFull == null || Duration.between(lastFull, Instant.now()) > FULL_SYNC_EVERY
            val changed = if (!full && cursor != null && !fullIsDue) fetchChangesOrNull(cursor) else null
            val syncedAt = Instant.now()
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
