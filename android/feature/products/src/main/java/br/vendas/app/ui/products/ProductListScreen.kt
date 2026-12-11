package br.vendas.app.ui.products

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Money
import br.vendas.app.ui.common.EmptyBox
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.matchesSearch
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.CardShape
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.FormField
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PickerSheet
import br.vendas.app.ui.design.PillTabs
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SearchField
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.design.StatusPill
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.design.switchColors
import br.vendas.app.ui.theme.AppTheme

/** The product being created (id null) or edited in the dialog; [inSales] turns its delete button off. */
data class ProductDraft(val id: String?, val name: String, val price: String, val active: Boolean, val inSales: Boolean)

@Composable
fun ProductListScreen(viewModel: ProductListViewModel = hiltViewModel()) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()
    var showInactive by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            val count = (state as? LoadState.Ready)?.data?.count { it.product.active }
            ScreenHeader(stringResource(R.string.nav_products), subtitle = count?.let { pluralStringResource(R.plurals.products_active_count, it, it) })
            LoadStateContent(state, onRetry = viewModel.loader::retry) { rows ->
                val visible = remember(rows, showInactive, query) {
                    rows.filter { (showInactive || it.product.active) && matchesSearch(it.product.name, query) }
                }
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (rows.size > SEARCH_FROM) {
                        item { SearchField(query, onQueryChange = { query = it }, placeholder = stringResource(R.string.products_search)) }
                    }
                    if (rows.any { !it.product.active }) {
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
                                rows.isEmpty() -> EmptyBox(stringResource(R.string.products_empty), icon = AppIcons.Tag)
                                visible.isEmpty() -> EmptyBox(stringResource(R.string.products_no_match), icon = AppIcons.Search)
                            }
                            visible.forEachIndexed { index, row ->
                                val product = row.product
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
                                    onClick = { viewModel.edit(row) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    viewModel.draft?.let { current ->
        if (viewModel.confirmingDelete) {
            ConfirmDialog(
                title = stringResource(R.string.product_delete_title),
                message = stringResource(R.string.product_delete_body, current.name),
                confirmText = stringResource(R.string.product_delete_confirm),
                dismissText = stringResource(R.string.action_cancel),
                onConfirm = viewModel::delete,
                onDismiss = viewModel::cancelDelete,
                icon = AppIcons.Trash,
                busy = viewModel.saving,
                error = viewModel.error,
            )
        } else {
            ProductDialog(
                initial = current,
                saving = viewModel.saving,
                serverError = viewModel.error,
                onSave = viewModel::save,
                onDelete = viewModel::askDelete,
                onDismiss = viewModel::closeDialog,
            )
        }
    }
}

/** Above this many products the list gets a search box. */
private const val SEARCH_FROM = 8

/**
 * Creating or editing a catalog item, in a bottom sheet: name, price, and for an item that already
 * exists the "Disponível para venda" switch and the way to delete it (ADR 0016).
 */
@Composable
private fun ProductDialog(
    initial: ProductDraft,
    saving: Boolean,
    serverError: String?,
    onSave: (String, Money, Boolean) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var price by remember { mutableStateOf(initial.price) }
    var active by remember { mutableStateOf(initial.active) }
    var error by remember { mutableStateOf<String?>(null) }
    val nameRequired = stringResource(R.string.name_required)
    val priceInvalid = stringResource(R.string.price_invalid)
    val colors = AppTheme.colors

    fun save() {
        val parsedPrice = Money.parse(price)
        error = when {
            name.isBlank() -> nameRequired
            parsedPrice == null || parsedPrice <= Money.ZERO -> priceInvalid
            else -> null
        }
        if (error == null && parsedPrice != null) onSave(name, parsedPrice, active)
    }

    PickerSheet(
        title = stringResource(if (initial.id == null) R.string.add_product else R.string.product_edit),
        onDismiss = onDismiss,
        dismissible = !saving,
        footer = {
            SecondaryButton(stringResource(R.string.action_cancel), onClick = onDismiss, enabled = !saving, modifier = Modifier.weight(1f))
            PrimaryButton(
                stringResource(if (saving) R.string.action_saving else R.string.action_save),
                onClick = ::save,
                enabled = !saving && name.isNotBlank() && price.isNotBlank(),
                dark = true,
                modifier = Modifier.weight(2f),
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            FormField(
                label = stringResource(R.string.field_name),
                value = name,
                onValueChange = { name = it },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Column {
                FormField(
                    label = stringResource(R.string.product_price_label),
                    value = price,
                    onValueChange = { price = it },
                    prefix = stringResource(R.string.price_prefix),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (initial.id != null) {
                    Text(
                        stringResource(R.string.product_price_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                        modifier = Modifier.padding(start = 2.dp, top = 6.dp),
                    )
                }
            }
            if (initial.id != null) {
                // The whole box toggles, so the target is large and TalkBack reads label and state together.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CardShape)
                        .background(colors.sunken)
                        .toggleable(value = active, role = Role.Switch, onValueChange = { active = it })
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.product_active_switch), style = MaterialTheme.typography.titleSmall, color = colors.ink)
                        Text(stringResource(R.string.product_active_supporting), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(checked = active, onCheckedChange = null, colors = switchColors())
                }
                DeleteProductBox(inSales = initial.inSales, enabled = !saving, onClick = onDelete)
            }
            (error ?: serverError)?.let { ErrorText(it) }
        }
    }
}

/**
 * The way to delete an item, in a dashed box at the bottom of the sheet; it asks before deleting.
 * For an item already in a sale it is not a button: a grey trash and the reason, so she knows to
 * turn "Disponível para venda" off instead (ADR 0016).
 */
@Composable
private fun DeleteProductBox(inSales: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(CardShape)
            .dashedBorder(colors.fieldBorder)
            .then(if (inSales) Modifier.semantics(mergeDescendants = true) {} else Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = if (inSales) Alignment.Top else Alignment.CenterVertically,
    ) {
        Icon(
            AppIcons.Trash,
            contentDescription = null,
            tint = if (inSales) colors.muted else colors.dangerText,
            modifier = Modifier.padding(top = if (inSales) 2.dp else 0.dp).size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        if (inSales) {
            val title = stringResource(R.string.product_delete_in_sales_title)
            val reason = stringResource(R.string.product_delete_in_sales)
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(title) }
                    append(": ")
                    append(reason)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
            )
        } else {
            Text(stringResource(R.string.product_delete), style = MaterialTheme.typography.labelLarge, color = colors.dangerText)
        }
    }
}

/** A dashed rounded outline (12dp corners, as the cards). */
private fun Modifier.dashedBorder(color: Color): Modifier = drawBehind {
    val stroke = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
    drawRoundRect(color = color, cornerRadius = CornerRadius(12.dp.toPx()), style = stroke)
}
