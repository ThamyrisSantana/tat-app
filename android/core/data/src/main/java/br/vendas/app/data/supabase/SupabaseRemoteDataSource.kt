package br.vendas.app.data.supabase

import br.vendas.app.data.CustomerHasOpenBalanceException
import br.vendas.app.data.DuplicatePhoneException
import br.vendas.app.data.DuplicateProductException
import br.vendas.app.data.ProductInUseException
import br.vendas.app.data.PurchaseHasPaymentsException
import br.vendas.app.data.SalesRemote
import br.vendas.app.data.SalesSnapshot
import br.vendas.app.data.SyncChanges
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.InstallmentNotOpenException
import br.vendas.app.domain.Interest
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.PaymentExceedsOpenAmountException
import br.vendas.app.domain.Product
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import javax.inject.Inject

private const val UNIQUE_VIOLATION = "23505"
private const val FOREIGN_KEY_VIOLATION = "23503"
private const val FUNCTION_NOT_FOUND = "PGRST202"
private const val PAGE_SIZE = 1000L
private const val PURCHASE_COLUMNS = "*, purchase_items(*, products(name)), installments(*)"
private const val PAYMENT_COLUMNS = "*, payment_allocations(installment_id, amount)"

/** How far before the cursor each incremental sync starts asking (see [SupabaseRemoteDataSource.fetchChanges]). */
private val SYNC_MARGIN: Duration = Duration.ofMinutes(10)

/** The server's whole data set, and where the next incremental sync starts (null: it cannot). */
data class RemoteSnapshot(val snapshot: SalesSnapshot, val cursor: Instant?)

/** What changed since a cursor, and the cursor for the next time. */
data class RemoteChanges(val changes: SyncChanges, val cursor: Instant)

/** The latest of PostgREST timestamps, or null when there are none. */
private fun latestOf(stamps: List<String?>): Instant? = stamps.filterNotNull().maxOfOrNull { OffsetDateTime.parse(it).toInstant() }

/**
 * Talks to Supabase. Reads the signed-in seller's data for the local copy, whole or only what
 * changed (the database's access rules leave out other sellers' rows); writes one change at a time.
 */
class SupabaseRemoteDataSource @Inject constructor(private val client: SupabaseClient) : SalesRemote {

    /**
     * Everything the app shows, plus the cursor for the next [fetchChanges]: the latest change
     * time among the rows, or null when the server cannot sync incrementally yet (no migration 9).
     * Paged, since PostgREST returns at most 1000 rows per request.
     */
    override suspend fun fetchSnapshot(): RemoteSnapshot {
        val customers = fetchAll<CustomerDto>("customers", Columns.ALL)
        val products = fetchAll<ProductDto>("products", Columns.ALL)
        val purchases = fetchAll<PurchaseDto>("purchases", Columns.raw(PURCHASE_COLUMNS))
        val payments = fetchAll<PaymentDto>("payments", Columns.raw(PAYMENT_COLUMNS))
        val stamps = customers.map { it.updatedAt } + products.map { it.updatedAt } +
            purchases.map { it.updatedAt } + payments.map { it.updatedAt }
        return RemoteSnapshot(
            snapshot = SalesSnapshot(
                customers = customers.map { it.toRecord() },
                products = products.map { it.toDomain() },
                purchases = purchases.map { it.toDomain() },
                payments = payments.map { it.toDomain() },
            ),
            cursor = if (stamps.any { it == null }) null else latestOf(stamps),
        )
    }

    /**
     * Rows changed or deleted since [cursor]. Asks from a little earlier than [cursor] because a
     * row's change time is when its transaction started, and a transaction that started before the
     * last sync may have committed after it. Fails with a [PostgrestRestException] when the server
     * lacks migration 9; the caller then downloads everything.
     */
    override suspend fun fetchChanges(cursor: Instant): RemoteChanges {
        val since = cursor.minus(SYNC_MARGIN).toString()
        val deleted = fetchDeletedSince(since)
        val customers = fetchAll<CustomerDto>("customers", Columns.ALL, changedSince = since)
        val products = fetchAll<ProductDto>("products", Columns.ALL, changedSince = since)
        val purchases = fetchAll<PurchaseDto>("purchases", Columns.raw(PURCHASE_COLUMNS), changedSince = since)
        val payments = fetchAll<PaymentDto>("payments", Columns.raw(PAYMENT_COLUMNS), changedSince = since)
        val stamps = customers.map { it.updatedAt } + products.map { it.updatedAt } +
            purchases.map { it.updatedAt } + payments.map { it.updatedAt } + deleted.map { it.deletedAt }
        fun deletedFrom(table: String) = deleted.filter { it.tableName == table }.map { it.rowId }.toSet()
        return RemoteChanges(
            changes = SyncChanges(
                customers = customers.map { it.toRecord() },
                products = products.map { it.toDomain() },
                purchases = purchases.sortedBy { it.createdAt?.let(OffsetDateTime::parse) }.map { it.toDomain() },
                payments = payments.map { it.toDomain() },
                deletedCustomerIds = deletedFrom("customers"),
                deletedProductIds = deletedFrom("products"),
                deletedPurchaseIds = deletedFrom("purchases"),
                deletedPaymentIds = deletedFrom("payments"),
            ),
            cursor = maxOf(cursor, latestOf(stamps) ?: cursor),
        )
    }

