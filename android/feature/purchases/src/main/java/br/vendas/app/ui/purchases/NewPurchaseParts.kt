package br.vendas.app.ui.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import br.vendas.app.core.ui.R
import br.vendas.app.data.demo.DemoRepository
import br.vendas.app.domain.Money
import br.vendas.app.ui.common.DateChip
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.CardShape
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.SegmentedChoice
import br.vendas.app.ui.design.Stepper
import br.vendas.app.ui.design.TextLink
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme
import kotlinx.coroutines.runBlocking

/**
 * One product in the cart: name and price on the left, quantity on the right. A plain row with no
 * side padding of its own, so it lines up with the card edge like the rows of the payment card.
 */
@Composable
private fun CartRow(item: CartItem, onChange: (CartItem, Int) -> Unit, editable: Boolean) {
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(item.product.name, style = MaterialTheme.typography.titleSmall, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.cart_each, item.unitPrice.format(), item.subtotal.format()),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (editable) {
            Stepper(
                value = "${item.quantity}",
                onDecrease = { onChange(item, -1) },
                onIncrease = { onChange(item, +1) },
                decreaseLabel = stringResource(R.string.quantity_decrease),
                increaseLabel = stringResource(R.string.quantity_increase),
                background = colors.card,
            )
        } else {
            Text("${item.quantity}×", style = MaterialTheme.typography.titleSmall, color = colors.ink)
        }
    }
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

/** A dashed rounded outline, like the "Adicionar produto" button of the design. */
private fun Modifier.dashedBorder(color: Color): Modifier = drawBehind {
    val stroke = Stroke(
        width = 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
    )
    drawRoundRect(color = color, cornerRadius = CornerRadius(size.height / 2), style = stroke)
}

/** A grey upper-case label over a group of the form ("ITENS", "PAGAMENTO", "COMO FICA"). */
@Composable
internal fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    val locale = LocalLocale.current.platformLocale
    Text(
        text.uppercase(locale),
        style = AppTheme.type.overline.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.06.em),
        color = AppTheme.colors.muted,
        modifier = modifier.semantics { heading() },
    )
}

/**
 * Who is buying and when: the customer's avatar, name and "Trocar" (or a button to pick one), and
 * the sale date on a white chip on the right ("Hoje, 09/12" when it is today).
 */
@Composable
internal fun WhoAndWhen(viewModel: NewPurchaseViewModel, onPickCustomer: () -> Unit) {
    val customer = viewModel.customer
    val colors = AppTheme.colors
    val date = viewModel.purchaseDate
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(colors.card).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (customer == null) {
            PrimaryButton(stringResource(R.string.sale_pick_customer), onClick = { onPickCustomer() }, icon = AppIcons.Person, modifier = Modifier.weight(1f))
        } else {
            Avatar(customer.name, size = 44.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(stringResource(R.string.customer_label), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        customer.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (viewModel.canChangeCustomer) TextLink(stringResource(R.string.action_change), onClick = { onPickCustomer() })
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        DateChip(
            date,
            onDateChange = { viewModel.purchaseDate = it },
            contentDescription = stringResource(R.string.purchase_date),
            background = colors.card,
            text = if (date == today()) stringResource(R.string.date_today_short, date.formatShort()) else date.formatShort(),
            modifier = Modifier.border(1.dp, colors.fieldBorder, PillShape),
        )
    }
}

/** What is being bought: "ITENS", then one row per product and the dashed "Adicionar item" button. */
@Composable
internal fun CartPanel(viewModel: NewPurchaseViewModel, onAddProduct: () -> Unit) {
    val colors = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupTitle(stringResource(R.string.purchase_items), Modifier.padding(start = 4.dp))
        // Same side insets as the payment card; rows bring 10dp of their own above and below.
        Panel(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp)) {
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
                        .clickable(role = Role.Button, onClick = onAddProduct),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.Plus, contentDescription = null, tint = colors.inverseCard, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.product_add), style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), color = colors.inverseCard)
                }
            }
        }
    }
}

/**
 * How it is paid: "PAGAMENTO", the À vista / A prazo switch on the canvas and, for installments, the
 * card with the plan. A sale with payments only describes its plan.
 */
@Composable
internal fun PaymentPanel(viewModel: NewPurchaseViewModel) {
    val colors = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GroupTitle(stringResource(R.string.payment_label), Modifier.padding(start = 4.dp))
        if (viewModel.locked) {
            // The plan cannot change while payments exist: it is only described.
            Panel(contentPadding = PaddingValues(14.dp)) {
                Text(
                    if (viewModel.onInstallments) {
                        stringResource(R.string.sale_plan_installments, viewModel.installmentCount)
                    } else {
                        stringResource(R.string.payment_cash)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                )
            }
        } else {
            SegmentedChoice(
                options = listOf(false to stringResource(R.string.payment_cash), true to stringResource(R.string.payment_installments)),
                selected = viewModel.onInstallments,
                onSelect = { viewModel.onInstallments = it },
            )
            if (viewModel.onInstallments) InstallmentsCard(viewModel)
        }
    }
}

/** "+ Adicionar observação": a plain row that opens the notes field. */
@Composable
internal fun AddNoteRow(onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(CardShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Plus, contentDescription = null, tint = colors.ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.notes_add), style = MaterialTheme.typography.titleSmall, color = colors.ink)
    }
}

/** Total and the navy "Salvar venda", always in view at the bottom. */
@Composable
internal fun TotalBar(viewModel: NewPurchaseViewModel) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(12.dp, RectangleShape, ambientColor = colors.ink, spotColor = colors.ink)
            .background(colors.card)
            .imePadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(R.string.total), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            Text(viewModel.total.format(), style = MaterialTheme.typography.headlineMedium, color = colors.ink)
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
        Panel(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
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
