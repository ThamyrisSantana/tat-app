package br.vendas.app.ui.purchases

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.R
import br.vendas.app.data.PurchaseHasPaymentsException
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.InstallmentPlan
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
import br.vendas.app.ui.common.DateChip
import br.vendas.app.ui.common.ErrorBox
import br.vendas.app.ui.common.LoadingBox
import br.vendas.app.ui.common.UserMessage
import br.vendas.app.ui.common.UserMessages
import br.vendas.app.ui.common.formatFull
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.CardShape
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.DialogConfirmButton
import br.vendas.app.ui.design.DialogDismissButton
import br.vendas.app.ui.design.DialogTitle
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.design.SegmentedChoice
import br.vendas.app.ui.design.Stepper
import br.vendas.app.ui.design.TextLink
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.navigation.NewPurchaseRoute
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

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
class NewPurchaseViewModel @Inject constructor(
    private val repository: SalesRepository,
    private val messages: UserMessages,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<NewPurchaseRoute>()
    private val initialCustomerId = route.customerId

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

    var customer by mutableStateOf<Customer?>(null)
        private set
    /** Customers to pick from, when [canChangeCustomer]. */
    var customers by mutableStateOf<List<CustomerBalance>>(emptyList())
        private set
    var products by mutableStateOf<List<Product>>(emptyList())
    var loading by mutableStateOf(true)
        private set
    var loadError by mutableStateOf<String?>(null)

    val cart = mutableStateListOf<CartItem>()
    var purchaseDate by mutableStateOf(today())
    var onInstallments by mutableStateOf(false)
    var installmentCount by mutableStateOf(InstallmentPlan.MIN_INSTALLMENTS)

    /** Null follows the purchase date (one month later). */
    var customFirstDueDate by mutableStateOf<LocalDate?>(null)
    var notes by mutableStateOf("")
    var saving by mutableStateOf(false)
    var saveError by mutableStateOf<String?>(null)
    var saved by mutableStateOf(false)

    val total: Money get() = cart.map { it.subtotal }.sum()

    /** What is still missing before the sale can be saved, or null when nothing is. */
    val missing: String?
        get() = when {
            customer == null && cart.isEmpty() -> AppText.get(R.string.sale_missing_both)
            customer == null -> AppText.get(R.string.sale_missing_customer)
            cart.isEmpty() -> AppText.get(R.string.sale_missing_product)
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
                today = today(),
            )
        }

    private fun draft() = SaleDraft(
        customerId = customer?.id,
        items = cart.map { it.product.id to it.quantity },
        installmentCount = if (onInstallments) installmentCount else 1,
        purchaseDate = purchaseDate,
        firstDueDate = if (onInstallments) firstDueDate else null,
        notes = notes.trim(),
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
        loadError = null
        loading = true
        viewModelScope.launch {
            try {
                if (editingPurchaseId != null) {
                    loadPurchase(editingPurchaseId)
                } else {
                    if (initialCustomerId != null) {
                        customer = repository.customer(initialCustomerId)
                    } else {
                        customers = repository.customerBalances().sortedBy { it.name.lowercase() }
                    }
                    products = repository.products()
                }
            } catch (e: Exception) {
                loadError = friendlyError(e)
            } finally {
                loading = false
            }
        }
    }

    /** Fills the screen with the purchase being edited. */
    private suspend fun loadPurchase(purchaseId: String) {
        val purchase = repository.purchase(purchaseId)
        val allProducts = repository.products(includeInactive = true)
        customer = repository.customer(purchase.customerId)
        locked = purchase.hasPayments
        if (!locked) customers = repository.customerBalances().sortedBy { it.name.lowercase() }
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
        original = draft()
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
            name.isBlank() -> AppText.get(R.string.name_required)
            normalizedPhone == null -> AppText.get(R.string.phone_invalid)
            else -> null
        }
        if (createCustomerError != null || normalizedPhone == null) return
        creatingCustomer = true
        viewModelScope.launch {
            try {
                val created = repository.createCustomer(CustomerInput(name.trim(), normalizedPhone, notes = null))
                customer = created
                customers = repository.customerBalances().sortedBy { it.name.lowercase() }
                onDone()
            } catch (e: Exception) {
                createCustomerError = friendlyError(e)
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
                createProductError = friendlyError(e)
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
    }

    fun save() {
        val customer = customer
        saveError = when {
            customer == null -> AppText.get(R.string.sale_choose_customer)
            cart.isEmpty() -> AppText.get(R.string.sale_add_product)
            locked -> null
            onInstallments && total.cents < installmentCount -> AppText.get(R.string.sale_amount_too_low, installmentCount)
            onInstallments && firstDueDate.isBefore(purchaseDate) -> AppText.get(R.string.sale_due_before_purchase)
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
                        text = AppText.get(R.string.sale_recorded, total.format()),
                        undoneText = AppText.get(R.string.sale_canceled),
                        undo = { repository.cancelPurchase(purchaseId) },
                    ),
                )
                saved = true
            } catch (e: Exception) {
                saveError = friendlyError(e)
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
                messages.show(UserMessage(AppText.get(R.string.sale_updated)))
                saved = true
            } catch (e: PurchaseHasPaymentsException) {
                // A payment was recorded since the screen opened (on another phone, for example).
                saveError = AppText.get(R.string.sale_edit_has_payments)
            } catch (e: Exception) {
                saveError = friendlyError(e)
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

@Composable
fun NewPurchaseScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: NewPurchaseViewModel = hiltViewModel(),
) {
    var picking by remember { mutableStateOf(false) }
    var pickingCustomer by remember { mutableStateOf(false) }
    // A sale started from the home screen opens the customer picker once, right away.
    var askedForCustomer by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel.saved) { if (viewModel.saved) onSaved() }
    LaunchedEffect(viewModel.loading) {
        if (!viewModel.loading && viewModel.canChangeCustomer && viewModel.customer == null && !askedForCustomer) {
            askedForCustomer = true
            pickingCustomer = true
        }
    }

    var showNotes by rememberSaveable { mutableStateOf(false) }
    val colors = AppTheme.colors

    // Leaving with products or other details filled in asks first, whether through the X, the
    // back button or the back gesture. While the sale is being saved, back does nothing.
    // The pickers are dialogs and handle back on their own.
    var confirmingDiscard by remember { mutableStateOf(false) }
    val leave: () -> Unit = {
        if (viewModel.hasUnsavedChanges) {
            if (!viewModel.saving) confirmingDiscard = true
        } else if (!viewModel.saving) {
            onBack()
        }
    }
    BackHandler(enabled = viewModel.hasUnsavedChanges || viewModel.saving, onBack = leave)

    Column(Modifier.fillMaxSize()) {
        val customer = viewModel.customer
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(AppIcons.Close, stringResource(R.string.close_without_saving), leave)
            Text(
                stringResource(if (viewModel.isEditing) R.string.sale_edit_title else R.string.add_sale),
                style = AppTheme.type.pageTitle,
                color = colors.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Spacer(Modifier.width(44.dp))
        }
        when {
            viewModel.loadError != null -> ErrorBox(viewModel.loadError!!, viewModel::load)
            viewModel.loading -> LoadingBox()
            else -> {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (viewModel.locked) LockedNotice()

                    // Who and when.
                    Row(
                        Modifier.fillMaxWidth().clip(CardShape).background(colors.card).padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (customer == null) {
                            PrimaryButton(stringResource(R.string.sale_pick_customer), onClick = { pickingCustomer = true }, icon = AppIcons.Person, modifier = Modifier.weight(1f))
                        } else {
                            Avatar(customer.name)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(stringResource(R.string.customer_label), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = colors.muted)
                                Text(customer.name, style = MaterialTheme.typography.titleSmall, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (viewModel.canChangeCustomer) TextLink(stringResource(R.string.action_change), onClick = { pickingCustomer = true })
                        }
                        Box(Modifier.padding(horizontal = 8.dp).width(1.dp).height(32.dp).background(colors.divider))
                        DateChip(viewModel.purchaseDate, onDateChange = { viewModel.purchaseDate = it }, contentDescription = stringResource(R.string.purchase_date))
                    }

                    // What.
                    Panel(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 12.dp)) {
                        viewModel.cart.forEachIndexed { index, item ->
                            CartRow(item, viewModel::changeQuantity, editable = !viewModel.locked)
                            if (!viewModel.locked || index < viewModel.cart.lastIndex) RowDivider()
                        }
                        if (!viewModel.locked) {
                            Row(
                                Modifier
                                    .padding(top = 10.dp)
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .clip(PillShape)
                                    .dashedBorder(colors.fieldBorder)
                                    .clickable(role = Role.Button) { picking = true },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(AppIcons.Plus, contentDescription = null, tint = colors.inverseCard, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.product_add), style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), color = colors.inverseCard)
                            }
                        }
                    }

                    // How.
                    Panel(contentPadding = PaddingValues(14.dp)) {
                        Text(stringResource(R.string.payment_label), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = colors.muted)
                        if (viewModel.locked) {
                            // The plan cannot change while payments exist: it is only described.
                            Text(
                                if (viewModel.onInstallments) {
                                    stringResource(R.string.sale_plan_installments, viewModel.installmentCount)
                                } else {
                                    stringResource(R.string.payment_cash)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ink,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        } else {
                            SegmentedChoice(
                                options = listOf(false to stringResource(R.string.payment_cash), true to stringResource(R.string.payment_installments)),
                                selected = viewModel.onInstallments,
                                onSelect = { viewModel.onInstallments = it },
                                modifier = Modifier.padding(top = 12.dp),
                            )
                            if (viewModel.onInstallments) InstallmentOptions(viewModel)
                        }
                    }

                    if (showNotes || viewModel.notes.isNotEmpty()) {
                        OutlinedTextField(
                            shape = FieldShape,
                            colors = fieldColors(),
                            value = viewModel.notes,
                            onValueChange = { viewModel.notes = it },
                            label = { Text(stringResource(R.string.field_notes)) },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        TextLink(stringResource(R.string.notes_add), onClick = { showNotes = true })
                    }
                    viewModel.saveError?.let { Text(it, color = colors.dangerText) }
                    Spacer(Modifier.height(8.dp))
                }

                // Total and save, always in view.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .shadow(16.dp, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), ambientColor = colors.ink, spotColor = colors.ink)
                        .background(colors.card, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(stringResource(R.string.total), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        Text(viewModel.total.format(), style = MaterialTheme.typography.headlineSmall, color = colors.ink)
                        viewModel.missing?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        }
                    }
                    PrimaryButton(
                        text = stringResource(
                            when {
                                viewModel.saving -> R.string.action_saving
                                viewModel.isEditing -> R.string.sale_save_changes
                                else -> R.string.sale_save
                            },
                        ),
                        onClick = viewModel::save,
                        // An edit with nothing changed has nothing to save.
                        enabled = !viewModel.saving && viewModel.missing == null && (!viewModel.isEditing || viewModel.hasUnsavedChanges),
                    )
                }
            }
        }
    }

    if (confirmingDiscard) {
        ConfirmDialog(
            title = stringResource(if (viewModel.isEditing) R.string.sale_edit_discard_title else R.string.sale_discard_title),
            message = stringResource(if (viewModel.isEditing) R.string.sale_edit_discard_body else R.string.sale_discard_body),
            confirmText = stringResource(R.string.sale_discard_confirm),
            dismissText = stringResource(R.string.sale_discard_keep),
            icon = AppIcons.Trash,
            onConfirm = {
                confirmingDiscard = false
                onBack()
            },
            onDismiss = { confirmingDiscard = false },
        )
    }

    if (picking) {
        ProductPicker(
            products = viewModel.products,
            onPick = {
                viewModel.add(it)
                picking = false
            },
            creating = viewModel.creatingProduct,
            createError = viewModel.createProductError,
            onCreate = { name, price -> viewModel.createProductAndAdd(name, price) { picking = false } },
            onClearCreateError = viewModel::clearCreateProductError,
            onDismiss = { picking = false },
        )
    }

    if (pickingCustomer) {
        CustomerPicker(
            customers = viewModel.customers,
            onPick = {
                viewModel.selectCustomer(it)
                pickingCustomer = false
            },
            creating = viewModel.creatingCustomer,
            createError = viewModel.createCustomerError,
            onCreate = { name, phone -> viewModel.createCustomerAndSelect(name, phone) { pickingCustomer = false } },
            onClearCreateError = viewModel::clearCreateCustomerError,
            onDismiss = { pickingCustomer = false },
        )
    }
}

