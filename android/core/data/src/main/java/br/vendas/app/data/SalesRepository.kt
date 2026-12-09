package br.vendas.app.data

import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.domain.Payment
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate

/** Whether the data on screen came straight from the server or from the copy saved on the phone. */
data class SyncStatus(
    /** True when the last attempt to reach the server failed for lack of connection. */
    val offline: Boolean = false,
    /** When the saved copy was last updated from the server; null if never. */
    val lastSyncedAt: Instant? = null,
)

/** Everything the screens read and write. Implemented by the offline-first Supabase repository and by the demo mode. */
interface SalesRepository {

    /** Increases after every write or server update, so open screens know to reload. */
    val changes: StateFlow<Int>

    val syncStatus: StateFlow<SyncStatus>

    /** Sales and payments saved on the phone that the server has not confirmed yet. None in demo mode. */
    val pendingWrites: StateFlow<List<PendingWriteInfo>> get() = NO_PENDING_WRITES

    /** Drops a write the server refused, so the ones after it can be sent. */
    suspend fun discardPendingWrite(id: String) = Unit

    /** Fetches fresh data from the server now (pull to refresh). */
    suspend fun refresh()

    /** Deletes the copy saved on the phone (on sign-out). */
    suspend fun clearLocalData()

    /** All the data at once, for the dashboard and reports. */
    suspend fun snapshot(): SalesSnapshot

    suspend fun customerBalances(): List<CustomerBalance>

    suspend fun customer(id: String): Customer

    suspend fun customerBalance(id: String): CustomerBalance

    /** @throws DuplicatePhoneException when another active customer has the number. */
    suspend fun createCustomer(input: CustomerInput): Customer

    /** @throws DuplicatePhoneException when another active customer has the number. */
    suspend fun updateCustomer(id: String, input: CustomerInput)

    /** Hides the customer; their purchase history is kept. */
    suspend fun deactivateCustomer(id: String)

    /**
     * Erases the customer's name, number and notes, and the notes of her sales and payments, for good (LGPD).
     * Amounts stay, so balances and reports do not change. The customer is hidden like [deactivateCustomer].
     * @throws CustomerHasOpenBalanceException while she still owes something.
     */
    suspend fun anonymizeCustomer(id: String)

    suspend fun products(includeInactive: Boolean = false): List<Product>

    /** @throws DuplicateProductException when an active product has the same name. */
    suspend fun createProduct(name: String, price: Money): Product

    /** @throws DuplicateProductException when another active product has the same name. */
    suspend fun updateProduct(id: String, name: String, price: Money, active: Boolean)

    /**
     * Deletes a product for good.
     * @throws ProductInUseException when a sale has it (even a cancelled one): then it can only be turned off.
     */
    suspend fun deleteProduct(id: String)

    /** Purchases of a customer, newest first, with items and installments. */
    suspend fun purchasesOfCustomer(customerId: String): List<Purchase>

    suspend fun purchase(id: String): Purchase

    /** Saves the purchase, its items and installments together. Returns the purchase id. */
    suspend fun createPurchase(input: NewPurchase): String

    /**
     * Replaces the purchase's customer, items, payment plan, date and note; its installments are made again.
     * Items already in the purchase keep the price they were sold for.
     * @throws PurchaseHasPaymentsException when something was paid: then only [updatePurchaseDetails] works.
     */
    suspend fun updatePurchase(purchaseId: String, input: NewPurchase)

    /** Changes only the date and the note, which works even when the purchase has payments. */
    suspend fun updatePurchaseDetails(purchaseId: String, purchaseDate: LocalDate, notes: String?)

    /** @throws PurchaseHasPaymentsException when payments must be removed first. */
    suspend fun cancelPurchase(purchaseId: String)

    /**
     * Removes the purchase for good, with its items and installments (a canceled one too).
     * @throws PurchaseHasPaymentsException when payments must be removed first.
     */
    suspend fun deletePurchase(purchaseId: String)

    /**
     * Records a payment of any amount, spread over open installments.
     * @throws br.vendas.app.domain.PaymentExceedsOpenAmountException when it is more than what is open.
     */
    suspend fun registerPayment(input: NewPayment): String

    /** Undoes a payment: the installments it paid are open again. */
    suspend fun deletePayment(paymentId: String)

    suspend fun paymentsOfCustomer(customerId: String): List<Payment>

    suspend fun paymentsOfPurchase(purchaseId: String): List<Payment>

    /** Open installments of purchases that are not canceled, due up to [until] (overdue included). */
    suspend fun openInstallmentsDueUntil(until: LocalDate): List<OpenInstallment>
}

class DuplicatePhoneException(val existingCustomerName: String?) : Exception("Phone already in use")

class DuplicateProductException : Exception("Product name already in use")

class ProductInUseException : Exception("Product is in a sale")

/** The customer still owes something, so her name and number are still needed to collect. */
class CustomerHasOpenBalanceException : Exception("The customer still owes something")

class PurchaseHasPaymentsException : Exception("Remove the payments first")

/** The sale is still waiting to be sent; it can be changed once the server has it. */
class WaitingToBeSentException : Exception("Not sent to the server yet")

private val NO_PENDING_WRITES: StateFlow<List<PendingWriteInfo>> = MutableStateFlow(emptyList<PendingWriteInfo>()).asStateFlow()
