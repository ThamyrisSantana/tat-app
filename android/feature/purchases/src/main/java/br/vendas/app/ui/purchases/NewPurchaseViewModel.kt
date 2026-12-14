package br.vendas.app.ui.purchases

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.core.ui.R
import br.vendas.app.data.PurchaseHasPaymentsException
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.InstallmentPlan
import br.vendas.app.domain.Interest
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.domain.PlannedInstallment
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.sum
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.UserMessage
import br.vendas.app.ui.common.UserMessages
import br.vendas.app.ui.common.failureOf
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.navigation.NewPurchaseRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** [unitPrice] is the product's price, or the price it was sold for when editing a purchase. */
data class CartItem(val product: Product, val quantity: Int, val unitPrice: Money = product.price) {
    val subtotal: Money get() = unitPrice * quantity
}

/** What the seller can change in a sale, to tell whether an edit changed anything. */
internal data class SaleDraft(
    val customerId: String?,
    val items: List<Pair<String, Int>>,
    /** 1 means cash. */
    val installmentCount: Int,
    val purchaseDate: LocalDate,
    val firstDueDate: LocalDate?,
    val notes: String,
    val interestBasisPoints: Int?,
)

/**
 * The cart of a purchase being edited: one row per product (repeated products are merged), each
 * at the price it was sold for. A product that no longer exists in [products] is rebuilt from the item.
 */
internal fun cartOf(purchase: Purchase, products: List<Product>): List<CartItem> {
    val byId = products.associateBy { it.id }
    return purchase.items
        .groupBy { it.productId }
        .map { (productId, items) ->
            val first = items.first()
            val price = items.maxOf { it.unitPrice }
            val product = byId[productId] ?: Product(productId, first.productName, price, active = false)
            CartItem(product, items.sumOf { it.quantity }, price)
        }
}