    /** The signed-in account, or null when there is no saved session. */
    override fun currentUserId(): String? = client.auth.currentSessionOrNull()?.user?.id

    override suspend fun createCustomer(input: CustomerInput): Customer {
        ensurePhoneFree(input.phone, exceptId = null)
        return translateUniqueViolation({ DuplicatePhoneException(null) }) {
            client.from("customers")
                .insert(CustomerWriteDto(input.name.trim(), input.phone, input.notes)) { select() }
                .decodeSingle<CustomerDto>()
                .toDomain()
        }
    }

    override suspend fun updateCustomer(id: String, input: CustomerInput) {
        ensurePhoneFree(input.phone, exceptId = id)
        translateUniqueViolation({ DuplicatePhoneException(null) }) {
            client.from("customers")
                .update(CustomerWriteDto(input.name.trim(), input.phone, input.notes)) { filter { eq("id", id) } }
        }
    }

    override suspend fun deactivateCustomer(id: String) {
        client.from("customers")
            .update(mapOf("deleted_at" to OffsetDateTime.now().toString())) { filter { eq("id", id) } }
    }

    override suspend fun anonymizeCustomer(id: String) {
        try {
            client.postgrest.rpc("anonymize_customer", buildJsonObject { put("p_customer_id", id) })
        } catch (e: PostgrestRestException) {
            if (e.hint == "customer_has_open_balance") throw CustomerHasOpenBalanceException()
            throw e
        }
    }

    override suspend fun createProduct(name: String, price: Money): Product =
        translateUniqueViolation({ DuplicateProductException() }) {
            client.from("products")
                .insert(ProductWriteDto(name.trim(), price, active = true)) { select() }
                .decodeSingle<ProductDto>()
                .toDomain()
        }

    override suspend fun updateProduct(id: String, name: String, price: Money, active: Boolean) {
        translateUniqueViolation({ DuplicateProductException() }) {
            client.from("products")
                .update(ProductWriteDto(name.trim(), price, active)) { filter { eq("id", id) } }
        }
    }

    /** A product in a sale is kept by the foreign key from `purchase_items`. */
    override suspend fun deleteProduct(id: String) {
        try {
            client.from("products").delete { filter { eq("id", id) } }
        } catch (e: PostgrestRestException) {
            if (e.code == FOREIGN_KEY_VIOLATION) throw ProductInUseException()
            throw e
        }
    }

    /**
     * Records the sale with [id], made on the phone. Sending the same [id] again returns it without
     * recording twice (migration 10, docs/adr/0009-offline-writes.md).
     */
    override suspend fun createPurchase(input: NewPurchase, id: String): String {
        val parameters = buildJsonObject {
            put("p_customer_id", input.customerId)
            putItems(input)
            put("p_installment_count", input.installmentCount)
            put("p_purchase_date", input.purchaseDate.toString())
            input.firstDueDate?.let { put("p_first_due_date", it.toString()) }
            put("p_source", "app")
            input.notes?.let { put("p_notes", it) }
            // Sent only with interest, so a sale without it still works on a server without migration 12.
            if (input.interestBasisPoints > 0) put("p_interest_percent", Interest.toDecimal(input.interestBasisPoints))
        }
        return rpcWithId("create_purchase", parameters, id)
    }

    override suspend fun updatePurchase(purchaseId: String, input: NewPurchase) {
        val parameters = buildJsonObject {
            put("p_purchase_id", purchaseId)
            put("p_customer_id", input.customerId)
            putItems(input)
            put("p_installment_count", input.installmentCount)
            put("p_purchase_date", input.purchaseDate.toString())
            input.firstDueDate?.let { put("p_first_due_date", it.toString()) }
            input.notes?.let { put("p_notes", it) }
        }
        // Always sends the percent, so an edit can also remove the interest (0). A server without
        // migration 12 does not know it (PGRST202) and has no sale with interest: then a sale
        // without interest goes without it, as before.
        val withInterest = JsonObject(
            parameters + ("p_interest_percent" to JsonPrimitive(Interest.toDecimal(input.interestBasisPoints))),
        )
        try {
            rpcWithFallback("update_purchase", withInterest, parameters.takeIf { input.interestBasisPoints == 0 })
        } catch (e: PostgrestRestException) {
            if (e.hint == "purchase_has_paid_installments") throw PurchaseHasPaymentsException()
            throw e
        }
    }

    /** Calls [function] with [parameters]; when the server does not know them (PGRST202), with [fallback] if there is one. */
    private suspend fun rpcWithFallback(function: String, parameters: JsonObject, fallback: JsonObject?) {
        try {
            client.postgrest.rpc(function, parameters)
        } catch (e: PostgrestRestException) {
            if (e.code != FUNCTION_NOT_FOUND || fallback == null) throw e
            client.postgrest.rpc(function, fallback)
        }
    }

