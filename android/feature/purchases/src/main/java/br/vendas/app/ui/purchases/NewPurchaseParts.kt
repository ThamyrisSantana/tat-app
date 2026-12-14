package br.vendas.app.ui.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.ui.R
import br.vendas.app.data.demo.DemoRepository
import br.vendas.app.domain.Money
import br.vendas.app.ui.common.DateChip
import br.vendas.app.ui.common.rememberAppText
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.ButtonShape
import br.vendas.app.ui.design.CardShape
import br.vendas.app.ui.design.GroupLabel
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.SegmentedChoice
import br.vendas.app.ui.design.Stepper
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme
import kotlinx.coroutines.runBlocking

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
internal fun LockedNotice() {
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

/** A dashed rounded outline, like the "Adicionar item" button of the design. */
private fun Modifier.dashedBorder(color: Color): Modifier = drawBehind {
    val stroke = Stroke(
        width = 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
    )
    drawRoundRect(color = color, cornerRadius = CornerRadius(10.dp.toPx()), style = stroke)
}

/**
 * Who is buying and when: the customer (or a button to pick one) and the sale date. Tapping the
 * customer changes it, while it can change.
 */
@Composable
internal fun WhoAndWhen(viewModel: NewPurchaseViewModel, onPickCustomer: () -> Unit) {
    val customer = viewModel.customer
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(colors.card).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (customer == null) {
            PrimaryButton(stringResource(R.string.sale_pick_customer), onClick = { onPickCustomer() }, icon = AppIcons.Person, modifier = Modifier.weight(1f))
        } else {
            Row(
                Modifier
                    .weight(1f)
                    .clip(ButtonShape)
                    .then(
                        if (viewModel.canChangeCustomer) {
                            Modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.action_change)) { onPickCustomer() }
                        } else {
                            Modifier
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(customer.name, size = 44.dp, tone = Tone.NEUTRAL)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(stringResource(R.string.customer_label), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    Text(customer.name, style = MaterialTheme.typography.titleMedium, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        DateChip(
            viewModel.purchaseDate,
            onDateChange = { viewModel.purchaseDate = it },
            contentDescription = stringResource(R.string.purchase_date),
            sayToday = true,
        )
    }
}

/** What is being bought: one row per item and the dashed "Adicionar item" button. */
@Composable
internal fun CartPanel(viewModel: NewPurchaseViewModel, onAddProduct: () -> Unit) {
    val colors = AppTheme.colors
    Panel(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp)) {
        viewModel.cart.forEachIndexed { index, item ->
            CartRow(item, viewModel::changeQuantity, editable = !viewModel.locked)
            if (!viewModel.locked || index < viewModel.cart.lastIndex) RowDivider()
        }
        if (!viewModel.locked) {
            Row(
                Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(ButtonShape)
                    .dashedBorder(colors.muted)
                    .clickable(role = Role.Button, onClick = onAddProduct),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Plus, contentDescription = null, tint = colors.ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.product_add), style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), color = colors.ink)
            }
        }
    }
}

/**
 * How it is paid: "PAGAMENTO", then cash or installments and, for installments, the card with the
 * plan; only described when the sale is locked.
 */
@Composable
internal fun PaymentSection(viewModel: NewPurchaseViewModel) {
    GroupLabel(stringResource(R.string.payment_label), Modifier.padding(top = 6.dp))
    if (viewModel.locked) {
        // The plan cannot change while payments exist: it is only described.
        Panel {
            Text(
                if (viewModel.onInstallments) {
                    stringResource(R.string.sale_plan_installments, viewModel.installmentCount)
                } else {
                    stringResource(R.string.payment_cash)
                },
                style = MaterialTheme.typography.titleSmall,
                color = AppTheme.colors.ink,
            )
        }
    } else {
        SegmentedChoice(
            options = listOf(false to stringResource(R.string.payment_cash), true to stringResource(R.string.payment_installments)),
            selected = viewModel.onInstallments,
            onSelect = { viewModel.onInstallments = it },
        )
        if (viewModel.onInstallments) InstallmentOptions(viewModel)
    }
}

/** "+ Adicionar observação", in dark text with a plus. */
@Composable
internal fun AddNoteLink(onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .clip(ButtonShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Plus, contentDescription = null, tint = AppTheme.colors.ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.notes_add), style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), color = AppTheme.colors.ink)
    }
}

/** Total and save, always in view at the bottom. */
@Composable
internal fun TotalBar(viewModel: NewPurchaseViewModel) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp), ambientColor = colors.ink, spotColor = colors.ink)
            .background(colors.card, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .imePadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(R.string.total), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            Text(viewModel.total.format(), style = AppTheme.type.heroAmount, color = colors.ink)
            if (viewModel.onInstallments && !viewModel.locked && viewModel.plan.isNotEmpty()) {
                Text(planSummary(viewModel.plan, rememberAppText()), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            if (viewModel.interest > Money.ZERO) {
                Text(
                    stringResource(R.string.total_with_interest, viewModel.subtotal.format(), viewModel.interest.format()),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
            }
            viewModel.missing?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
        }
        PrimaryButton(
            text = stringResource(if (viewModel.isEditing) R.string.sale_save_changes else R.string.sale_save),
            onClick = viewModel::save,
            // An edit with nothing changed has nothing to save.
            enabled = viewModel.missing == null && (!viewModel.isEditing || viewModel.hasUnsavedChanges),
            dark = true,
            loading = viewModel.saving,
            // A new sale is celebrated; an edit just closes.
            doneText = if (viewModel.saved && !viewModel.isEditing) stringResource(R.string.sale_saved_done) else null,
            celebrate = true,
        )
    }
}

@Preview(name = "Carrinho", showBackground = true)
@Composable
private fun CartRowsPreview() {
    val products = runBlocking { DemoRepository().snapshot() }.products.take(2)
    VendasTheme {
        Panel(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
            CartRow(CartItem(products[0], quantity = 2), onChange = { _, _ -> }, editable = true)
            RowDivider()
            CartRow(CartItem(products[1], quantity = 1), onChange = { _, _ -> }, editable = false)
        }
    }
}

@Preview(name = "Venda com pagamentos", showBackground = true)
@Composable
private fun LockedNoticePreview() {
    VendasTheme { LockedNotice() }
}
