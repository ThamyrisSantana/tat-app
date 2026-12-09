package br.vendas.app.testing

import br.vendas.app.data.CustomerHasOpenBalanceException
import br.vendas.app.data.CustomerRecord
import br.vendas.app.data.DuplicatePhoneException
import br.vendas.app.data.DuplicateProductException
import br.vendas.app.data.ProductInUseException
import br.vendas.app.data.PurchaseHasPaymentsException
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SalesSnapshot
import br.vendas.app.data.SyncStatus
import br.vendas.app.data.withPayment
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.Installment
import br.vendas.app.domain.InstallmentPlan
import br.vendas.app.domain.Interest
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseItem
import br.vendas.app.domain.PurchaseSource
import br.vendas.app.domain.sum
import br.vendas.app.domain.today
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * A [SalesRepository] in memory, for ViewModel unit tests: no Supabase, no Room, no Android.
 *
 * Reads answer from a [SalesSnapshot], the same class the real repository uses, so balances and
 * lists follow the app's rules. Writes change that snapshot and bump [changes], as the real one
 * does after each write, so screens that use AutoLoader reload.
 *
 * Tests steer it with:
 * - [failNext]: the next operation throws this error (a lost connection, a duplicate phone...).
 * - [failAlways]: every operation throws it until set back to null.
 * - [calls]: the operations called, in order, to check what the ViewModel asked for.
 *
 * "Today" comes from [clock], fixed on [TEST_TODAY] unless a test passes another day.
 */
class FakeSalesRepository(private val clock: Clock = fixedClock()) : SalesRepository {
    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes.asStateFlow()

    val sync = MutableStateFlow(SyncStatus())
    override val syncStatus: StateFlow<SyncStatus> = sync.asStateFlow()

    var data = SalesSnapshot(customers = emptyList(), products = emptyList(), purchases = emptyList())
        private set

    var failNext: Exception? = null
    var failAlways: Exception? = null
    val calls = mutableListOf<String>()

    private var nextId = 1

    private fun newId(prefix: String) = "$prefix-${nextId++}"

    /** Records the call and throws the planned error, if any. */
    private fun call(name: String) {
        calls += name
        failAlways?.let { throw it }
        failNext?.let {
            failNext = null
            throw it
        }
    }

    /** Saves new data and tells open screens, like a write that reached the server. */
    private fun write(change: SalesSnapshot) {
        data = change
        _changes.value += 1
    }

    // Setup helpers: fill the repository before the ViewModel is created. They are not "calls".

    fun givenCustomer(name: String, phone: String = "+55219${nextId.toString().padStart(8, '0')}"): Customer {
        val customer = Customer(newId("customer"), name, phone, notes = null)
        data = data.copy(customers = data.customers + CustomerRecord(customer, active = true))
        return customer
    }

    fun givenProduct(name: String, price: Money, active: Boolean = true): Product {
        val product = Product(newId("product"), name, price, active)
        data = data.copy(products = data.products + product)
        return product
    }

    fun givenPurchase(input: NewPurchase, paid: Money = Money.ZERO): Purchase {
        val purchase = buildPurchase(newId("purchase"), input).let { built ->
            if (paid == Money.ZERO) built else built.copy(installments = payFirst(built.installments, paid))
        }
        data = data.copy(purchases = data.purchases + purchase)
        return purchase
    }

    override suspend fun refresh() {
        call("refresh")
        _changes.value += 1
    }

    override suspend fun clearLocalData() {
        call("clearLocalData")
        data = SalesSnapshot(emptyList(), emptyList(), emptyList())
    }

    override suspend fun snapshot(): SalesSnapshot {
        call("snapshot")
        return data
    }

    override suspend fun customerBalances(): List<CustomerBalance> {
        call("customerBalances")
        return data.customerBalances(clock.today())
    }

    override suspend fun customer(id: String): Customer {
        call("customer")
        return data.customer(id)
    }

    override suspend fun customerBalance(id: String): CustomerBalance {
        call("customerBalance")
        return data.customerBalance(id, clock.today())
    }

