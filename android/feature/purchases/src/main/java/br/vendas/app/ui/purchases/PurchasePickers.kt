package br.vendas.app.ui.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.vendas.app.core.ui.R
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.Money
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.domain.Product
import br.vendas.app.ui.common.matchesSearch
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.DialogConfirmButton
import br.vendas.app.ui.design.DialogDismissButton
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.FormField
import br.vendas.app.ui.design.PickerSheet
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.core.designsystem.R as DesignR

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

    PickerSheet(
        title = stringResource(if (formName == null) R.string.picker_who else R.string.add_customer),
        onDismiss = onDismiss,
        footer = {
            if (formName != null) {
                DialogDismissButton(stringResource(DesignR.string.action_back), onClick = { newName = null }, enabled = !creating)
                DialogConfirmButton(
                    stringResource(R.string.picker_save_choose),
                    onClick = { onCreate(formName, newPhone) },
                    enabled = formName.isNotBlank() && newPhone.isNotBlank(),
                    busy = creating,
                )
            }
        },
    ) {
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
                LazyColumn(Modifier.heightIn(max = 360.dp).padding(top = 8.dp)) {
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

    PickerSheet(
        title = stringResource(if (creatingName == null) R.string.product_add else R.string.add_product),
        onDismiss = onDismiss,
        dismissible = !creating,
        footer = {
            if (creatingName != null) {
                SecondaryButton(stringResource(DesignR.string.action_back), onClick = { newProductName = null }, enabled = !creating, modifier = Modifier.weight(1f))
                PrimaryButton(
                    stringResource(if (creating) R.string.action_saving else R.string.picker_save_add),
                    onClick = { save(creatingName) },
                    enabled = !creating && creatingName.isNotBlank() && newProductPrice.isNotBlank(),
                    dark = true,
                    modifier = Modifier.weight(2f),
                )
            }
        },
    ) {
        if (creatingName == null) {
            Column {
                CatalogSearchField(query, onQueryChange = { query = it })
                if (visible.isEmpty()) {
                    Text(
                        stringResource(if (products.isEmpty()) R.string.products_empty else R.string.products_none_found),
                        color = AppTheme.colors.muted,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
                LazyColumn(Modifier.heightIn(max = 360.dp).padding(top = 8.dp)) {
                    items(visible, key = { it.id }) { product ->
                        PickerProductRow(product, onClick = { onPick(product) })
                        RowDivider()
                    }
                }
                val exactMatch = products.any { it.name.equals(query.trim(), ignoreCase = true) }
                PrimaryButton(
                    text = if (query.isNotBlank() && !exactMatch) {
                        stringResource(R.string.register_named, query.trim().replaceFirstChar { it.uppercase() })
                    } else {
                        stringResource(R.string.product_create_new)
                    },
                    icon = AppIcons.Plus,
                    onClick = ::startCreating,
                    dark = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                FormField(
                    label = stringResource(R.string.field_name),
                    value = creatingName,
                    onValueChange = { newProductName = it },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Column {
                    FormField(
                        label = stringResource(R.string.product_price_label),
                        value = newProductPrice,
                        onValueChange = { newProductPrice = it },
                        prefix = stringResource(R.string.price_prefix),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    Text(
                        stringResource(R.string.picker_product_saved_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.muted,
                        modifier = Modifier.padding(start = 2.dp, top = 6.dp),
                    )
                }
                (formError ?: createError)?.let { ErrorText(it) }
            }
        }
    }
}

/** The grey search box of the item picker, with an X to clear it once something is typed. */
@Composable
private fun CatalogSearchField(query: String, onQueryChange: (String) -> Unit) {
    val colors = AppTheme.colors
    OutlinedTextField(
        shape = FieldShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.sunken,
            unfocusedContainerColor = colors.sunken,
            focusedBorderColor = colors.inverseCard,
            unfocusedBorderColor = Color.Transparent,
            cursorColor = colors.inverseCard,
            focusedLeadingIconColor = colors.muted,
            unfocusedLeadingIconColor = colors.muted,
        ),
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.picker_search_catalog), color = colors.muted) },
        leadingIcon = { Icon(AppIcons.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) { Icon(AppIcons.Close, contentDescription = stringResource(R.string.action_clear)) }
            }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** An item of the catalog: name, price and a + in a grey circle; the whole row adds it. */
@Composable
private fun PickerProductRow(product: Product, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(product.name, style = MaterialTheme.typography.bodyLarge, color = colors.ink, modifier = Modifier.weight(1f))
        Text(product.price.format(), style = AppTheme.type.amount, color = colors.ink, modifier = Modifier.padding(horizontal = 12.dp))
        Box(Modifier.size(36.dp).clip(CircleShape).background(colors.sunken), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Plus, contentDescription = null, tint = colors.ink, modifier = Modifier.size(18.dp))
        }
    }
}
