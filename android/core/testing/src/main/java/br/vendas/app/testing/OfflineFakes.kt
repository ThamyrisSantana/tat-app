package br.vendas.app.testing

import br.vendas.app.data.PendingOperation
import br.vendas.app.data.PendingSender
import br.vendas.app.data.PendingStore
import br.vendas.app.data.Refusal
import br.vendas.app.data.SalesRemote
import br.vendas.app.data.SalesSnapshot
import br.vendas.app.data.SyncChanges
import br.vendas.app.data.buildPurchase
import br.vendas.app.data.local.CustomerEntity
import br.vendas.app.data.local.InstallmentEntity
import br.vendas.app.data.local.PaymentAllocationEntity
import br.vendas.app.data.local.PaymentEntity
import br.vendas.app.data.local.ProductEntity
import br.vendas.app.data.local.PurchaseEntity
import br.vendas.app.data.local.PurchaseItemEntity
import br.vendas.app.data.local.SalesDao
import br.vendas.app.data.local.SyncInfoEntity
import br.vendas.app.data.supabase.RemoteChanges
import br.vendas.app.data.supabase.RemoteSnapshot
import br.vendas.app.data.withPayment
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.Product
import br.vendas.app.domain.PurchaseSource
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

// Stand-ins for Room, Supabase and WorkManager, so OfflineFirstRepository runs in a JVM test.

/** The offline queue's table, in a list. */
class InMemoryPendingStore : PendingStore {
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

/** Counts what would have been handed to WorkManager. */
class FakePendingSender : PendingSender {
    var scheduled = 0
    var cancelled = 0
    override fun schedule() {
        scheduled++
    }
    override fun cancel() {
        cancelled++
    }
}

/** The local copy's tables, in memory; load, replaceAll and clearAll run SalesDao's own code. */
class FakeSalesDao : SalesDao() {
    private val customers = mutableListOf<CustomerEntity>()
    private val products = mutableListOf<ProductEntity>()
    private val purchases = mutableListOf<PurchaseEntity>()
    private val items = mutableListOf<PurchaseItemEntity>()
    private val installments = mutableListOf<InstallmentEntity>()
    private val payments = mutableListOf<PaymentEntity>()
    private val allocations = mutableListOf<PaymentAllocationEntity>()
    private var info: SyncInfoEntity? = null

    override suspend fun customers() = customers.toList()
    override suspend fun products() = products.toList()
    override suspend fun purchases() = purchases.sortedBy { it.sortOrder }
    override suspend fun items() = items.toList()
    override suspend fun installments() = installments.sortedBy { it.number }
    override suspend fun payments() = payments.toList()
    override suspend fun allocations() = allocations.toList()
    override suspend fun syncInfo() = info
    override suspend fun saveSyncInfo(row: SyncInfoEntity) {
        info = row
    }
    override suspend fun insertCustomers(rows: List<CustomerEntity>) {
        customers += rows
    }
    override suspend fun insertProducts(rows: List<ProductEntity>) {
        products += rows
    }
    override suspend fun insertPurchases(rows: List<PurchaseEntity>) {
        purchases += rows
    }
    override suspend fun insertItems(rows: List<PurchaseItemEntity>) {
        items += rows
    }
    override suspend fun insertInstallments(rows: List<InstallmentEntity>) {
        installments += rows
    }
    override suspend fun insertPayments(rows: List<PaymentEntity>) {
        payments += rows
    }
    override suspend fun insertAllocations(rows: List<PaymentAllocationEntity>) {
        allocations += rows
    }
    override suspend fun insertSyncInfo(row: SyncInfoEntity) {
        info = row
    }
    override suspend fun deleteCustomers() = customers.clear()
    override suspend fun deleteProducts() = products.clear()
    override suspend fun deletePurchases() = purchases.clear()
    override suspend fun deleteItems() = items.clear()
    override suspend fun deleteInstallments() = installments.clear()
    override suspend fun deletePayments() = payments.clear()
    override suspend fun deleteAllocations() = allocations.clear()
    override suspend fun deleteSyncInfo() {
        info = null
    }
}

/**
 * A server holding one seller's data, applying sales and payments with the app's mirrored rules
 * and, like the SQL functions with p_id, recording each id once.
 */
class FakeSalesRemote(var data: SalesSnapshot) : SalesRemote {
    var online = true

    /** Thrown by the next sale or payment, as a refusal from the server. */
    var refuseNext: Exception? = null

    /** The next sale or payment is recorded, but its answer never reaches the phone. */
    var loseNextAnswer = false
    val writeCalls = mutableListOf<String>()

    /** As the real server: a sale's installments get ids of their own, not the ones made on the phone. */
    var ownInstallmentIds = false
    val deletedPayments = mutableListOf<String>()

    override fun currentUserId() = "seller"

    override suspend fun fetchSnapshot(): RemoteSnapshot {
        connection()
        return RemoteSnapshot(data, cursor = null)
    }

    override suspend fun fetchChanges(cursor: Instant): RemoteChanges {
        connection()
        return RemoteChanges(SyncChanges(), cursor)
    }

    override suspend fun createPurchase(input: NewPurchase, id: String): String = write(id) {
        if (data.purchases.none { it.id == id }) {
            val built = data.buildPurchase(id, input, PurchaseSource.APP)
            val purchase = if (ownInstallmentIds) built.copy(installments = built.installments.map { it.copy(id = "server-${it.number}-$id") }) else built
            data = data.copy(purchases = data.purchases + purchase)
        }
    }

    override suspend fun registerPayment(input: NewPayment, id: String): String = write(id) {
        if (data.payments.none { it.id == id }) data = data.withPayment(id, input)
    }

    override suspend fun deletePayment(paymentId: String) {
        connection()
        deletedPayments += paymentId
    }

    private suspend fun write(id: String, apply: () -> Unit): String {
        connection()
        writeCalls += id
        refuseNext?.let {
            refuseNext = null
            throw it
        }
        apply()
        if (loseNextAnswer) {
            loseNextAnswer = false
            throw IOException("answer lost")
        }
        return id
    }

    private fun connection() {
        if (!online) throw IOException("no connection")
    }

    override suspend fun createCustomer(input: CustomerInput): Customer = unused()
    override suspend fun updateCustomer(id: String, input: CustomerInput) = unused()
    override suspend fun deactivateCustomer(id: String) = unused()
    override suspend fun anonymizeCustomer(id: String) = unused()
    override suspend fun createProduct(name: String, price: Money): Product = unused()
    override suspend fun updateProduct(id: String, name: String, price: Money, active: Boolean) = unused()
    override suspend fun deleteProduct(id: String) = unused()
    override suspend fun updatePurchase(purchaseId: String, input: NewPurchase) = unused()
    override suspend fun updatePurchaseDetails(purchaseId: String, purchaseDate: LocalDate, notes: String?) = unused()
    override suspend fun cancelPurchase(purchaseId: String) = unused()
    override suspend fun deletePurchase(purchaseId: String) = unused()

    private fun unused(): Nothing = throw UnsupportedOperationException("not used by these tests")
}
