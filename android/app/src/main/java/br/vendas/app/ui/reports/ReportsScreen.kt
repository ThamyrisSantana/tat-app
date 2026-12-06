package br.vendas.app.ui.reports

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.vendas.app.R
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.Money
import br.vendas.app.domain.PeriodReport
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.Reports
import br.vendas.app.domain.sum
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.formatCompact
import br.vendas.app.ui.common.longName
import br.vendas.app.ui.common.shortName
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.Bar
import br.vendas.app.ui.design.BarChart
import br.vendas.app.ui.design.HeroCard
import br.vendas.app.ui.design.IconAction
import br.vendas.app.ui.design.IconBadge
import br.vendas.app.ui.design.KpiRow
import br.vendas.app.ui.design.KpiTile
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.ProgressLine
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.design.SegmentedChoice
import br.vendas.app.ui.design.TileShape
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

private const val CHART_MONTHS = 6

/** Whether the screen sums up one month or a whole year. */
enum class ReportPeriod { MONTH, YEAR }

@HiltViewModel
class ReportsViewModel @Inject constructor(repository: SalesRepository) : ViewModel() {
    val loader = AutoLoader(viewModelScope, repository.changes) { repository.snapshot() }

    var period by mutableStateOf(ReportPeriod.MONTH)
        private set

    var month by mutableStateOf(YearMonth.from(today()))
        private set

    var year by mutableStateOf(today().year)
        private set

    val currentMonth: YearMonth get() = YearMonth.from(today())

    val canGoForward: Boolean
        get() = if (period == ReportPeriod.MONTH) month < currentMonth else year < currentMonth.year

    fun choose(period: ReportPeriod) {
        // Switching to the year shows the year of the month being looked at.
        if (period == ReportPeriod.YEAR && this.period == ReportPeriod.MONTH) year = month.year
        this.period = period
    }

    fun previous() {
        if (period == ReportPeriod.MONTH) month = month.minusMonths(1) else year -= 1
    }

    fun next() {
        if (!canGoForward) return
        if (period == ReportPeriod.MONTH) month = month.plusMonths(1) else year += 1
    }

    fun select(month: YearMonth) {
        this.month = month
    }

    /** From the year's chart: open that month's report. */
    fun openMonth(month: YearMonth) {
        if (month > currentMonth) return
        this.month = month
        period = ReportPeriod.MONTH
    }
}

@Composable
fun ReportsScreen(
    onOpenCustomer: (String) -> Unit,
    onOpenReceivables: () -> Unit,
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()

    val isYear = viewModel.period == ReportPeriod.YEAR

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            stringResource(R.string.nav_reports),
            subtitle = stringResource(if (isYear) R.string.reports_subtitle_year else R.string.reports_subtitle),
        )
        LoadStateContent(state, onRetry = viewModel.loader::retry) { snapshot ->
            val month = viewModel.month
            val year = viewModel.year
            val report = remember(snapshot, isYear, month, year) {
                if (isYear) Reports.yearReport(snapshot.purchases, snapshot.payments, snapshot.customerNames, year)
                else Reports.monthReport(snapshot.purchases, snapshot.payments, snapshot.customerNames, month)
            }
            val summary = remember(snapshot, year) { Reports.yearSummary(snapshot.purchases, year, today()) }
            val openTotal = remember(snapshot) { snapshot.customerBalances(today()).map { it.openAmount }.sum() }
            val colors = AppTheme.colors

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    SegmentedChoice(
                        options = listOf(
                            ReportPeriod.MONTH to stringResource(R.string.reports_period_month),
                            ReportPeriod.YEAR to stringResource(R.string.reports_period_year),
                        ),
                        selected = viewModel.period,
                        onSelect = viewModel::choose,
                    )
                }
                item { PeriodSelector(viewModel) }
                if (isYear) {
                    item { YearHero(summary, report, viewModel.currentMonth, onOpenMonth = viewModel::openMonth) }
                } else {
                    item { MonthHero(snapshot.purchases, report, month, viewModel.currentMonth, onSelect = viewModel::select) }
                }
                item {
                    Panel(contentPadding = PaddingValues(vertical = 4.dp)) {
                        ListRow(
                            title = stringResource(R.string.receivables_title),
                            subtitle = stringResource(R.string.receivables_subtitle),
                            trailing = {
                                Text(openTotal.format(), style = MaterialTheme.typography.titleSmall, color = colors.ink)
                            },
                            showArrow = true,
                            onClick = onOpenReceivables,
                        )
                    }
                }
                if (report.purchaseCount == 0) {
                    item { if (isYear) EmptyPeriod(year.toString(), R.string.reports_empty_hint_year) else EmptyMonth(month) }
                } else {
                    item { Kpis(report, isYear) }
                    if (isYear) item { YearKpis(summary, onOpenMonth = viewModel::openMonth) }
                    item { PaymentSplit(report) }
                    item { TopProducts(report) }
                    item { TopCustomers(report, onOpenCustomer) }
                }
            }
        }
    }
}

