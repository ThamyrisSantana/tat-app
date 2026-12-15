package br.vendas.app.ui.payments

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Money
import br.vendas.app.domain.PaymentAllocation
import br.vendas.app.domain.sum
import br.vendas.app.ui.common.DateChip
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.CardShape
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.TextLink
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme
import java.time.LocalDate

/** Corner of the installment rows, as in the owner's design. */
private val RowShape = RoundedCornerShape(14.dp)

/**
 * "Por parcela": "O que está sendo pago?" with "Marcar todas", then one row per open installment
 * and the ticked count and total. A tap ticks or clears that row, in any order; "Marcar todas"
 * ticks every row, and "Desmarcar todas" clears them.
 */
@Composable
internal fun InstallmentChoice(
    installments: List<PayableInstallment>,
    selectedIds: Set<String>,
    onToggle: (String) -> Unit,
    onToggleAll: () -> Unit,
) {
    val allSelected = installments.isNotEmpty() && installments.all { it.id in selectedIds }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.pay_what_is_paid),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
            color = AppTheme.colors.muted,
            modifier = Modifier.weight(1f),
        )
        if (installments.size > 1) {
            TextLink(stringResource(if (allSelected) R.string.pay_unmark_all else R.string.pay_mark_all), onClick = onToggleAll)
        }
    }
    val today = today()
    val next = installments.firstOrNull { !it.dueDate.isBefore(today) }?.id
    installments.forEach { installment ->
        InstallmentRow(
            installment = installment,
            selected = installment.id in selectedIds,
            overdue = installment.dueDate.isBefore(today),
            isNext = installment.id == next,
            onClick = { onToggle(installment.id) },
        )
    }
    val ticked = installments.filter { it.id in selectedIds }
    Text(
        if (ticked.isEmpty()) {
            stringResource(R.string.pay_select_hint)
        } else {
            pluralStringResource(R.plurals.pay_selected_summary, ticked.size, ticked.map { it.remaining }.sum().format(), ticked.size)
        },
        style = MaterialTheme.typography.bodySmall,
        color = AppTheme.colors.muted,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
    )
}

@Composable
private fun InstallmentRow(installment: PayableInstallment, selected: Boolean, overdue: Boolean, isNext: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val due = if (overdue) {
        stringResource(R.string.pay_row_overdue, installment.dueDate.formatShort())
    } else {
        stringResource(R.string.pay_row_due, installment.dueDate.formatShort())
    }
    val subtitle = listOfNotNull(
        installment.purchaseDate?.let { stringResource(R.string.pay_row_purchase, it.formatShort()) },
        due,
        if (isNext) stringResource(R.string.pay_row_next) else null,
    ).joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RowShape)
            .background(if (selected) colors.infoBg else colors.card)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.inverseCard else colors.cardBorder, RowShape)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (selected) colors.inverseCard else colors.card)
                .border(1.5.dp, if (selected) colors.inverseCard else colors.fieldBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(AppIcons.Check, contentDescription = null, tint = colors.onInverseCard, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.pay_row_title, installment.number, installment.count),
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = colors.ink,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                color = when {
                    overdue -> colors.dangerText
                    selected -> colors.inverseCard
                    else -> colors.muted
                },
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(installment.remaining.format(), style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), color = colors.ink)
    }
}

/** "Outro valor": the quick amounts, the free amount and how it will be applied. */
@Composable
internal fun OtherAmount(
    context: PaymentContext,
    amountText: String,
    onAmountChange: (String) -> Unit,
    preview: Result<List<PaymentAllocation>>?,
) {
    val amount = Money.parse(amountText)
    if (context.suggestions.isNotEmpty()) {
        SuggestionCards(context.suggestions, selected = amount, onSelect = { onAmountChange(it.toInputText()) })
    }
    OutlinedTextField(
        shape = FieldShape,
        colors = fieldColors(),
        value = amountText,
        onValueChange = onAmountChange,
        label = { Text(stringResource(R.string.pay_amount)) },
        prefix = { Text("R$ ", style = MaterialTheme.typography.titleLarge, color = AppTheme.colors.muted) },
        // Big amount, in the brand's display font.
        textStyle = AppTheme.type.heroAmount.copy(color = AppTheme.colors.ink, fontSize = 28.sp, lineHeight = 34.sp),
        singleLine = true,
        isError = amountText.isNotBlank() && amount == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
    HowApplied(context, preview)
}

/** "COMO O VALOR SERÁ APLICADO": which installments the typed amount pays, or why it cannot. */
@Composable
private fun HowApplied(context: PaymentContext, preview: Result<List<PaymentAllocation>>?) {
    val howApplied = stringResource(R.string.pay_how_applied)
    Panel(contentPadding = PaddingValues(16.dp), modifier = Modifier.border(1.dp, AppTheme.colors.cardBorder, CardShape)) {
        Text(
            stringResource(R.string.pay_how_applied_caps),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.5.sp),
            color = AppTheme.colors.muted,
            modifier = Modifier.clearAndSetSemantics { contentDescription = howApplied },
        )
        when {
            preview == null -> Text(
                stringResource(R.string.pay_explainer),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.muted,
                modifier = Modifier.padding(top = 6.dp),
            )
            preview.isFailure -> Text(
                stringResource(R.string.error_payment_exceeds_amount, context.openAmount.format()),
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.dangerText,
                modifier = Modifier.padding(top = 6.dp),
            )
            else -> preview.getOrThrow().forEach { allocation ->
                val candidate = context.candidates.first { it.installmentId == allocation.installmentId }
                AllocationLine(context.labels[allocation.installmentId].orEmpty(), allocation.amount, candidate.remaining)
            }
        }
    }
}

