package br.vendas.app.data.demo

import br.vendas.app.data.AuthGateway
import br.vendas.app.data.AuthState
import br.vendas.app.data.CustomerHasOpenBalanceException
import br.vendas.app.data.CustomerRecord
import br.vendas.app.data.DuplicatePhoneException
import br.vendas.app.data.DuplicateProductException
import br.vendas.app.data.PlanRemote
import br.vendas.app.data.ProductInUseException
import br.vendas.app.data.PurchaseHasPaymentsException
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SalesSnapshot
import br.vendas.app.data.ShopRemote
import br.vendas.app.data.ShopSettings
import br.vendas.app.data.SyncStatus
import br.vendas.app.data.buildPurchase
import br.vendas.app.data.newId
import br.vendas.app.data.withPayment
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.domain.Payment
import br.vendas.app.domain.Plan
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseSource
import br.vendas.app.domain.SHOP_CLOCK
import br.vendas.app.domain.today
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * In-memory data used when Supabase is not configured. Starts with six months
 * of sample sales and payments; everything is lost when the app closes.
 */
class DemoRepository(private val clock: Clock = SHOP_CLOCK) : SalesRepository {

    private val mutex = Mutex()
    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes.asStateFlow()
    override val syncStatus: StateFlow<SyncStatus> = MutableStateFlow(SyncStatus()).asStateFlow()

    private var data = SalesSnapshot.EMPTY

    init {
        seed()
    }

    override suspend fun refresh() = Unit

    override suspend fun clearLocalData() = Unit

    override suspend fun snapshot(): SalesSnapshot = read { it }

    override suspend fun customerBalances(): List<CustomerBalance> = read { it.customerBalances(clock.today()) }

    override suspend fun customer(id: String): Customer = read { it.customer(id) }

    override suspend fun customerBalance(id: String): CustomerBalance = read { it.customerBalance(id, clock.today()) }

    override suspend fun createCustomer(input: CustomerInput): Customer = write {
        ensurePhoneFree(input.phone, exceptId = null)
        val customer = Customer(newId(), input.name.trim(), input.phone, input.notes)
        data = data.copy(customers = data.customers + CustomerRecord(customer, active = true))
        customer
    }

    override suspend fun updateCustomer(id: String, input: CustomerInput) = write {
        ensurePhoneFree(input.phone, exceptId = id)
        data = data.copy(
            customers = data.customers.map {
                if (it.customer.id == id) it.copy(customer = Customer(id, input.name.trim(), input.phone, input.notes)) else it
            },
        )
    }

    override suspend fun deactivateCustomer(id: String) = write {
        data = data.copy(customers = data.customers.map { if (it.customer.id == id) it.copy(active = false) else it })
    }

    override suspend fun anonymizeCustomer(id: String) = write {
        data.customer(id)
        if (data.owesSomething(id)) throw CustomerHasOpenBalanceException()
        data = data.anonymized(id)
    }

    override suspend fun products(includeInactive: Boolean): List<Product> = read { it.products(includeInactive) }

    override suspend fun createProduct(name: String, price: Money): Product = write {
        ensureProductNameFree(name, exceptId = null)
        val product = Product(newId(), name.trim(), price, active = true)
        data = data.copy(products = data.products + product)
        product
    }

    override suspend fun updateProduct(id: String, name: String, price: Money, active: Boolean) = write {
        if (active) ensureProductNameFree(name, exceptId = id)
        data = data.copy(products = data.products.map { if (it.id == id) Product(id, name.trim(), price, active) else it })
    }

    override suspend fun deleteProduct(id: String) = write {
        if (data.productInUse(id)) throw ProductInUseException()
        data = data.copy(products = data.products.filterNot { it.id == id })
    }

    override suspend fun purchasesOfCustomer(customerId: String): List<Purchase> = read { it.purchasesOf(customerId) }

    override suspend fun purchase(id: String): Purchase = read { it.purchase(id) }

    override suspend fun createPurchase(input: NewPurchase): String = write { addPurchase(input, PurchaseSource.APP).id }

    override suspend fun updatePurchase(purchaseId: String, input: NewPurchase) = write {
        val old = data.purchase(purchaseId)
        if (old.hasPayments) throw PurchaseHasPaymentsException()
        val keptPrices = old.items.associate { it.productId to it.unitPrice }
        val updated = data.buildPurchase(purchaseId, input, old.source, keptPrices)
        data = data.copy(purchases = data.purchases.map { if (it.id == purchaseId) updated else it })
    }

