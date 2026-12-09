package br.vendas.app.data

import br.vendas.app.data.supabase.RemoteChanges
import br.vendas.app.data.supabase.RemoteSnapshot
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.Product
import java.time.Instant
import java.time.LocalDate

/**
 * The server, as [OfflineFirstRepository] sees it. Implemented by
 * [br.vendas.app.data.supabase.SupabaseRemoteDataSource]; unit tests use a fake, so the
 * repository's offline rules are tested without a network.
 */
interface SalesRemote {
    fun currentUserId(): String?
    suspend fun fetchSnapshot(): RemoteSnapshot

    /** @throws io.github.jan.supabase.postgrest.exception.PostgrestRestException when the server cannot sync incrementally. */
    suspend fun fetchChanges(cursor: Instant): RemoteChanges
    suspend fun createCustomer(input: CustomerInput): Customer
    suspend fun updateCustomer(id: String, input: CustomerInput)
    suspend fun deactivateCustomer(id: String)
    suspend fun anonymizeCustomer(id: String)
    suspend fun createProduct(name: String, price: Money): Product
    suspend fun updateProduct(id: String, name: String, price: Money, active: Boolean)
    suspend fun deleteProduct(id: String)

    /** Records the sale with [id], made on the phone; the same [id] again records nothing. */
    suspend fun createPurchase(input: NewPurchase, id: String): String
    suspend fun updatePurchase(purchaseId: String, input: NewPurchase)
    suspend fun updatePurchaseDetails(purchaseId: String, purchaseDate: LocalDate, notes: String?)
    suspend fun cancelPurchase(purchaseId: String)
    suspend fun deletePurchase(purchaseId: String)

    /** Records the payment with [id], made on the phone; the same [id] again records nothing. */
    suspend fun registerPayment(input: NewPayment, id: String): String
    suspend fun deletePayment(paymentId: String)
}