@HiltViewModel
class NewPurchaseViewModel internal constructor(
    private val repository: SalesRepository,
    private val messages: UserMessages,
    route: NewPurchaseRoute,
    private val text: AppText,
    private val clock: Clock,
    /** Holds the sale being typed, so it survives Android killing the app in the background. */
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    /** Reads the route the screen was opened with; unit tests pass the route directly. */
    @Inject
    constructor(
        repository: SalesRepository,
        messages: UserMessages,
        savedStateHandle: SavedStateHandle,
        text: AppText,
        clock: Clock,
    ) : this(repository, messages, savedStateHandle.toRoute<NewPurchaseRoute>(), text, clock, savedStateHandle)

    private val initialCustomerId = route.customerId

    /**
     * The sale typed before Android killed the app, put back once the screen has loaded. While it
     * waits, nothing is saved, so a failed load cannot overwrite it.
     */
    private var pendingRestore: SavedSale? = decodeSavedSale(savedState[SAVED_SALE_KEY])

    /** Set when an existing purchase is being edited instead of a new one recorded. */
    val editingPurchaseId: String? = route.purchaseId
    val isEditing: Boolean get() = editingPurchaseId != null

    /**
     * True when the purchase being edited already has payments: only its date and note can change,
     * since new items or installments would no longer match what was paid.
     */
    var locked by mutableStateOf(false)
        private set

    /** The purchase as it was loaded, to tell whether the seller changed anything. Null for a new sale. */
    private var original by mutableStateOf<SaleDraft?>(null)

    /** Prices the edited purchase's items were sold for. They stay when an item is added again, as on the server. */
    private var keptPrices: Map<String, Money> = emptyMap()

    /**
     * True when the customer can be picked here: a sale started without one (from the home screen),
     * or an edited purchase with nothing paid yet.
     */
    val canChangeCustomer: Boolean get() = if (isEditing) !locked else initialCustomerId == null

    var customer by savedField<Customer?>(null)
        private set

    /** Customers to pick from, when [canChangeCustomer]. */
    var customers by mutableStateOf<List<CustomerBalance>>(emptyList())
        private set
    var products by mutableStateOf<List<Product>>(emptyList())
    var loading by mutableStateOf(true)
        private set
    var loadFailure by mutableStateOf<LoadState.Failed?>(null)
        private set

    /** Change it through [add] and [changeQuantity], which also save it. */
    val cart = mutableStateListOf<CartItem>()
    var purchaseDate by savedField(clock.today())
    var onInstallments by savedField(false)
    var installmentCount by savedField(InstallmentPlan.MIN_INSTALLMENTS)

    /** Null follows the purchase date (one month later). */
    var customFirstDueDate by savedField<LocalDate?>(null)
    var notes by savedField("")

    /** The interest percent as typed ("10", "2,5"); empty is no interest. Only used with installments. */
    var interestText by savedField("")
    var saving by mutableStateOf(false)
    var saveError by mutableStateOf<String?>(null)
    var saved by mutableStateOf(false)

    /** What the products cost, before interest. */
    val subtotal: Money get() = cart.map { it.subtotal }.sum()

    /** The typed interest in basis points (1050 = 10.5%), 0 without installments, or null when it does not read. */
    val interestBasisPoints: Int? get() = if (onInstallments) Interest.parsePercent(interestText) else 0

    /** The interest added on top of [subtotal]; zero while the field does not read. */
    val interest: Money get() = Interest.amount(subtotal, interestBasisPoints ?: 0)

    val total: Money get() = subtotal + interest

    /** What is still missing before the sale can be saved, or null when nothing is. */
    val missing: String?
        get() = when {
            customer == null && cart.isEmpty() -> text.get(R.string.sale_missing_both)
            customer == null -> text.get(R.string.sale_missing_customer)
            cart.isEmpty() -> text.get(R.string.sale_missing_product)
            else -> null
        }

    /** True once the seller has typed something that leaving the screen would throw away. */
    val hasUnsavedChanges: Boolean
        get() {
            if (saved) return false
            original?.let { return it != draft() }
            return hasUnsavedSale(
                cartIsEmpty = cart.isEmpty(),
                notes = notes,
                onInstallments = onInstallments,
                purchaseDate = purchaseDate,
                customFirstDueDate = customFirstDueDate,
                today = clock.today(),
            )
        }

    private fun draft() = SaleDraft(
        customerId = customer?.id,
        items = cart.map { it.product.id to it.quantity },
        installmentCount = if (onInstallments) installmentCount else 1,
        purchaseDate = purchaseDate,
        firstDueDate = if (onInstallments) firstDueDate else null,
        notes = notes.trim(),
        interestBasisPoints = interestBasisPoints,
    )

    val firstDueDate: LocalDate
        get() = customFirstDueDate ?: InstallmentPlan.defaultFirstDueDate(purchaseDate)

    val plan: List<PlannedInstallment>
        get() = if (onInstallments && total.cents >= installmentCount) {
            InstallmentPlan.calculate(total, installmentCount, firstDueDate)
        } else {
            emptyList()
        }

    init {
        load()
    }

    fun load() {
        loadFailure = null
        loading = true
        viewModelScope.launch {
            try {
                if (editingPurchaseId != null) {
                    loadPurchase(editingPurchaseId)
                } else {
                    if (initialCustomerId != null) {
                        customer = repository.customer(initialCustomerId)
                    } else {
                        customers = sellableCustomers()
                    }
                    products = repository.products()
                }
                restoreSavedSale()
            } catch (e: Exception) {
                loadFailure = failureOf(e, text)
            } finally {
                loading = false
            }
        }
    }

    /** Customers that can get a new sale: removed ones still listed because they owe cannot. */
    private suspend fun sellableCustomers() =
        repository.customerBalances().filterNot { it.removed }.sortedBy { it.name.lowercase() }

    /** Fills the screen with the purchase being edited. */
    private suspend fun loadPurchase(purchaseId: String) {
        val purchase = repository.purchase(purchaseId)
        val allProducts = repository.products(includeInactive = true)
        customer = repository.customer(purchase.customerId)
        locked = purchase.hasPayments
        if (!locked) customers = sellableCustomers()
        products = allProducts.filter { it.active }
        keptPrices = purchase.items.associate { it.productId to it.unitPrice }
        cart.clear()
        cart.addAll(cartOf(purchase, allProducts))
        purchaseDate = purchase.purchaseDate
        onInstallments = purchase.paymentType == PaymentType.INSTALLMENTS
        installmentCount = if (onInstallments) purchase.installmentCount else InstallmentPlan.MIN_INSTALLMENTS
        val firstDue = purchase.installments.minByOrNull { it.number }?.dueDate
        customFirstDueDate = firstDue?.takeIf { it != InstallmentPlan.defaultFirstDueDate(purchase.purchaseDate) }
        notes = purchase.notes.orEmpty()
        interestText = if (purchase.interestBasisPoints > 0) Interest.formatPercent(purchase.interestBasisPoints, Locale.getDefault()) else ""
        original = draft()
    }

    /**
     * Compose state that also saves the sale when the seller changes it. Plain `mutableStateOf`
     * would keep the value only in memory, which Android throws away with the process.
     */
    private fun <T> savedField(initial: T) = object : ReadWriteProperty<Any?, T> {
        private val state = mutableStateOf(initial)

        override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            state.value = value
            persist()
        }
    }

    /** Writes the sale being typed to [savedState]. */
    private fun persist() {
        if (pendingRestore != null || saved) return
        savedState[SAVED_SALE_KEY] = SavedSale(
            customer = customer?.toSaved(),
            items = cart.map { it.toSaved() },
            purchaseDate = purchaseDate.toString(),
            onInstallments = onInstallments,
            installmentCount = installmentCount,
            customFirstDueDate = customFirstDueDate?.toString(),
            notes = notes,
            interestText = interestText,
        ).encode()
    }

    /**
     * Puts back the sale typed before the app was killed, over what was just loaded. A customer
     * fixed by the route stays. A purchase that has payments takes back only its date and note,
     * the only things it lets the seller change (a payment may have come in meanwhile).
     */
    private fun restoreSavedSale() {
        val sale = pendingRestore ?: return
        pendingRestore = null
        if (!locked) {
            if (canChangeCustomer) customer = sale.customer?.toCustomer()
            cart.clear()
            cart.addAll(sale.items.map { it.toCartItem() })
            onInstallments = sale.onInstallments
            installmentCount = sale.installmentCount
            customFirstDueDate = sale.customFirstDueDate()
            interestText = sale.interestText
        }
        purchaseDate = sale.purchaseDate()
        notes = sale.notes
        persist()
    }

    fun selectCustomer(balance: CustomerBalance) {
        customer = Customer(balance.customerId, balance.name, balance.phone, notes = null)
    }

    var creatingCustomer by mutableStateOf(false)
        private set
    var createCustomerError by mutableStateOf<String?>(null)
        private set

    /** Registers a customer from the picker and picks them; [onDone] closes the picker. */
    fun createCustomerAndSelect(name: String, phone: String, onDone: () -> Unit) {
        val normalizedPhone = PhoneNumbers.normalize(phone)
        createCustomerError = when {
            name.isBlank() -> text.get(R.string.name_required)
            normalizedPhone == null -> text.get(R.string.phone_invalid)
            else -> null
        }
        if (createCustomerError != null || normalizedPhone == null) return
        creatingCustomer = true
        viewModelScope.launch {
            try {
                val created = repository.createCustomer(CustomerInput(name.trim(), normalizedPhone, notes = null))
                customer = created
                customers = sellableCustomers()
                onDone()
            } catch (e: Exception) {
                createCustomerError = text.friendlyError(e)
            } finally {
                creatingCustomer = false
            }
        }
    }

    fun clearCreateCustomerError() {
        createCustomerError = null
    }

    fun add(product: Product) {
        val index = cart.indexOfFirst { it.product.id == product.id }
        if (index >= 0) {
            cart[index] = cart[index].copy(quantity = cart[index].quantity + 1)
        } else {
            cart += CartItem(product, 1, keptPrices[product.id] ?: product.price)
        }
        persist()
    }

    var creatingProduct by mutableStateOf(false)
        private set
    var createProductError by mutableStateOf<String?>(null)
        private set

    /** Creates a product from the picker and adds it to the cart; [onDone] closes the picker. */
    fun createProductAndAdd(name: String, price: Money, onDone: () -> Unit) {
        creatingProduct = true
        createProductError = null
        viewModelScope.launch {
            try {
                val product = repository.createProduct(name, price)
                products = repository.products()
                add(product)
                onDone()
            } catch (e: Exception) {
                createProductError = text.friendlyError(e)
            } finally {
                creatingProduct = false
            }
        }
    }

    fun clearCreateProductError() {
        createProductError = null
    }

    fun changeQuantity(item: CartItem, delta: Int) {
        val index = cart.indexOf(item)
        val quantity = item.quantity + delta
        if (quantity <= 0) cart.removeAt(index) else cart[index] = item.copy(quantity = quantity)
        persist()
    }

    fun save() {
        val customer = customer
        saveError = when {
            customer == null -> text.get(R.string.sale_choose_customer)
            cart.isEmpty() -> text.get(R.string.sale_add_product)
            locked -> null
            onInstallments && total.cents < installmentCount -> text.get(R.string.sale_amount_too_low, installmentCount)
            onInstallments && firstDueDate.isBefore(purchaseDate) -> text.get(R.string.sale_due_before_purchase)
            interestBasisPoints == null -> text.get(R.string.sale_interest_invalid)
            else -> null
        }
        if (saveError != null || customer == null) return
        if (editingPurchaseId != null) {
            saveEdit(editingPurchaseId, customer)
            return
        }
        saving = true
        val total = total
        viewModelScope.launch {
            try {
                val purchaseId = repository.createPurchase(newPurchase(customer))
                // Undoing cancels the sale: it stays in the customer's history as canceled.
                messages.show(
                    UserMessage(
                        text = text.get(R.string.sale_recorded, total.format()),
                        undoneText = text.get(R.string.sale_canceled),
                        undo = { repository.cancelPurchase(purchaseId) },
                    ),
                )
                saved = true
            } catch (e: Exception) {
                saveError = text.friendlyError(e)
            } finally {
                saving = false
            }
        }
    }

    private fun newPurchase(customer: Customer) = NewPurchase(
        customerId = customer.id,
        items = cart.map { NewPurchaseItem(it.product.id, it.quantity) },
        installmentCount = if (onInstallments) installmentCount else 1,
        purchaseDate = purchaseDate,
        firstDueDate = if (onInstallments) firstDueDate else null,
        notes = notes.trim().ifEmpty { null },
        interestBasisPoints = interestBasisPoints ?: 0,
    )

    /** With payments only the date and the note are sent; otherwise the whole sale is replaced. */
    private fun saveEdit(purchaseId: String, customer: Customer) {
        saving = true
        viewModelScope.launch {
            try {
                if (locked) {
                    repository.updatePurchaseDetails(purchaseId, purchaseDate, notes.trim().ifEmpty { null })
                } else {
                    repository.updatePurchase(purchaseId, newPurchase(customer))
                }
                messages.show(UserMessage(text.get(R.string.sale_updated)))
                saved = true
            } catch (e: PurchaseHasPaymentsException) {
                // A payment was recorded since the screen opened (on another phone, for example).
                saveError = text.get(R.string.sale_edit_has_payments)
            } catch (e: Exception) {
                saveError = text.friendlyError(e)
            } finally {
                saving = false
            }
        }
    }
}

/**
 * Whether a sale being typed holds anything worth asking about before leaving: products, a note,
 * installments, or a date the seller changed. A customer picked alone does not count, since picking
 * her again takes one tap.
 */
internal fun hasUnsavedSale(
    cartIsEmpty: Boolean,
    notes: String,
    onInstallments: Boolean,
    purchaseDate: LocalDate,
    customFirstDueDate: LocalDate?,
    today: LocalDate,
): Boolean = !cartIsEmpty || notes.isNotBlank() || onInstallments || purchaseDate != today || customFirstDueDate != null