/**
 * Lets the user pick who is buying by name or number or, when the customer
 * is not registered yet, register them right here (name and WhatsApp).
 */
@Composable
private fun CustomerPicker(
    customers: List<CustomerBalance>,
    onPick: (CustomerBalance) -> Unit,
    creating: Boolean,
    createError: String?,
    onCreate: (name: String, phone: String) -> Unit,
    onClearCreateError: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    // Non-null while the dialog shows the "new customer" form.
    var newName by remember { mutableStateOf<String?>(null) }
    var newPhone by remember { mutableStateOf("") }

    val trimmed = query.trim()
    val digits = trimmed.filter { it.isDigit() }
    // A query made only of digits, spaces and phone symbols is a number, not a name.
    val queryIsNumber = digits.isNotEmpty() && trimmed.all { it.isDigit() || it in " ()-+" }
    val visible = customers.filter {
        it.name.contains(trimmed, ignoreCase = true) || (queryIsNumber && it.phone.contains(digits))
    }
    val formName = newName
    val suggestedName = trimmed.split(" ").joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

    fun startCreating() {
        onClearCreateError()
        if (queryIsNumber) {
            newName = ""
            newPhone = trimmed
        } else {
            newName = suggestedName
            newPhone = ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.colors.card,
        title = { DialogTitle(stringResource(if (formName == null) R.string.picker_who else R.string.add_customer), onClose = onDismiss) },
        text = {
            if (formName == null) {
                Column {
                    OutlinedTextField(
                        shape = FieldShape,
                        colors = fieldColors(),
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.picker_name_or_number)) },
                        leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) { Icon(AppIcons.Close, contentDescription = stringResource(R.string.action_clear)) }
                            }
                        },
                        singleLine = true,
                    )
                    if (visible.isEmpty()) {
                        Text(
                            stringResource(if (customers.isEmpty()) R.string.customers_empty else R.string.customers_none_found),
                            color = AppTheme.colors.muted,
                            modifier = Modifier.padding(top = 16.dp),
                        )
                    }
                    LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                        items(visible, key = { it.customerId }) { customer ->
                            Row(
                                Modifier.fillMaxWidth().clickable(role = Role.Button) { onPick(customer) }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(customer.name, size = 36.dp)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(customer.name, color = AppTheme.colors.ink)
                                    Text(
                                        PhoneNumbers.format(customer.phone),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppTheme.colors.muted,
                                    )
                                }
                            }
                            RowDivider()
                        }
                    }
                    PrimaryButton(
                        text = if (trimmed.isNotEmpty() && !queryIsNumber && visible.none { it.name.equals(trimmed, ignoreCase = true) }) {
                            stringResource(R.string.register_named, suggestedName)
                        } else {
                            stringResource(R.string.add_customer)
                        },
                        icon = AppIcons.Plus,
                        onClick = ::startCreating,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                }
            } else {
                Column {
                    OutlinedTextField(
                        shape = FieldShape,
                        colors = fieldColors(),
                        value = formName,
                        onValueChange = {
                            newName = it
                            if (createError != null) onClearCreateError()
                        },
                        label = { Text(stringResource(R.string.field_name)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    )
                    OutlinedTextField(
                        shape = FieldShape,
                        colors = fieldColors(),
                        value = newPhone,
                        onValueChange = {
                            newPhone = it
                            if (createError != null) onClearCreateError()
                        },
                        label = { Text(stringResource(R.string.field_whatsapp)) },
                        placeholder = { Text(stringResource(R.string.field_whatsapp_placeholder)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        stringResource(R.string.picker_customer_saved_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.muted,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    createError?.let {
                        Text(it, color = AppTheme.colors.dangerText, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            if (formName != null) {
                DialogConfirmButton(
                    stringResource(R.string.picker_save_choose),
                    onClick = { onCreate(formName, newPhone) },
                    enabled = formName.isNotBlank() && newPhone.isNotBlank(),
                    busy = creating,
                )
            }
        },
        dismissButton = {
            if (formName != null) {
                DialogDismissButton(stringResource(R.string.action_back), onClick = { newName = null }, enabled = !creating)
            }
        },
    )
}

@Composable
private fun CartRow(item: CartItem, onChange: (CartItem, Int) -> Unit, editable: Boolean) {
    ListRow(
        title = item.product.name,
        subtitle = stringResource(R.string.cart_each, item.unitPrice.format(), item.subtotal.format()),
        trailing = {
            if (editable) {
                Stepper(
                    value = "${item.quantity}",
                    onDecrease = { onChange(item, -1) },
                    onIncrease = { onChange(item, +1) },
                    decreaseLabel = stringResource(R.string.quantity_decrease),
                    increaseLabel = stringResource(R.string.quantity_increase),
                )
            } else {
                Text("${item.quantity}×", style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink)
            }
        },
    )
}

/** Says why only the date and the note can change in a purchase that has payments. */
@Composable
private fun LockedNotice() {
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(colors.infoBg).padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(AppIcons.Info, contentDescription = null, tint = colors.infoText, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.sale_edit_locked), style = MaterialTheme.typography.bodySmall, color = colors.infoText)
    }
}

@Composable
private fun InstallmentOptions(viewModel: NewPurchaseViewModel) {
    val plan = viewModel.plan
    val colors = AppTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(planSummary(plan), style = MaterialTheme.typography.titleSmall, color = colors.ink)
            Text(stringResource(R.string.tab_installments), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        Stepper(
            value = "${viewModel.installmentCount}x",
            onDecrease = { viewModel.installmentCount-- },
            onIncrease = { viewModel.installmentCount++ },
            canDecrease = viewModel.installmentCount > InstallmentPlan.MIN_INSTALLMENTS,
            canIncrease = viewModel.installmentCount < InstallmentPlan.MAX_INSTALLMENTS,
            decreaseLabel = stringResource(R.string.installments_fewer),
            increaseLabel = stringResource(R.string.installments_more),
        )
    }
    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.first_due_date), style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.weight(1f))
        DateChip(viewModel.firstDueDate, onDateChange = { viewModel.customFirstDueDate = it }, contentDescription = stringResource(R.string.first_due_date))
    }
    if (plan.isNotEmpty()) {
        FlowRow(
            Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            plan.take(3).forEach { PlanChip(stringResource(R.string.plan_chip, it.number, it.dueDate.formatShort(), it.amount.format())) }
            if (plan.size > 3) PlanChip((plan.size - 3).let { pluralStringResource(R.plurals.plan_more, it, it) })
        }
    }
}

@Composable
private fun PlanChip(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
        color = AppTheme.colors.infoText,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(AppTheme.colors.infoBg).padding(horizontal = 9.dp, vertical = 5.dp),
    )
}

/** "3x de R$ 70,00", or "1x de R$ 70,02 + 2x de R$ 70,00" when the first one carries the cents. */
private fun planSummary(plan: List<PlannedInstallment>): String {
    if (plan.isEmpty()) return AppText.get(R.string.tab_installments)
    val first = plan.first().amount
    val rest = plan.drop(1).map { it.amount }.distinct()
    return if (rest.isEmpty() || rest == listOf(first)) AppText.get(R.string.plan_equal, plan.size, first.format())
    else AppText.get(R.string.plan_first_differs, first.format(), plan.size - 1, rest.first().format())
}

/** A dashed rounded outline, like the "Adicionar produto" button of the design. */
private fun Modifier.dashedBorder(color: Color): Modifier = drawBehind {
    val stroke = Stroke(
        width = 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
    )
    drawRoundRect(color = color, cornerRadius = CornerRadius(size.height / 2), style = stroke)
}

/**
 * Lets the user pick a product for the purchase or, when it is not in the
 * list, register it right here (name and price) and add it to the cart.
 */
@Composable
private fun ProductPicker(
    products: List<Product>,
    onPick: (Product) -> Unit,
    creating: Boolean,
    createError: String?,
    onCreate: (name: String, price: Money) -> Unit,
    onClearCreateError: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    // Non-null while the dialog shows the "new product" form, holding the name to start with.
    var newProductName by remember { mutableStateOf<String?>(null) }
    var newProductPrice by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    val visible = products.filter { it.name.contains(query.trim(), ignoreCase = true) }
    val creatingName = newProductName

    fun startCreating() {
        onClearCreateError()
        formError = null
        newProductPrice = ""
        newProductName = query.trim().replaceFirstChar { it.uppercase() }
    }

    fun save(name: String) {
        val price = Money.parse(newProductPrice)
        formError = when {
            name.isBlank() -> AppText.get(R.string.name_required)
            price == null || price <= Money.ZERO -> AppText.get(R.string.price_invalid)
            else -> null
        }
        if (formError == null && price != null) onCreate(name.trim(), price)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.colors.card,
        title = { DialogTitle(stringResource(if (creatingName == null) R.string.picker_choose_product else R.string.add_product), onClose = onDismiss) },
        text = {
            if (creatingName == null) {
                Column {
                    OutlinedTextField(
                        shape = FieldShape,
                        colors = fieldColors(),
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.action_search)) },
                        leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) { Icon(AppIcons.Close, contentDescription = stringResource(R.string.action_clear)) }
                            }
                        },
                        singleLine = true,
                    )
                    if (visible.isEmpty()) {
                        Text(
                            stringResource(if (products.isEmpty()) R.string.products_empty else R.string.products_none_found),
                            color = AppTheme.colors.muted,
                            modifier = Modifier.padding(top = 16.dp),
                        )
                    }
                    LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                        items(visible, key = { it.id }) { product ->
                            Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { onPick(product) }.padding(vertical = 14.dp)) {
                                Text(product.name, color = AppTheme.colors.ink, modifier = Modifier.weight(1f))
                                Text(product.price.format(), color = AppTheme.colors.ink)
                            }
                            RowDivider()
                        }
                    }
                    val exactMatch = products.any { it.name.equals(query.trim(), ignoreCase = true) }
                    PrimaryButton(
                        text = if (query.isNotBlank() && !exactMatch) {
                            stringResource(R.string.register_named, query.trim().replaceFirstChar { it.uppercase() })
                        } else {
                            stringResource(R.string.add_product)
                        },
                        icon = AppIcons.Plus,
                        onClick = ::startCreating,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                }
            } else {
                Column {
                    OutlinedTextField(
                        shape = FieldShape,
                        colors = fieldColors(),
                        value = creatingName,
                        onValueChange = { newProductName = it },
                        label = { Text(stringResource(R.string.field_name)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                    OutlinedTextField(
                        shape = FieldShape,
                        colors = fieldColors(),
                        value = newProductPrice,
                        onValueChange = { newProductPrice = it },
                        label = { Text(stringResource(R.string.field_price)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        stringResource(R.string.picker_product_saved_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.muted,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    (formError ?: createError)?.let {
                        Text(it, color = AppTheme.colors.dangerText, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            if (creatingName != null) {
                DialogConfirmButton(
                    stringResource(R.string.picker_save_add),
                    onClick = { save(creatingName) },
                    enabled = creatingName.isNotBlank() && newProductPrice.isNotBlank(),
                    busy = creating,
                )
            }
        },
        dismissButton = {
            if (creatingName != null) {
                DialogDismissButton(stringResource(R.string.action_back), onClick = { newProductName = null }, enabled = !creating)
            }
        },
    )
}
