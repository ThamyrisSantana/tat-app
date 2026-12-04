package br.vendas.app.ui.purchases

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.vendas.app.R
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.Money
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.domain.Product
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.DialogConfirmButton
import br.vendas.app.ui.design.DialogDismissButton
import br.vendas.app.ui.design.DialogTitle
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme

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
