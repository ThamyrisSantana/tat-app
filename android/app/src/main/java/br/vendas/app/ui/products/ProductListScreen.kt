package br.vendas.app.ui.products

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.vendas.app.R
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.Money
import br.vendas.app.domain.Product
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.EmptyBox
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.common.matchesSearch
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.DialogConfirmButton
import br.vendas.app.ui.design.DialogDismissButton
import br.vendas.app.ui.design.DialogTitle
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillTabs
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SearchField
import br.vendas.app.ui.design.StatusPill
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProductListViewModel @Inject constructor(private val repository: SalesRepository) : ViewModel() {
    val loader = AutoLoader(viewModelScope, repository.changes) { repository.products(includeInactive = true) }

    var saving by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** The product open in the dialog, or null when it is closed. */
    var draft by mutableStateOf<ProductDraft?>(null)
        private set

    /** "Novo produto". */
    fun startNew() {
        error = null
        draft = ProductDraft(null, "", "", active = true)
    }

    fun edit(product: Product) {
        error = null
        draft = ProductDraft(product.id, product.name, product.price.toInputText(), product.active)
    }

    fun closeDialog() {
        if (!saving) draft = null
    }

    /** Saves the dialog's product and closes it when it worked. */
    fun save(name: String, price: Money, active: Boolean) {
        val id = draft?.id
        saving = true
        error = null
        viewModelScope.launch {
            try {
                if (id == null) repository.createProduct(name, price) else repository.updateProduct(id, name, price, active)
                draft = null
            } catch (e: Exception) {
                error = friendlyError(e)
            } finally {
                saving = false
            }
        }
    }
}

/** The product being created (id null) or edited in the dialog. */
data class ProductDraft(val id: String?, val name: String, val price: String, val active: Boolean)

@Composable
fun ProductListScreen(viewModel: ProductListViewModel = hiltViewModel()) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()
    var showInactive by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            val count = (state as? LoadState.Ready)?.data?.count { it.active }
            ScreenHeader(stringResource(R.string.nav_products), subtitle = count?.let { pluralStringResource(R.plurals.products_active_count, it, it) })
            LoadStateContent(state, onRetry = viewModel.loader::retry) { products ->
                val visible = remember(products, showInactive, query) {
                    products.filter { (showInactive || it.active) && matchesSearch(it.name, query) }
                }
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (products.size > SEARCH_FROM) {
                        item { SearchField(query, onQueryChange = { query = it }, placeholder = stringResource(R.string.products_search)) }
                    }
                    if (products.any { !it.active }) {
                        item {
                            PillTabs(
                                options = listOf(false to stringResource(R.string.products_tab_active), true to stringResource(R.string.filter_all)),
                                selected = showInactive,
                                onSelect = { showInactive = it },
                            )
                        }
                    }
                    item {
                        Panel(contentPadding = PaddingValues(vertical = 6.dp)) {
                            when {
                                products.isEmpty() -> EmptyBox(stringResource(R.string.products_empty), icon = AppIcons.Tag)
                                visible.isEmpty() -> EmptyBox(stringResource(R.string.products_no_match), icon = AppIcons.Search)
                            }
                            visible.forEachIndexed { index, product ->
                                if (index > 0) RowDivider(Modifier.padding(horizontal = 16.dp))
                                ListRow(
                                    title = product.name,
                                    subtitle = if (product.active) null else stringResource(R.string.product_disabled),
                                    trailing = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (!product.active) StatusPill(stringResource(R.string.product_inactive), Tone.NEUTRAL)
                                            Text(
                                                product.price.format(),
                                                style = AppTheme.type.amount,
                                                color = if (product.active) AppTheme.colors.ink else AppTheme.colors.muted,
                                                modifier = Modifier.padding(start = 8.dp),
                                            )
                                        }
                                    },
                                    showArrow = true,
                                    onClick = { viewModel.edit(product) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    viewModel.draft?.let { current ->
        ProductDialog(
            initial = current,
            saving = viewModel.saving,
            serverError = viewModel.error,
            onSave = viewModel::save,
            onDismiss = viewModel::closeDialog,
        )
    }
}

/** Above this many products the list gets a search box. */
private const val SEARCH_FROM = 8

@Composable
private fun ProductDialog(
    initial: ProductDraft,
    saving: Boolean,
    serverError: String?,
    onSave: (String, Money, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var price by remember { mutableStateOf(initial.price) }
    var active by remember { mutableStateOf(initial.active) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        val parsedPrice = Money.parse(price)
        error = when {
            name.isBlank() -> AppText.get(R.string.name_required)
            parsedPrice == null || parsedPrice <= Money.ZERO -> AppText.get(R.string.price_invalid)
            else -> null
        }
        if (error == null && parsedPrice != null) onSave(name, parsedPrice, active)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.colors.card,
        title = { DialogTitle(stringResource(if (initial.id == null) R.string.add_product else R.string.product_edit), onClose = if (saving) null else onDismiss) },
        text = {
            Column {
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.field_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    value = price,
                    onValueChange = { price = it },
                    label = { Text(stringResource(R.string.field_price)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                if (initial.id != null) {
                    // The whole row toggles, so the target is large and TalkBack reads label and state together.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(value = active, role = Role.Switch, onValueChange = { active = it }),
                    ) {
                        Text(stringResource(R.string.product_active_switch), color = AppTheme.colors.ink, modifier = Modifier.weight(1f))
                        Switch(
                            checked = active,
                            onCheckedChange = null,
                            colors = SwitchDefaults.colors(checkedTrackColor = AppTheme.colors.inverseCard),
                        )
                    }
                    Text(
                        stringResource(R.string.product_price_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.muted,
                    )
                }
                (error ?: serverError)?.let { Text(it, style = AppTheme.type.message, color = AppTheme.colors.dangerText, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            DialogConfirmButton(stringResource(R.string.action_save), onClick = ::save, enabled = name.isNotBlank() && price.isNotBlank(), busy = saving)
        },
        dismissButton = { DialogDismissButton(stringResource(R.string.action_cancel), onClick = onDismiss, enabled = !saving) },
    )
}