    override suspend fun createCustomer(input: CustomerInput): Customer {
        call("createCustomer")
        checkPhoneFree(input.phone, exceptId = null)
        val customer = Customer(newId("customer"), input.name, input.phone, input.notes)
        write(data.copy(customers = data.customers + CustomerRecord(customer, active = true)))
        return customer
    }

    override suspend fun updateCustomer(id: String, input: CustomerInput) {
        call("updateCustomer")
        checkPhoneFree(input.phone, exceptId = id)
        val updated = data.customer(id).copy(name = input.name, phone = input.phone, notes = input.notes)
        write(data.copy(customers = data.customers.map { if (it.customer.id == id) it.copy(customer = updated) else it }))
    }

    private fun checkPhoneFree(phone: String, exceptId: String?) {
        val other = data.customers.firstOrNull { it.active && it.customer.phone == phone && it.customer.id != exceptId }
        if (other != null) throw DuplicatePhoneException(other.customer.name)
    }

    override suspend fun deactivateCustomer(id: String) {
        call("deactivateCustomer")
        write(data.copy(customers = data.customers.map { if (it.customer.id == id) it.copy(active = false) else it }))
    }

    override suspend fun anonymizeCustomer(id: String) {
        call("anonymizeCustomer")
        if (data.owesSomething(id)) throw CustomerHasOpenBalanceException()
        write(data.anonymized(id))
    }

    override suspend fun products(includeInactive: Boolean): List<Product> {
        call("products")
        return data.products(includeInactive)
    }

    override suspend fun createProduct(name: String, price: Money): Product {
        call("createProduct")
        checkNameFree(name, exceptId = null)
        val product = Product(newId("product"), name, price, active = true)
        write(data.copy(products = data.products + product))
        return product
    }

    override suspend fun updateProduct(id: String, name: String, price: Money, active: Boolean) {
        call("updateProduct")
        checkNameFree(name, exceptId = id)
        write(data.copy(products = data.products.map { if (it.id == id) Product(id, name, price, active) else it }))
    }

    override suspend fun deleteProduct(id: String) {
        call("deleteProduct")
        if (data.productInUse(id)) throw ProductInUseException()
        write(data.copy(products = data.products.filterNot { it.id == id }))
    }

    private fun checkNameFree(name: String, exceptId: String?) {
        if (data.products.any { it.active && it.id != exceptId && it.name.equals(name, ignoreCase = true) }) {
            throw DuplicateProductException()
        }
    }

    override suspend fun purchasesOfCustomer(customerId: String): List<Purchase> {
        call("purchasesOfCustomer")
        return data.purchasesOf(customerId)
    }

    override suspend fun purchase(id: String): Purchase {
        call("purchase")
        return data.purchase(id)
    }

    /** The last sale sent to [createPurchase] or [updatePurchase], to check what the screen built. */
    var lastPurchaseInput: NewPurchase? = null
        private set

    override suspend fun createPurchase(input: NewPurchase): String {
        call("createPurchase")
        lastPurchaseInput = input
        val purchase = buildPurchase(newId("purchase"), input)
        write(data.copy(purchases = data.purchases + purchase))
        return purchase.id
    }

    override suspend fun updatePurchase(purchaseId: String, input: NewPurchase) {
        call("updatePurchase")
        lastPurchaseInput = input
        if (data.purchase(purchaseId).hasPayments) throw PurchaseHasPaymentsException()
        replacePurchase(buildPurchase(purchaseId, input))
    }

    override suspend fun updatePurchaseDetails(purchaseId: String, purchaseDate: LocalDate, notes: String?) {
        call("updatePurchaseDetails")
        replacePurchase(data.purchase(purchaseId).copy(purchaseDate = purchaseDate, notes = notes))
    }

    override suspend fun cancelPurchase(purchaseId: String) {
        call("cancelPurchase")
        val purchase = data.purchase(purchaseId)
        if (purchase.hasPayments) throw PurchaseHasPaymentsException()
        replacePurchase(purchase.copy(canceledAt = OffsetDateTime.now(clock)))
    }