    override suspend fun updatePurchaseDetails(purchaseId: String, purchaseDate: LocalDate, notes: String?) {
        val parameters = buildJsonObject {
            put("p_purchase_id", purchaseId)
            put("p_purchase_date", purchaseDate.toString())
            notes?.let { put("p_notes", it) }
        }
        client.postgrest.rpc("update_purchase_details", parameters)
    }

    /**
     * Calls [function] with `p_id`. A server without migration 10 does not know that parameter
     * (PostgREST answers PGRST202, "function not found"): then the call goes without it, as before,
     * and the server makes the id. That call is not safe to repeat, which is why the migration matters.
     */
    private suspend fun rpcWithId(function: String, parameters: JsonObject, id: String): String =
        try {
            client.postgrest.rpc(function, JsonObject(parameters + ("p_id" to JsonPrimitive(id)))).decodeAs<String>()
        } catch (e: PostgrestRestException) {
            if (e.code != FUNCTION_NOT_FOUND) throw e
            client.postgrest.rpc(function, parameters).decodeAs<String>()
        }

    private fun JsonObjectBuilder.putItems(input: NewPurchase) {
        putJsonArray("p_items") {
            input.items.forEach { item ->
                addJsonObject {
                    put("product_id", item.productId)
                    put("quantity", item.quantity)
                }
            }
        }
    }

    /** Records the payment with [id], made on the phone; the same [id] again records nothing (as [createPurchase]). */
    override suspend fun registerPayment(input: NewPayment, id: String): String {
        val parameters = buildJsonObject {
            put("p_customer_id", input.customerId)
            put("p_amount", input.amount.toBigDecimal())
            put("p_paid_on", input.paidOn.toString())
            input.purchaseId?.let { put("p_purchase_id", it) }
            input.installmentId?.let { put("p_installment_id", it) }
            input.notes?.let { put("p_notes", it) }
            if (input.installmentIds.isNotEmpty()) {
                putJsonArray("p_installment_ids") { input.installmentIds.forEach { add(JsonPrimitive(it)) } }
            }
        }
        try {
            return rpcWithId("register_payment", parameters, id)
        } catch (e: PostgrestRestException) {
            throw when (e.hint) {
                "payment_exceeds_open_amount" -> PaymentExceedsOpenAmountException(null)
                "installment_not_open" -> InstallmentNotOpenException()
                else -> e
            }
        }
    }

    override suspend fun deletePayment(paymentId: String) {
        client.postgrest.rpc("delete_payment", buildJsonObject { put("p_payment_id", paymentId) })
    }

    override suspend fun cancelPurchase(purchaseId: String) {
        try {
            client.postgrest.rpc("cancel_purchase", buildJsonObject { put("p_purchase_id", purchaseId) })
        } catch (e: PostgrestRestException) {
            if (e.hint == "purchase_has_paid_installments") throw PurchaseHasPaymentsException()
            throw e
        }
    }

    override suspend fun deletePurchase(purchaseId: String) {
        try {
            client.postgrest.rpc("delete_purchase", buildJsonObject { put("p_purchase_id", purchaseId) })
        } catch (e: PostgrestRestException) {
            if (e.hint == "purchase_has_paid_installments") throw PurchaseHasPaymentsException()
            throw e
        }
    }

    private suspend inline fun <reified T : Any> fetchAll(table: String, columns: Columns, changedSince: String? = null): List<T> {
        val rows = mutableListOf<T>()
        var from = 0L
        while (true) {
            val page = client.from(table)
                .select(columns) {
                    if (changedSince != null) filter { gt("updated_at", changedSince) }
                    order("created_at", Order.ASCENDING)
                    order("id", Order.ASCENDING)
                    range(from, from + PAGE_SIZE - 1)
                }
                .decodeList<T>()
            rows += page
            if (page.size < PAGE_SIZE) return rows
            from += PAGE_SIZE
        }
    }

    private suspend fun fetchDeletedSince(since: String): List<DeletedRowDto> {
        val rows = mutableListOf<DeletedRowDto>()
        var from = 0L
        while (true) {
            val page = client.from("deleted_rows")
                .select(Columns.list("table_name", "row_id", "deleted_at")) {
                    filter { gt("deleted_at", since) }
                    order("id", Order.ASCENDING)
                    range(from, from + PAGE_SIZE - 1)
                }
                .decodeList<DeletedRowDto>()
            rows += page
            if (page.size < PAGE_SIZE) return rows
            from += PAGE_SIZE
        }
    }

    /** Checks the server (not the local copy) so the message can name who has the number. */
    private suspend fun ensurePhoneFree(phone: String, exceptId: String?) {
        val owners = client.from("customers")
            .select {
                filter {
                    eq("phone", phone)
                    exact("deleted_at", null)
                    if (exceptId != null) neq("id", exceptId)
                }
            }
            .decodeList<CustomerDto>()
        if (owners.isNotEmpty()) throw DuplicatePhoneException(owners.first().name)
    }

    private inline fun <T> translateUniqueViolation(error: () -> Exception, block: () -> T): T =
        try {
            block()
        } catch (e: PostgrestRestException) {
            if (e.code == UNIQUE_VIOLATION) throw error()
            throw e
        }
}
