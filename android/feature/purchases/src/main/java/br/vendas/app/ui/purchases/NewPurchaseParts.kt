package br.vendas.app.ui.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.ui.R
import br.vendas.app.data.demo.DemoRepository
import br.vendas.app.domain.InstallmentPlan
import br.vendas.app.domain.PlannedInstallment
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.DateChip
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.CardShape
import br.vendas.app.ui.design.ListRow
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

/** Who is buying and when: the customer (or a button to pick one) and the sale date. */
@Composable
internal fun WhoAndWhen(viewModel: NewPurchaseViewModel, onPickCustomer: () -> Unit) {
    val customer = viewModel.customer
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(colors.card).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (customer == null) {
            PrimaryButton(stringResource(R.string.sale_pick_customer), onClick = { onPickCustomer() }, icon = AppIcons.Person, modifier = Modifier.weight(1f))
        } else {
            Avatar(customer.name)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(stringResource(R.string.customer_label), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = colors.muted)
                Text(customer.name, style = MaterialTheme.typography.titleSmall, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (viewModel.canChangeCustomer) TextLink(stringResource(R.string.action_change), onClick = { onPickCustomer() })
        }
        Box(Modifier.padding(horizontal = 8.dp).width(1.dp).height(32.dp).background(colors.divider))
        DateChip(viewModel.purchaseDate, onDateChange = { viewModel.purchaseDate = it }, contentDescription = stringResource(R.string.purchase_date))
    }
}

/** What is being bought: one row per product and the dashed "Adicionar produto" button. */
@Composable
internal fun CartPanel(viewModel: NewPurchaseViewModel, onAddProduct: () -> Unit) {
    val colors = AppTheme.colors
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

/** How it is paid: cash or installments, with the plan; only described when the sale is locked. */
@Composable
internal fun PaymentPanel(viewModel: NewPurchaseViewModel) {
    val colors = AppTheme.colors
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
}

/** Total and save, always in view at the bottom. */
@Composable
internal fun TotalBar(viewModel: NewPurchaseViewModel) {
    val colors = AppTheme.colors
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

@Preview(name = "Parcela", showBackground = true)
@Composable
private fun PlanChipPreview() {
    VendasTheme { PlanChip("1ª · 04/01 · R$ 20,00") }
}
