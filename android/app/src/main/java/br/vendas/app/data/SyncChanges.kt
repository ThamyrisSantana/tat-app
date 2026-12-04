package br.vendas.app.data

import br.vendas.app.domain.Payment
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase

/**
 * What changed on the server since the last sync: rows created or changed (whole, with their
 * children) and the ids of rows deleted for good. The same row may come again in a later sync;
 * applying it twice changes nothing.
 */
data class SyncChanges(
    val customers: List<CustomerRecord> = emptyList(),
    val products: List<Product> = emptyList(),
    /** Oldest first, so new sales keep the creation order the payment rule relies on. */
    val purchases: List<Purchase> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val deletedCustomerIds: Set<String> = emptySet(),
    val deletedProductIds: Set<String> = emptySet(),
    val deletedPurchaseIds: Set<String> = emptySet(),
    val deletedPaymentIds: Set<String> = emptySet(),
)

/**
 * This copy with [changes] applied: changed rows replace the old ones in place, new rows go at
 * the end, deleted rows go away (a deletion wins over a change of the same row). A renamed
 * product also renames the items that show it, since a sale reads the product's current name.
 */
fun SalesSnapshot.withChanges(changes: SyncChanges): SalesSnapshot {
    val products = merge(products, changes.products, changes.deletedProductIds) { it.id }
    val renamed = changes.products.associate { it.id to it.name }
    val purchases = merge(purchases, changes.purchases, changes.deletedPurchaseIds) { it.id }
        .map { purchase -> if (renamed.isEmpty()) purchase else purchase.withProductNames(renamed) }
    return SalesSnapshot(
        customers = merge(customers, changes.customers, changes.deletedCustomerIds) { it.customer.id },
        products = products,
        purchases = purchases,
        payments = merge(payments, changes.payments, changes.deletedPaymentIds) { it.id },
    )
}

private fun Purchase.withProductNames(names: Map<String, String>): Purchase {
    if (items.none { (names[it.productId] ?: it.productName) != it.productName }) return this
    return copy(items = items.map { item -> names[item.productId]?.let { item.copy(productName = it) } ?: item })
}

private inline fun <T> merge(old: List<T>, changed: List<T>, deleted: Set<String>, id: (T) -> String): List<T> {
    if (changed.isEmpty() && deleted.isEmpty()) return old
    val changedById = LinkedHashMap<String, T>()
    changed.forEach { changedById[id(it)] = it }
    val kept = old.mapNotNull { row ->
        val rowId = id(row)
        when {
            rowId in deleted -> null
            else -> changedById.remove(rowId) ?: row
        }
    }
    return kept + changedById.values.filter { id(it) !in deleted }
}