@Composable
private fun MonthHero(
    purchases: List<Purchase>,
    report: PeriodReport,
    month: YearMonth,
    currentMonth: YearMonth,
    onSelect: (YearMonth) -> Unit,
) {
    val colors = AppTheme.colors
    // The chart ends at the selected month, or at the current one when looking back less than 6 months.
    val chartEnd = maxOf(month, minOf(currentMonth, month.plusMonths(CHART_MONTHS - 1L)))
    val chartMonths = remember(purchases, chartEnd) {
        Reports.salesByMonth(purchases, Reports.monthsUpTo(chartEnd, CHART_MONTHS))
    }
    HeroCard(
        label = stringResource(R.string.reports_sold_in_month),
        amount = report.total.format(),
        caption = salesCaption(report),
    ) {
        BarChart(
            bars = chartMonths.map {
                Bar(it.month.shortName(), it.total.cents, it.total.formatCompact(), highlighted = it.month == month)
            },
            onBarClick = { onSelect(chartMonths[it].month) },
            chartHeight = 56.dp,
            highlightColor = colors.gold,
            barColor = colors.onInverseMuted.copy(alpha = 0.35f),
            highlightTextColor = colors.onInverseCard,
            textColor = colors.snackbarAction,
            showValues = false,
        )
    }
}

/** "43 vendas · 12 clientes", or "nenhuma venda". */
@Composable
internal fun salesCaption(report: PeriodReport): String =
    if (report.purchaseCount == 0) {
        stringResource(R.string.reports_no_sales)
    } else {
        stringResource(
            R.string.two_parts,
            pluralStringResource(R.plurals.sales_count, report.purchaseCount, report.purchaseCount),
            pluralStringResource(R.plurals.customers_count, report.customerCount, report.customerCount),
        )
    }

@Composable
private fun PeriodSelector(viewModel: ReportsViewModel) {
    val isYear = viewModel.period == ReportPeriod.YEAR
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(TileShape)
            .background(AppTheme.colors.card)
            .border(1.dp, AppTheme.colors.cardBorder, TileShape)
            .padding(4.dp),
    ) {
        IconAction(
            AppIcons.ChevronLeft,
            stringResource(if (isYear) R.string.year_previous else R.string.month_previous),
            viewModel::previous,
        )
        Text(
            if (isYear) viewModel.year.toString() else viewModel.month.longName(),
            style = AppTheme.type.periodTitle,
            color = AppTheme.colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        if (viewModel.canGoForward) {
            IconAction(AppIcons.ChevronRight, stringResource(if (isYear) R.string.year_next else R.string.month_next), viewModel::next)
        } else {
            Spacer(Modifier.width(44.dp))
        }
    }
}

@Composable
private fun Kpis(report: PeriodReport, isYear: Boolean) {
    KpiRow {
        KpiTile(
            label = stringResource(R.string.reports_received),
            value = report.received.format(),
            caption = stringResource(if (isYear) R.string.reports_received_caption_year else R.string.reports_received_caption),
            valueColor = AppTheme.colors.inverseCard,
            modifier = Modifier.weight(1f),
        )
        KpiTile(
            label = stringResource(R.string.reports_average_ticket),
            value = report.averageTicket.format(),
            caption = stringResource(R.string.reports_per_sale),
            modifier = Modifier.weight(1f),
        )
    }
}

