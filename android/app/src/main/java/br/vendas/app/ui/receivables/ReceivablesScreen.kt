package br.vendas.app.ui.receivables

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.vendas.app.R
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.Money
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.domain.ReceivableMonth
import br.vendas.app.domain.Receivables
import br.vendas.app.domain.Reports
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.EmptyBox
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.longName
import br.vendas.app.ui.common.shortName
import br.vendas.app.ui.design.AmountWithPill
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.HeroCard
import br.vendas.app.ui.design.HeroFigure
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class ReceivablesData(
    val summary: Receivables,
    val overdue: List<OpenInstallment>,
    /** Each coming month with its installments. */
    val months: List<Pair<ReceivableMonth, List<OpenInstallment>>>,
)

@HiltViewModel
class ReceivablesViewModel @Inject constructor(repository: SalesRepository) : ViewModel() {
    val loader = AutoLoader(viewModelScope, repository.changes) {
        val snapshot = repository.snapshot()
        val today = today()
        val summary = Reports.receivables(snapshot.purchases, today)
        val open = snapshot.openInstallmentsDueUntil(LocalDate.MAX)
        val byMonth = open.filterNot { it.installment.isOverdue(today) }.groupBy { YearMonth.from(it.installment.dueDate) }
        ReceivablesData(
            summary = summary,
            overdue = open.filter { it.installment.isOverdue(today) },
            months = summary.months.map { it to byMonth[it.month].orEmpty() },
        )
    }
}

@Composable
fun ReceivablesScreen(
    onBack: () -> Unit,
    onOpenCustomer: (String) -> Unit,
    viewModel: ReceivablesViewModel = hiltViewModel(),
) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf<String?>(YearMonth.from(today()).toString()) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.receivables_title), subtitle = stringResource(R.string.receivables_subtitle), onBack = onBack)
        LoadStateContent(state, onRetry = viewModel.loader::retry) { data ->
            val summary = data.summary
            val currentMonth = YearMonth.from(today())
            val thisMonth = summary.months.firstOrNull { it.month == currentMonth }?.amount ?: Money.ZERO
            val openCount = summary.months.sumOf { it.installmentCount } + summary.overdueCount
            val customerCount = (data.overdue + data.months.flatMap { it.second }).map { it.customerId }.distinct().size
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    HeroCard(
                        label = stringResource(R.string.total_to_receive),
                        amount = summary.totalOpen.format(),
                        caption = stringResource(
                            R.string.two_parts,
                            pluralStringResource(R.plurals.installments_count, openCount, openCount),
                            pluralStringResource(R.plurals.customers_count, customerCount, customerCount),
                        ),
                    ) {
                        Row {
                            HeroFigure(stringResource(R.string.overdue), summary.overdue.format(), Modifier.weight(1f))
                            HeroFigure(stringResource(R.string.due_this_month), thisMonth.format(), Modifier.weight(1f))
                        }
                    }
                }
                if (summary.months.isNotEmpty()) {
                    item {
                        Panel {
                            SectionHeader(stringResource(R.string.receivables_forecast), modifier = Modifier.padding(bottom = 12.dp))
                            val shown = summary.months.take(6)
                            val max = shown.maxOf { it.amount.cents }.coerceAtLeast(1L)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                shown.forEach { month ->
                                    ForecastLine(
                                        label = month.month.shortName(),
                                        amount = month.amount.format(),
                                        fraction = month.amount.cents.toFloat() / max,
                                        current = month.month == currentMonth,
                                        onClick = { expanded = month.month.toString() },
                                    )
                                }
                            }
                        }
                    }
                }
                if (data.overdue.isNotEmpty()) {
                    item {
                        InstallmentsPanel(
                            title = stringResource(R.string.receivables_overdue),
                            subtitle = stringResource(
                                R.string.two_parts,
                                pluralStringResource(R.plurals.installments_count, summary.overdueCount, summary.overdueCount),
                                summary.overdue.format(),
                            ),
                            installments = data.overdue,
                            overdue = true,
                            onOpenCustomer = onOpenCustomer,
                        )
                    }
                }
                if (data.months.isEmpty() && data.overdue.isEmpty()) {
                    item { Panel { EmptyBox(stringResource(R.string.receivables_empty), icon = AppIcons.CalendarCheck) } }
                }
                items(data.months, key = { it.first.month.toString() }) { (month, installments) ->
                    val key = month.month.toString()
                    MonthPanel(
                        month = month,
                        installments = installments,
                        current = month.month == currentMonth,
                        expanded = expanded == key,
                        onToggle = { expanded = if (expanded == key) null else key },
                        onOpenCustomer = onOpenCustomer,
                    )
                }
            }
        }
    }
}