    override suspend fun updatePurchaseDetails(purchaseId: String, purchaseDate: LocalDate, notes: String?) = write {
        data = data.copy(
            purchases = data.purchases.map {
                if (it.id == purchaseId) it.copy(purchaseDate = purchaseDate, notes = notes) else it
            },
        )
    }

    override suspend fun cancelPurchase(purchaseId: String) = write {
        val purchase = data.purchase(purchaseId)
        if (purchase.hasPayments) throw PurchaseHasPaymentsException()
        val canceled = purchase.copy(canceledAt = OffsetDateTime.now(clock))
        data = data.copy(purchases = data.purchases.map { if (it.id == purchaseId) canceled else it })
    }

    override suspend fun deletePurchase(purchaseId: String) = write {
        val purchase = data.purchase(purchaseId)
        if (purchase.hasPayments) throw PurchaseHasPaymentsException()
        data = data.copy(purchases = data.purchases.filterNot { it.id == purchaseId })
    }

    override suspend fun registerPayment(input: NewPayment): String = write { addPayment(input).id }

    override suspend fun deletePayment(paymentId: String) = write {
        val payment = data.payments.first { it.id == paymentId }
        val returned = payment.allocations.associate { it.installmentId to it.amount }
        data = data.copy(
            purchases = data.purchases.map { purchase ->
                purchase.copy(
                    installments = purchase.installments.map { installment ->
                        val amount = returned[installment.id] ?: return@map installment
                        installment.copy(paidAmount = installment.paidAmount - amount, paidAt = null)
                    },
                )
            },
            payments = data.payments.filterNot { it.id == paymentId },
        )
    }

    override suspend fun paymentsOfCustomer(customerId: String): List<Payment> = read { it.paymentsOf(customerId) }

    override suspend fun paymentsOfPurchase(purchaseId: String): List<Payment> = read { it.paymentsOfPurchase(purchaseId) }

    override suspend fun openInstallmentsDueUntil(until: LocalDate): List<OpenInstallment> =
        read { it.openInstallmentsDueUntil(until) }

    // --- helpers ---

    private suspend fun <T> read(block: (SalesSnapshot) -> T): T = mutex.withLock { block(data) }

    private suspend fun <T> write(block: () -> T): T {
        val result = mutex.withLock(action = block)
        _changes.value += 1
        return result
    }

    private fun ensurePhoneFree(phone: String, exceptId: String?) {
        val owner = data.customers.firstOrNull { it.active && it.customer.phone == phone && it.customer.id != exceptId }
        if (owner != null) throw DuplicatePhoneException(owner.customer.name)
    }

    private fun ensureProductNameFree(name: String, exceptId: String?) {
        val taken = data.products.any { it.active && it.id != exceptId && it.name.equals(name.trim(), ignoreCase = true) }
        if (taken) throw DuplicateProductException()
    }

    private fun addPurchase(input: NewPurchase, source: PurchaseSource): Purchase {
        val purchase = data.buildPurchase(newId(), input, source)
        data = data.copy(purchases = data.purchases + purchase)
        return purchase
    }

    private fun addPayment(input: NewPayment): Payment {
        val id = newId()
        data = data.withPayment(id, input)
        return data.payments.last()
    }

