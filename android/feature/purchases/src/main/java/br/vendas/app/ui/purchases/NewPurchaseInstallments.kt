package br.vendas.app.ui.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.core.ui.R
import br.vendas.app.domain.InstallmentPlan
import br.vendas.app.domain.Money
import br.vendas.app.domain.PlannedInstallment
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.DateChip
import br.vendas.app.ui.design.CardShape
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.Overline
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.Stepper
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

// The installments card of the new-sale screen: count, first due date, interest and how it splits.

/** Number of installments, first due date, interest and the resulting plan, in one card. */
@Composable
internal fun InstallmentOptions(viewModel: NewPurchaseViewModel) {
    val plan = viewModel.plan
    Panel(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        OptionRow(stringResource(R.string.tab_installments)) {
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
        RowDivider()
        OptionRow(stringResource(R.string.first_due_date)) {
            DateChip(viewModel.firstDueDate, onDateChange = { viewModel.customFirstDueDate = it }, contentDescription = stringResource(R.string.first_due_date))
        }
        RowDivider()
        InterestRow(viewModel)
        if (plan.isNotEmpty()) PlanPreview(plan, Modifier.padding(top = 4.dp, bottom = 10.dp))
    }
}

/** A label on the left (with an optional line under it) and a control on the right. */
@Composable
private fun OptionRow(label: String, supporting: String? = null, control: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink)
            supporting?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted) }
        }
        Spacer(Modifier.width(12.dp))
        control()
    }
}

/**
 * Optional interest, as a percent of what the items cost (docs/adr/0018-interest-on-installments.md),
 * in a small field on the right. Under the label: "Opcional", what it adds in money, or why it does not read.
 */
@Composable
private fun InterestRow(viewModel: NewPurchaseViewModel) {
    val colors = AppTheme.colors
    val invalid = viewModel.interestBasisPoints == null
    val label = stringResource(R.string.interest_field)
    Column(Modifier.fillMaxWidth()) {
        OptionRow(
            label,
            supporting = when {
                invalid -> null
                viewModel.interest > Money.ZERO -> stringResource(R.string.interest_added, viewModel.interest.format())
                else -> stringResource(R.string.interest_optional)
            },
        ) {
            OutlinedTextField(
                shape = FieldShape,
                colors = fieldColors(),
                value = viewModel.interestText,
                onValueChange = { viewModel.interestText = it },
                placeholder = { Text("0", textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth()) },
                suffix = { Text("%", color = colors.muted) },
                singleLine = true,
                isError = invalid,
                textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End, color = colors.ink),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                modifier = Modifier.width(112.dp).semantics { contentDescription = label },
            )
        }
        if (invalid) {
            Text(
                stringResource(R.string.interest_invalid),
                style = AppTheme.type.message,
                color = colors.dangerText,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }
}

/** "Como fica": each installment with its due date and amount, in a grey box. */
@Composable
private fun PlanPreview(plan: List<PlannedInstallment>, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Column(
        modifier.fillMaxWidth().clip(CardShape).background(colors.sunken).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Overline(stringResource(R.string.plan_preview_title).uppercase(), color = colors.muted)
        plan.forEach { installment ->
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.plan_row, installment.number, installment.dueDate.formatDayMonth()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSoft,
                    modifier = Modifier.weight(1f),
                )
                Text(installment.amount.format(), style = AppTheme.type.amountStrong, color = colors.ink)
            }
        }
    }
}

/** "09/jan": the day and the short month, as in the design's list of due dates. */
private fun LocalDate.formatDayMonth(): String {
    val locale = Locale.getDefault()
    return "%02d/%s".format(locale, dayOfMonth, month.getDisplayName(TextStyle.SHORT, locale).removeSuffix(".").lowercase(locale))
}

/** "3x de R$ 70,00", or "3x de R$ 8,33 (última R$ 8,34)" when the last one carries the cents. */
internal fun planSummary(plan: List<PlannedInstallment>, text: AppText): String {
    if (plan.isEmpty()) return text.get(R.string.tab_installments)
    val first = plan.first().amount
    val last = plan.last().amount
    return if (last == first) text.get(R.string.plan_equal, plan.size, first.format())
    else text.get(R.string.plan_last_differs, plan.size, first.format(), last.format())
}

@Preview(name = "Como fica", showBackground = true)
@Composable
private fun PlanPreviewPreview() {
    val start = LocalDate.of(2027, 1, 9)
    VendasTheme {
        PlanPreview(
            listOf(
                PlannedInstallment(1, Money(833), start),
                PlannedInstallment(2, Money(833), start.plusMonths(1)),
                PlannedInstallment(3, Money(834), start.plusMonths(2)),
            ),
        )
    }
}
