package br.vendas.app.ui.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.core.ui.R
import br.vendas.app.domain.InstallmentPlan
import br.vendas.app.domain.Money
import br.vendas.app.domain.PlannedInstallment
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.DateChip
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.rememberAppText
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.Stepper
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme

// The installments part of the new-sale screen: count, first due date, interest and plan.

/** Number of installments, first due date, interest and the resulting plan. */
@Composable
internal fun InstallmentOptions(viewModel: NewPurchaseViewModel) {
    val plan = viewModel.plan
    val colors = AppTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(planSummary(plan, rememberAppText()), style = MaterialTheme.typography.titleSmall, color = colors.ink)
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
    InterestField(viewModel)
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

/**
 * Optional interest, as a percent of what the products cost (docs/adr/0018-interest-on-installments.md).
 * Below the field: what it adds in money, or why it does not read.
 */
@Composable
private fun InterestField(viewModel: NewPurchaseViewModel) {
    val colors = AppTheme.colors
    val invalid = viewModel.interestBasisPoints == null
    OutlinedTextField(
        shape = FieldShape,
        colors = fieldColors(),
        value = viewModel.interestText,
        onValueChange = { viewModel.interestText = it },
        label = { Text(stringResource(R.string.interest_field)) },
        placeholder = { Text("0") },
        suffix = { Text("%") },
        singleLine = true,
        isError = invalid,
        supportingText = {
            Text(
                when {
                    invalid -> stringResource(R.string.interest_invalid)
                    viewModel.interest > Money.ZERO -> stringResource(R.string.interest_added, viewModel.interest.format())
                    else -> stringResource(R.string.interest_field_hint)
                },
                color = if (invalid) colors.dangerText else colors.muted,
            )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    )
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
private fun planSummary(plan: List<PlannedInstallment>, text: AppText): String {
    if (plan.isEmpty()) return text.get(R.string.tab_installments)
    val first = plan.first().amount
    val rest = plan.drop(1).map { it.amount }.distinct()
    return if (rest.isEmpty() || rest == listOf(first)) text.get(R.string.plan_equal, plan.size, first.format())
    else text.get(R.string.plan_first_differs, first.format(), plan.size - 1, rest.first().format())
}

@Preview(name = "Parcela", showBackground = true)
@Composable
private fun PlanChipPreview() {
    VendasTheme { PlanChip("1ª · 04/01 · R$ 20,00") }
}