/** How the period's sales were paid: one stacked bar and a line per form of payment. */
@Composable
private fun PaymentSplit(report: PeriodReport) {
    val colors = AppTheme.colors
    val total = report.total.cents.coerceAtLeast(1L)
    val parts = listOf(
        Triple(stringResource(R.string.reports_installments), report.installmentsTotal, colors.inverseCard),
        Triple(stringResource(R.string.payment_cash), report.cashTotal, colors.gold),
    )
    Panel {
        SectionHeader(stringResource(R.string.reports_payment_method), modifier = Modifier.padding(bottom = 12.dp))
        Row(Modifier.fillMaxWidth().height(12.dp).clip(PillShape).background(colors.sunken)) {
            parts.filter { it.second.cents > 0 }.forEach { (_, amount, color) ->
                Box(Modifier.weight(amount.cents.toFloat()).fillMaxHeight().background(color))
            }
        }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            parts.forEach { (label, amount, color) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.reports_share, label, (amount.cents * 100 / total).toInt()),
                        style = AppTheme.type.legend,
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Text(amount.format(), style = AppTheme.type.legendAmount, color = colors.ink)
                }
            }
        }
    }
}

@Composable
private fun TopProducts(report: PeriodReport) {
    val colors = AppTheme.colors
    Panel {
        SectionHeader(stringResource(R.string.reports_top_products), modifier = Modifier.padding(bottom = 4.dp))
        val maxQuantity = report.topProducts.maxOfOrNull { it.quantity }?.coerceAtLeast(1) ?: 1
        report.topProducts.forEachIndexed { index, product ->
            if (index > 0) RowDivider()
            Column(Modifier.padding(vertical = 10.dp)) {
                Row {
                    Text(product.name, style = MaterialTheme.typography.titleSmall, color = colors.ink, modifier = Modifier.weight(1f))
                    Text(product.total.format(), style = MaterialTheme.typography.titleSmall, color = colors.ink)
                }
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProgressLine(product.quantity.toFloat() / maxQuantity, Modifier.weight(1f), color = colors.tomato)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        pluralStringResource(R.plurals.units_count, product.quantity, product.quantity),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopCustomers(report: PeriodReport, onOpenCustomer: (String) -> Unit) {
    Panel(contentPadding = PaddingValues(top = 16.dp, bottom = 4.dp)) {
        SectionHeader(stringResource(R.string.reports_top_customers), modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp))
        report.topCustomers.forEachIndexed { index, customer ->
            if (index > 0) RowDivider()
            ListRow(
                title = customer.name,
                subtitle = pluralStringResource(R.plurals.purchases_count, customer.purchaseCount, customer.purchaseCount),
                leading = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}", style = AppTheme.type.periodTitle, color = AppTheme.colors.fieldBorder, modifier = Modifier.width(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Avatar(customer.name, size = 36.dp)
                    }
                },
                trailing = { Text(customer.total.format(), style = AppTheme.type.amountStrong, color = AppTheme.colors.ink) },
                onClick = { onOpenCustomer(customer.customerId) },
            )
        }
    }
}

@Composable
private fun EmptyMonth(month: YearMonth) {
    EmptyPeriod(month.month.getDisplayName(TextStyle.FULL_STANDALONE, LocalLocale.current.platformLocale), R.string.reports_empty_hint)
}

@Composable
private fun EmptyPeriod(name: String, @StringRes hint: Int) {
    Panel(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 32.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconBadge(AppIcons.BarChart, Tone.NEUTRAL, size = 48.dp)
            Text(
                stringResource(R.string.reports_no_sales_in, name),
                style = AppTheme.type.sectionTitle,
                color = AppTheme.colors.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() },
            )
            Text(
                stringResource(hint),
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}