    override suspend fun deletePurchase(purchaseId: String) {
        call("deletePurchase")
        if (data.purchase(purchaseId).hasPayments) throw PurchaseHasPaymentsException()
        write(data.copy(purchases = data.purchases.filterNot { it.id == purchaseId }))
    }

    private fun replacePurchase(purchase: Purchase) {
        write(data.copy(purchases = data.purchases.map { if (it.id == purchase.id) purchase else it }))
    }

    /**
     * Spreads the payment over the open installments as the server does (the app's mirrored rule),
     * so balances, "paid off" and the payment lists follow. Throws PaymentExceedsOpenAmountException
     * when it is more than what is open.
     */
    override suspend fun registerPayment(input: NewPayment): String {
        call("registerPayment")
        val id = newId("payment")
        write(data.withPayment(id, input))
        return id
    }

    /** Removes the payment and gives back to each installment what it had received from it. */
    override suspend fun deletePayment(paymentId: String) {
        call("deletePayment")
        val payment = data.payments.firstOrNull { it.id == paymentId } ?: return
        val returned = payment.allocations.associate { it.installmentId to it.amount }
        write(
            data.copy(
                purchases = data.purchases.map { purchase ->
                    purchase.copy(
                        installments = purchase.installments.map { installment ->
                            val amount = returned[installment.id] ?: return@map installment
                            installment.copy(paidAmount = installment.paidAmount - amount, paidAt = null)
                        },
                    )
                },
                payments = data.payments - payment,
            ),
        )
    }

    override suspend fun paymentsOfCustomer(customerId: String): List<Payment> {
        call("paymentsOfCustomer")
        return data.paymentsOf(customerId)
    }

    override suspend fun paymentsOfPurchase(purchaseId: String): List<Payment> {
        call("paymentsOfPurchase")
        return data.paymentsOfPurchase(purchaseId)
    }

    override suspend fun openInstallmentsDueUntil(until: LocalDate): List<OpenInstallment> {
        call("openInstallmentsDueUntil")
        return data.openInstallmentsDueUntil(until)
    }

    /** A purchase as the server would save it: items at the product's price, installments by InstallmentPlan. */
    private fun buildPurchase(id: String, input: NewPurchase): Purchase {
        val items = input.items.map { item ->
            val product = data.products.first { it.id == item.productId }
            PurchaseItem(newId("item"), product.id, product.name, item.quantity, product.price, product.price * item.quantity)
        }
        val onInstallments = input.installmentCount > 1
        val interestBasisPoints = if (onInstallments) input.interestBasisPoints else 0
        val interest = Interest.amount(items.map { it.subtotal }.sum(), interestBasisPoints)
        val total = items.map { it.subtotal }.sum() + interest
        val installments = if (onInstallments) {
            val firstDue = input.firstDueDate ?: InstallmentPlan.defaultFirstDueDate(input.purchaseDate)
            InstallmentPlan.calculate(total, input.installmentCount, firstDue).map {
                Installment(newId("installment"), id, it.number, it.amount, it.dueDate, paidAt = null)
            }
        } else {
            listOf(Installment(newId("installment"), id, 1, total, input.purchaseDate, paidAt = null))
        }
        return Purchase(
            id = id,
            customerId = input.customerId,
            purchaseDate = input.purchaseDate,
            paymentType = if (onInstallments) PaymentType.INSTALLMENTS else PaymentType.CASH,
            installmentCount = input.installmentCount,
            total = total,
            source = PurchaseSource.APP,
            canceledAt = null,
            notes = input.notes,
            items = items,
            installments = installments,
            interestBasisPoints = interestBasisPoints,
            interest = interest,
        )
    }

    private fun payFirst(installments: List<Installment>, amount: Money): List<Installment> {
        var left = amount
        return installments.map {
            val paid = minOf(left, it.amount)
            left -= paid
            it.copy(paidAmount = paid)
        }
    }
}