/** One month of the forecast: its name, a horizontal bar and the amount. */
@Composable
private fun ForecastLine(label: String, amount: String, fraction: Float, current: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.muted, modifier = Modifier.width(40.dp))
        Box(Modifier.weight(1f).height(10.dp).clip(PillShape).background(colors.sunken)) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                    .height(10.dp)
                    .clip(PillShape)
                    .background(if (current) colors.gold else colors.inverseCard),
            )
        }
        Text(amount, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold), color = colors.ink)
    }
}

@Composable
private fun MonthPanel(
    month: ReceivableMonth,
    installments: List<OpenInstallment>,
    current: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenCustomer: (String) -> Unit,
) {
    val colors = AppTheme.colors
    Panel(contentPadding = PaddingValues(0.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onToggle).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (current) colors.warningBg else colors.infoBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    month.month.shortName().uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (current) colors.warningText else colors.infoText,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(month.month.longName(), style = MaterialTheme.typography.titleSmall, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(pluralStringResource(R.plurals.installments_count, month.installmentCount, month.installmentCount), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            Text(month.amount.format(), style = AppTheme.type.amount, color = colors.ink)
            Icon(
                if (expanded) AppIcons.ChevronUp else AppIcons.ChevronDown,
                contentDescription = stringResource(if (expanded) R.string.action_collapse else R.string.action_expand),
                tint = colors.muted,
                modifier = Modifier.padding(start = 6.dp).size(20.dp),
            )
        }
        if (expanded) {
            installments.forEach { item ->
                RowDivider()
                InstallmentLine(item, overdue = false, onOpenCustomer)
            }
        }
    }
}

@Composable
private fun InstallmentsPanel(
    title: String,
    subtitle: String,
    installments: List<OpenInstallment>,
    overdue: Boolean,
    onOpenCustomer: (String) -> Unit,
) {
    Panel(contentPadding = PaddingValues(top = 16.dp, bottom = 4.dp)) {
        SectionHeader(title, subtitle = subtitle, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
        installments.forEach { item ->
            RowDivider()
            InstallmentLine(item, overdue, onOpenCustomer)
        }
    }
}

@Composable
private fun InstallmentLine(item: OpenInstallment, overdue: Boolean, onOpenCustomer: (String) -> Unit) {
    val installment = item.installment
    ListRow(
        title = item.customerName,
        subtitle = stringResource(R.string.installment_number, installment.number, item.installmentCount) +
            if (installment.isPartiallyPaid) stringResource(R.string.installment_paid_part_lower, installment.paidAmount.format()) else "",
        leading = { Avatar(item.customerName, size = 36.dp, tone = if (overdue) Tone.DANGER else null) },
        trailing = {
            if (overdue) {
                AmountWithPill(installment.remaining.format(), stringResource(R.string.overdue_since, installment.dueDate.formatShort()), Tone.DANGER)
            } else {
                AmountWithPill(installment.remaining.format(), stringResource(R.string.installment_due, installment.dueDate.formatShort()), Tone.WARNING)
            }
        },
        onClick = { onOpenCustomer(item.customerId) },
    )
}