    private fun seed() {
        val camiseta = Product(newId(), "Camiseta", Money(6000), active = true)
        val bone = Product(newId(), "Boné", Money(3500), active = true)
        val caneca = Product(newId(), "Caneca", Money(2500), active = true)
        val moletom = Product(newId(), "Moletom", Money(12000), active = true)
        val ecobag = Product(newId(), "Ecobag", Money(3000), active = true)
        val chaveiro = Product(newId(), "Chaveiro", Money(1200), active = true)
        // Services sit in the same catalog as products: a sale of one is quantity 1.
        val escova = Product(newId(), "Escova", Money(6000), active = true)
        val manicure = Product(newId(), "Manicure", Money(3500), active = true)

        val maria = Customer(newId(), "Maria Silva", "+5511999998888", null)
        val joao = Customer(newId(), "João Souza", "+5511988887777", "Prefere pagar no dia 10")
        val ana = Customer(newId(), "Ana Lima", "+5521977776666", null)
        val pedro = Customer(newId(), "Pedro Alves", "+5531966665555", null)
        val juliana = Customer(newId(), "Juliana Costa", "+5541955554444", null)
        val lucas = Customer(newId(), "Lucas Martins", "+5511944443333", null)
        val fernanda = Customer(newId(), "Fernanda Rocha", "+5521933332222", "Cliente desde 2025")
        data = SalesSnapshot(
            customers = listOf(maria, joao, ana, pedro, juliana, lucas, fernanda).map { CustomerRecord(it, active = true) },
            products = listOf(camiseta, bone, caneca, moletom, ecobag, chaveiro, escova, manicure),
            purchases = emptyList(),
        )

        val today = clock.today()
        fun buy(
            customer: Customer,
            date: LocalDate,
            count: Int,
            vararg items: Pair<Product, Int>,
            source: PurchaseSource = PurchaseSource.APP,
            notes: String? = null,
        ) = addPurchase(
            NewPurchase(customer.id, items.map { NewPurchaseItem(it.first.id, it.second) }, count, date, null, notes),
            source,
        )
        fun pay(customer: Customer, cents: Long, date: LocalDate) {
            addPayment(NewPayment(customer.id, Money(cents), date))
        }

        // Lucas pays every installment on its due date.
        val lucasPurchase = buy(lucas, today.minusMonths(5).minusDays(2), 6, moletom to 2)
        buy(fernanda, today.minusMonths(5).plusDays(6), 1, bone to 2)
        buy(maria, today.minusMonths(4).minusDays(4), 1, ecobag to 1)
        // Pedro paid less than the third installment and nothing since.
        buy(pedro, today.minusMonths(4).minusDays(10), 4, moletom to 1, camiseta to 1)
        buy(joao, today.minusMonths(3).minusDays(1), 1, moletom to 1)
        buy(fernanda, today.minusMonths(2).minusDays(3), 1, chaveiro to 5)
        // Ana has not paid her first installment yet.
        buy(
            ana,
            today.minusMonths(2),
            2,
            caneca to 2,
            bone to 1,
            source = PurchaseSource.WHATSAPP,
            notes = "Presente de aniversário",
        )
        buy(juliana, today.minusMonths(1).minusDays(12), 1, ecobag to 2, chaveiro to 3)
        buy(maria, today.minusMonths(1).minusDays(5), 3, camiseta to 1)
        buy(juliana, today.minusDays(20), 2, caneca to 4)
        buy(fernanda, today.minusDays(15), 3, camiseta to 3, source = PurchaseSource.WHATSAPP)
        buy(joao, today.minusDays(3), 1, bone to 1)
        // Services: a manicure paid on the spot and an "Escova R$ 60 em 2x" not due yet.
        buy(fernanda, today.minusDays(9), 1, manicure to 1)
        buy(juliana, today.minusDays(2), 2, escova to 1)

        lucasPurchase.installments.filter { !it.dueDate.isAfter(today) }.forEach {
            pay(lucas, it.amount.cents, it.dueDate)
        }
        pay(pedro, 4500, today.minusMonths(3).minusDays(12))
        pay(pedro, 4500, today.minusMonths(2).minusDays(8))
        pay(pedro, 3000, today.minusMonths(1).minusDays(5))
        pay(maria, 2000, today.minusDays(6))
    }
}

/** Demo mode needs no login: every step succeeds at once. */
class DemoAuthGateway : AuthGateway {
    private val _state = MutableStateFlow(AuthState.SIGNED_IN)
    override val state: StateFlow<AuthState> = _state.asStateFlow()
    override val userId: String? get() = if (_state.value == AuthState.SIGNED_IN) "demo" else null

    override suspend fun signIn(email: String, password: String) {
        _state.value = AuthState.SIGNED_IN
    }

    override suspend fun signOut() {
        _state.value = AuthState.SIGNED_OUT
    }

    override suspend fun signInWithGoogle(idToken: String, rawNonce: String) {
        _state.value = AuthState.SIGNED_IN
    }

    override suspend fun signUp(email: String, password: String) = Unit

    override suspend fun confirmSignUp(email: String, code: String) {
        _state.value = AuthState.SIGNED_IN
    }

    override suspend fun resendSignUpCode(email: String) = Unit

    override suspend fun sendPasswordReset(email: String) = Unit

    override suspend fun resetPassword(email: String, code: String, newPassword: String) {
        _state.value = AuthState.SIGNED_IN
    }

    override val hasPassword: Boolean = true

    override suspend fun changePassword(newPassword: String) = Unit

    override suspend fun deleteAccount() {
        _state.value = AuthState.SIGNED_OUT
    }
}

/** Demo shop, kept in memory like the rest of the demo data. */
class DemoShopRemote : ShopRemote {
    private var shop = ShopSettings(name = "Loja da Ana")

    override suspend fun load(): ShopSettings = shop

    override suspend fun save(settings: ShopSettings) {
        shop = settings
    }
}

/** Demo mode has everything open, like the server while Pro is switched off. */
class DemoPlanRemote(private val plan: Plan = Plan.OPEN) : PlanRemote {
    override suspend fun load(): Plan = plan
}
