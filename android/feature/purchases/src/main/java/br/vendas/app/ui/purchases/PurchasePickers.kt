package br.vendas.app.ui.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.vendas.app.core.ui.R
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.Money
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.domain.Product
import br.vendas.app.ui.common.matchesSearch
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.AppSheet
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.SearchField
import br.vendas.app.ui.design.SheetActions
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.core.designsystem.R as DesignR

/** The lists in the pickers scroll inside the sheet once they are taller than this. */
private val PICKER_LIST_MAX_HEIGHT = 420.dp

/**
 * Lets the user pick who is buying by name or number or, when the customer
 * is not registered yet, register them right here (name and WhatsApp).
 */
@Composable
internal fun CustomerPicker(
    customers: List<CustomerBalance>,
    onPick: (CustomerBalance) -> Unit,
    creating: Boolean,
    createError: String?,
    onCreate: (name: String, phone: String) -> Unit,
    onClearCreateError: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    // Non-null while the sheet shows the "new customer" form.
    var newName by remember { mutableStateOf<String?>(null) }
    var newPhone by remember { mutableStateOf("") }

    val trimmed = query.trim()
    val digits = trimmed.filter { it.isDigit() }
    // A query made only of digits, spaces and phone symbols is a number, not a name.
    val queryIsNumber = digits.isNotEmpty() && trimmed.all { it.isDigit() || it in " ()-+" }
    val visible = customers.filter {
        matchesSearch(it.name, trimmed) || (queryIsNumber && it.phone.contains(digits))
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

    AppSheet(
        title = stringResource(if (formName == null) R.string.picker_who else R.string.add_customer),
        onDismiss = onDismiss,
        footer = {
            if (formName != null) {
                SheetActions(
                    dismissText = stringResource(DesignR.string.action_back),
                    onDismiss = { newName = null },
                    confirmText = stringResource(R.string.picker_save_choose),
                    onConfirm = { onCreate(formName, newPhone) },
                    confirmEnabled = formName.isNotBlank() && newPhone.isNotBlank(),
                    busy = creating,
                )
            } else {
                PrimaryButton(
                    text = if (trimmed.isNotEmpty() && !queryIsNumber && visible.none { it.name.equals(trimmed, ignoreCase = true) }) {
                        stringResource(R.string.register_named, suggestedName)
                    } else {
                        stringResource(R.string.add_customer)
                    },
                    icon = AppIcons.Plus,
                    dark = true,
                    onClick = ::startCreating,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) {
        if (formName == null) {
            Column {
                SearchField(query, onQueryChange = { query = it }, placeholder = stringResource(R.string.customers_search), filled = true)
                if (visible.isEmpty()) {
                    Text(
                        stringResource(if (customers.isEmpty()) R.string.customers_empty else R.string.customers_none_found),
                        color = AppTheme.colors.muted,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
                LazyColumn(Modifier.heightIn(max = PICKER_LIST_MAX_HEIGHT).padding(top = 8.dp)) {
                    items(visible, key = { it.customerId }) { customer ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .clickable(role = Role.Button) { onPick(customer) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(customer.name, size = 44.dp)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(
                                    customer.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = AppTheme.colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    PhoneNumbers.format(customer.phone),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppTheme.colors.muted,
                                )
                            }
                            Icon(
                                AppIcons.ChevronRight,
                                contentDescription = null,
                                tint = AppTheme.colors.faint,
                                modifier = Modifier.padding(start = 8.dp).size(18.dp),
                            )
                        }
                        RowDivider()
                    }
                }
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
                    ErrorText(it, Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

/**
 * Lets the user pick a product for the purchase or, when it is not in the
 * list, register it right here (name and price) and add it to the cart.
 */
@Composable
internal fun ProductPicker(
    products: List<Product>,
    onPick: (Product) -> Unit,
    creating: Boolean,
    createError: String?,
    onCreate: (name: String, price: Money) -> Unit,
    onClearCreateError: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    // Non-null while the sheet shows the "new product" form, holding the name to start with.
    var newProductName by remember { mutableStateOf<String?>(null) }
    var newProductPrice by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    val nameRequired = stringResource(R.string.name_required)
    val priceInvalid = stringResource(R.string.price_invalid)

    val visible = products.filter { matchesSearch(it.name, query) }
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
            name.isBlank() -> nameRequired
            price == null || price <= Money.ZERO -> priceInvalid
            else -> null
        }
        if (formError == null && price != null) onCreate(name.trim(), price)
    }

    AppSheet(
        title = stringResource(if (creatingName == null) R.string.product_add else R.string.add_product),
        onDismiss = onDismiss,
        footer = {
            if (creatingName != null) {
                SheetActions(
                    dismissText = stringResource(DesignR.string.action_back),
                    onDismiss = { newProductName = null },
                    confirmText = stringResource(R.string.picker_save_add),
                    onConfirm = { save(creatingName) },
                    confirmEnabled = creatingName.isNotBlank() && newProductPrice.isNotBlank(),
                    busy = creating,
                )
            } else {
                val exactMatch = products.any { it.name.equals(query.trim(), ignoreCase = true) }
                PrimaryButton(
                    text = if (query.isNotBlank() && !exactMatch) {
                        stringResource(R.string.register_named, query.trim().replaceFirstChar { it.uppercase() })
                    } else {
                        stringResource(R.string.picker_create_product)
                    },
                    icon = AppIcons.Plus,
                    dark = true,
                    onClick = ::startCreating,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) {
        if (creatingName == null) {
            Column {
                SearchField(
                    query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(R.string.products_search),
                    filled = true,
                    shape = FieldShape,
                )
                if (visible.isEmpty()) {
                    Text(
                        stringResource(if (products.isEmpty()) R.string.products_empty else R.string.products_none_found),
                        color = AppTheme.colors.muted,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
                val addLabel = stringResource(R.string.product_add)
                LazyColumn(Modifier.heightIn(max = PICKER_LIST_MAX_HEIGHT).padding(top = 8.dp)) {
                    items(visible, key = { it.id }) { product ->
                        // The whole row adds the item; the round + only shows it, so TalkBack reads one button.
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .clickable(role = Role.Button, onClickLabel = addLabel) { onPick(product) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                product.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppTheme.colors.ink,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                product.price.format(),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = AppTheme.colors.ink,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                            Box(
                                Modifier.padding(start = 12.dp).size(40.dp).clip(CircleShape).background(AppTheme.colors.sunken),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(AppIcons.Plus, contentDescription = null, tint = AppTheme.colors.ink, modifier = Modifier.size(20.dp))
                            }
                        }
                        RowDivider()
                    }
                }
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
                    ErrorText(it, Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}
