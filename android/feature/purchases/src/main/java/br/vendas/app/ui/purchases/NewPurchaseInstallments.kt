package br.vendas.app.ui.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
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
import br.vendas.app.ui.common.DateChip
import br.vendas.app.ui.design.GroupTitle
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.Stepper
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// The installments card of the new-sale screen: count, first due date, interest and "Como fica".

/** At most this many installments are listed under "Como fica"; the rest are counted in one line. */
private const val PLAN_ROWS_SHOWN = 6

/** Number of installments, first due date and interest, one row each, then how the plan splits. */
@Composable
internal fun InstallmentsCard(viewModel: NewPurchaseViewModel) {
    val colors = AppTheme.colors
    Panel(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp)) {
        OptionRow(stringResource(R.string.tab_installments)) {
            Stepper(
                value = "${viewModel.installmentCount}x",
                onDecrease = { viewModel.installmentCount-- },
                onIncrease = { viewModel.installmentCount++ },
                canDecrease = viewModel.installmentCount > InstallmentPlan.MIN_INSTALLMENTS,
                canIncrease = viewModel.installmentCount < InstallmentPlan.MAX_INSTALLMENTS,
                decreaseLabel = stringResource(R.string.installments_fewer),
                increaseLabel = stringResource(R.string.installments_more),
                background = colors.card,
            )
        }
        RowDivider()
        OptionRow(stringResource(R.string.first_due_date)) {
            DateChip(
                viewModel.firstDueDate,
                onDateChange = { viewModel.customFirstDueDate = it },
                contentDescription = stringResource(R.string.first_due_date),
                background = colors.card,
                modifier = Modifier.border(1.dp, colors.fieldBorder, PillShape),
            )
        }
        RowDivider()
        InterestRow(viewModel)
        if (viewModel.plan.isNotEmpty()) PlanPreview(viewModel.plan, Modifier.padding(top = 6.dp))
    }
}

/** A title on the left and its control on the right, like every row of the payment card. */
@Composable
private fun OptionRow(title: String, subtitle: (@Composable () -> Unit)? = null, control: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink)
            subtitle?.invoke()
        }
        control()
    }
}

/**
 * Optional interest, as a percent of what the products cost (docs/adr/0018-interest-on-installments.md),
 * in a small box on the right. Under the title: "Opcional", what it adds in money, or why it does not read.
 */
@Composable
private fun InterestRow(viewModel: NewPurchaseViewModel) {
    val colors = AppTheme.colors
    val invalid = viewModel.interestBasisPoints == null
    val label = stringResource(R.string.interest_field)
    val invalidText = stringResource(R.string.interest_invalid)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    OptionRow(
        title = label,
        subtitle = {
            Text(
                when {
                    invalid -> invalidText
                    viewModel.interest > Money.ZERO -> stringResource(R.string.interest_added, viewModel.interest.format())
                    else -> stringResource(R.string.interest_optional)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (invalid) colors.dangerText else colors.muted,
            )
        },
    ) {
        BasicTextField(
            value = viewModel.interestText,
            onValueChange = { viewModel.interestText = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(color = colors.ink, textAlign = TextAlign.End),
            cursorBrush = SolidColor(colors.inverseCard),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            interactionSource = interaction,
            modifier = Modifier.width(104.dp).semantics {
                contentDescription = label
                if (invalid) error(invalidText)
            },
            decorationBox = { field ->
                val border = when {
                    invalid -> colors.dangerSolid
                    focused -> colors.inverseCard
                    else -> colors.fieldBorder
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(PillShape)
                        .background(if (invalid) colors.dangerBg else colors.card)
                        .border(1.dp, border, PillShape)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        if (viewModel.interestText.isEmpty()) {
                            Text("0", style = MaterialTheme.typography.titleMedium, color = colors.muted)
                        }
                        field()
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("%", style = MaterialTheme.typography.titleMedium, color = colors.muted)
                }
            },
        )
    }
}

/** "Como fica": each installment with its due date and amount, in a grey box. */
@Composable
private fun PlanPreview(plan: List<PlannedInstallment>, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val locale = LocalLocale.current.platformLocale
    // A long plan shows its first rows and counts the rest, so the card stays short.
    val shown = if (plan.size > PLAN_ROWS_SHOWN) plan.take(PLAN_ROWS_SHOWN - 1) else plan
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.sunken)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GroupTitle(stringResource(R.string.plan_preview_title))
        shown.forEach { installment ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.plan_row, installment.number, installment.dueDate.dayAndMonth(locale)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSoft,
                    modifier = Modifier.weight(1f),
                )
                Text(installment.amount.format(), style = AppTheme.type.amountStrong, color = colors.ink)
            }
        }
        val rest = plan.size - shown.size
        if (rest > 0) {
            Text(pluralStringResource(R.plurals.plan_more, rest, rest), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        }
    }
}

/** "09/jan" / "09/Jan": the day and the short month name, without the abbreviation dot. */
private fun LocalDate.dayAndMonth(locale: Locale): String =
    format(DateTimeFormatter.ofPattern("dd/MMM", locale)).removeSuffix(".")

@Preview(name = "Como fica", showBackground = true)
@Composable
private fun PlanPreviewPreview() {
    val start = LocalDate.of(2027, 1, 9)
    val plan = InstallmentPlan.calculate(Money(2500), 3, start)
    VendasTheme { PlanPreview(plan) }
}
