package br.vendas.app.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.ui.R
import br.vendas.app.domain.PeriodReport
import br.vendas.app.domain.ProFeature
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.Reports
import br.vendas.app.domain.sum
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.formatCompact
import br.vendas.app.ui.common.longName
import br.vendas.app.ui.common.rememberAppText
import br.vendas.app.ui.common.shortName
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Bar
import br.vendas.app.ui.design.BarChart
import br.vendas.app.ui.design.HeroCard
import br.vendas.app.ui.design.HeroStyle
import br.vendas.app.ui.design.IconAction
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SegmentedChoice
import br.vendas.app.ui.design.TileShape
import br.vendas.app.ui.theme.AppTheme
import java.time.YearMonth

private const val CHART_MONTHS = 6

@Composable
fun ReportsScreen(
    onOpenCustomer: (String) -> Unit,
    onOpenReceivables: () -> Unit,
    onOpenPro: () -> Unit,
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()

    val plan by viewModel.plan.collectAsStateWithLifecycle()

    val isYear = viewModel.period == ReportPeriod.YEAR
    val locked = viewModel.lockedBy(plan)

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
            val today = today()
            val summary = remember(snapshot, year, today) { Reports.yearSummary(snapshot.purchases, year, today) }
            val openTotal = remember(snapshot, today) { snapshot.customerBalances(today).map { it.openAmount }.sum() }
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
                if (locked != null) {
                    item { LockedReport(locked, onOpenPro) }
                } else if (isYear) {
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
                if (locked != null) return@LazyColumn
                if (report.purchaseCount == 0) {
                    item { if (isYear) EmptyPeriod(year.toString(), R.string.reports_empty_hint_year) else EmptyMonth(month) }
                } else {
                    item { Kpis(report, isYear) }
                    if (isYear) item { YearKpis(summary, onOpenMonth = viewModel::openMonth) }
                    item { PaymentSplit(report) }
                    if (plan.allows(ProFeature.RANKINGS)) {
                        item { TopProducts(report) }
                        item { TopCustomers(report, onOpenCustomer) }
                    } else {
                        item { LockedReport(ProFeature.RANKINGS, onOpenPro) }
                    }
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
    val appText = rememberAppText()
    // The chart ends at the selected month, or at the current one when looking back less than 6 months.
    val chartEnd = maxOf(month, minOf(currentMonth, month.plusMonths(CHART_MONTHS - 1L)))
    val chartMonths = remember(purchases, chartEnd) {
        Reports.salesByMonth(purchases, Reports.monthsUpTo(chartEnd, CHART_MONTHS))
    }
    HeroCard(
        label = stringResource(R.string.reports_sold_in_month),
        amount = report.total.format(),
        caption = salesCaption(report),
        style = HeroStyle.NAVY,
    ) {
        BarChart(
            bars = chartMonths.map {
                Bar(it.month.shortName(), it.total.cents, it.total.formatCompact(appText), highlighted = it.month == month)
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