@Composable
private fun AllocationLine(label: String, amount: Money, remaining: Money) {
    val settles = amount >= remaining
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(if (settles) AppTheme.colors.successBg else AppTheme.colors.warningBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                AppIcons.Check,
                contentDescription = null,
                tint = if (settles) AppTheme.colors.successText else AppTheme.colors.warningText,
                modifier = Modifier.size(14.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.ink)
            Text(
                if (settles) stringResource(R.string.pay_settles) else stringResource(R.string.pay_will_remain, (remaining - amount).format()),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = if (settles) AppTheme.colors.successText else AppTheme.colors.warningText,
            )
        }
        Text(amount.format(), style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink)
    }
}

/** Quick amounts side by side ("Próxima parcela", "Em atraso", "Tudo em aberto"); the chosen one turns violet. */
@Composable
private fun SuggestionCards(suggestions: List<Pair<String, Money>>, selected: Money?, onSelect: (Money) -> Unit) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(12.dp)
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 3,
    ) {
        suggestions.forEach { (label, value) ->
            val isSelected = value == selected
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .background(if (isSelected) colors.infoBg else colors.card)
                    .border(if (isSelected) 1.5.dp else 1.dp, if (isSelected) colors.inverseCard else colors.cardBorder, shape)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(value) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    label.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isSelected) colors.inverseCard else colors.muted,
                )
                Text(value.format(), style = AppTheme.type.amount.copy(fontWeight = FontWeight.Bold), color = colors.ink)
            }
        }
    }
}

/**
 * The bottom of the sheet, fixed under the list: the payment date ("Hoje, 15/12") and
 * "Observação" side by side, the note field once that is tapped (or while it has text), the
 * error, and the [button].
 */
@Composable
internal fun PaymentFooter(
    paidOn: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    error: String?,
    button: @Composable () -> Unit,
) {
    val colors = AppTheme.colors
    var noteOpen by remember { mutableStateOf(notes.isNotEmpty()) }
    HorizontalDivider(color = colors.divider)
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (noteOpen || notes.isNotEmpty()) {
            OutlinedTextField(
                shape = FieldShape,
                colors = fieldColors(),
                value = notes,
                onValueChange = onNotesChange,
                label = { Text(stringResource(R.string.pay_note)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            DateChip(
                paidOn,
                onDateChange = onDateChange,
                contentDescription = stringResource(R.string.pay_date),
                background = colors.card,
                text = if (paidOn == today()) stringResource(R.string.date_today_short, paidOn.formatShort()) else paidOn.formatShort(),
                modifier = Modifier.border(1.dp, colors.fieldBorder, PillShape),
            )
            NoteChip(filled = notes.isNotBlank(), onClick = { noteOpen = !noteOpen || notes.isNotEmpty() })
        }
        error?.let { Text(it, color = colors.dangerText, style = MaterialTheme.typography.bodyMedium) }
        button()
    }
}

/** "Observação" beside the date: opens the note field; violet while the payment has a note. */
@Composable
private fun NoteChip(filled: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .clip(PillShape)
            .background(if (filled) colors.infoBg else colors.card)
            .border(1.dp, if (filled) colors.inverseCard else colors.fieldBorder, PillShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(AppIcons.Note, contentDescription = null, tint = colors.inverseCard, modifier = Modifier.size(16.dp))
        Text(stringResource(R.string.pay_note_chip), style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = colors.ink)
    }
}
