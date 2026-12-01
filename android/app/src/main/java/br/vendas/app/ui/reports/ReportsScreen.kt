package br.vendas.app.ui.reports

import androidx.compose.ui.platform.LocalLocale
import java.util.Locale
import java.time.format.TextStyle
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import br.vendas.app.R
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.Money
import br.vendas.app.domain.MonthReport
import br.vendas.app.domain.Reports
import br.vendas.app.domain.sum
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.formatCompact
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.longName
import br.vendas.app.ui.common.shortName
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.Bar
import br.vendas.app.ui.design.BarChart
import br.vendas.app.ui.design.HeroCard
import br.vendas.app.ui.design.IconAction
import br.vendas.app.ui.design.KpiRow
import br.vendas.app.ui.design.KpiTile
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.ProgressLine
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.design.TileShape
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject

private const val CHART_MONTHS = 6

@HiltViewModel
class ReportsViewModel @Inject constructor(repository: SalesRepository) : ViewModel() {
    val loader = AutoLoader(viewModelScope, repository.changes) { repository.snapshot() }

    var month by mutableStateOf(YearMonth.from(today()))
        private set

    val currentMonth: YearMonth get() = YearMonth.from(today())

    fun previous() {
        month = month.minusMonths(1)
    }

    fun next() {
        if (month < currentMonth) month = month.plusMonths(1)
    }

    fun select(month: YearMonth) {
        this.month = month
    }
}

@Composable
fun ReportsScreen(
    onOpenCustomer: (String) -> Unit,
    onOpenReceivables: () -> Unit,
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.nav_reports), subtitle = stringResource(R.string.reports_subtitle))
        LoadStateContent(state, onRetry = viewModel.loader::retry) { snapshot ->
            val month = viewModel.month
            val report = remember(snapshot, month) {
                Reports.monthReport(snapshot.purchases, snapshot.payments, snapshot.customerNames, month)
            }
            // The chart ends at the selected month, or at the current one when looking back less than 6 months.
            val chartEnd = maxOf(month, minOf(viewModel.currentMonth, month.plusMonths(CHART_MONTHS - 1L)))
            val chartMonths = remember(snapshot, chartEnd) {
                Reports.salesByMonth(snapshot.purchases, Reports.monthsUpTo(chartEnd, CHART_MONTHS))
            }
            val openTotal = remember(snapshot) { snapshot.customerBalances(today()).map { it.openAmount }.sum() }
            val colors = AppTheme.colors

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { MonthSelector(viewModel) }
                item {
                    HeroCard(
                        label = stringResource(R.string.reports_sold_in_month),
                        amount = report.total.format(),
                        caption = if (report.purchaseCount == 0) stringResource(R.string.reports_no_sales)
                        else stringResource(
                            R.string.two_parts,
                            pluralStringResource(R.plurals.sales_count, report.purchaseCount, report.purchaseCount),
                            pluralStringResource(R.plurals.customers_count, report.customerCount, report.customerCount),
                        ),
                    ) {
                        BarChart(
                            bars = chartMonths.map {
                                Bar(it.month.shortName(), it.total.cents, it.total.formatCompact(), highlighted = it.month == month)
                            },
                            onBarClick = { viewModel.select(chartMonths[it].month) },
                            chartHeight = 56.dp,
                            highlightColor = colors.gold,
                            barColor = colors.onInverseMuted.copy(alpha = 0.35f),
                            highlightTextColor = colors.onInverseCard,
                            textColor = colors.snackbarAction,
                            showValues = false,
                        )
                    }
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
                    item { EmptyMonth(month) }
                } else {
                    item { Kpis(report) }
                    item { PaymentSplit(report) }
                    item { TopProducts(report) }
                    item { TopCustomers(report, onOpenCustomer) }
                }
            }
        }
    }
}

@Composable
private fun MonthSelector(viewModel: ReportsViewModel) {
    val canGoForward = viewModel.month < viewModel.currentMonth
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(TileShape)
            .background(AppTheme.colors.card)
            .border(1.dp, AppTheme.colors.cardBorder, TileShape)
            .padding(4.dp),
    ) {
        IconAction(AppIcons.ChevronLeft, stringResource(R.string.month_previous), viewModel::previous)
        Text(
            viewModel.month.longName(),
            style = AppTheme.type.sectionTitle.copy(fontSize = 19.sp),
            color = AppTheme.colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        if (canGoForward) IconAction(AppIcons.ChevronRight, stringResource(R.string.month_next), viewModel::next) else Spacer(Modifier.width(44.dp))
    }
}

@Composable
private fun Kpis(report: MonthReport) {
    KpiRow {
        KpiTile(
            label = stringResource(R.string.reports_received),
            value = report.received.format(),
            caption = stringResource(R.string.reports_received_caption),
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

/** How the month's sales were paid: one stacked bar and a line per form of payment. */
@Composable
private fun PaymentSplit(report: MonthReport) {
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
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Text(amount.format(), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold), color = colors.ink)
                }
            }
        }
    }
}

@Composable
private fun TopProducts(report: MonthReport) {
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
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopCustomers(report: MonthReport, onOpenCustomer: (String) -> Unit) {
    Panel(contentPadding = PaddingValues(top = 16.dp, bottom = 4.dp)) {
        SectionHeader(stringResource(R.string.reports_top_customers), modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp))
        report.topCustomers.forEachIndexed { index, customer ->
            if (index > 0) RowDivider()
            ListRow(
                title = customer.name,
                subtitle = pluralStringResource(R.plurals.purchases_count, customer.purchaseCount, customer.purchaseCount),
                leading = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}", style = AppTheme.type.sectionTitle.copy(fontSize = 18.sp), color = AppTheme.colors.fieldBorder, modifier = Modifier.width(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Avatar(customer.name, size = 36.dp)
                    }
                },
                trailing = { Text(customer.total.format(), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = AppTheme.colors.ink) },
                onClick = { onOpenCustomer(customer.customerId) },
            )
        }
    }
}

@Composable
private fun EmptyMonth(month: YearMonth) {
    Panel(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 32.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(AppIcons.BarChart, contentDescription = null, tint = AppTheme.colors.fieldBorder, modifier = Modifier.size(40.dp))
            Text(
                stringResource(R.string.reports_no_sales_in, month.month.getDisplayName(TextStyle.FULL_STANDALONE, LocalLocale.current.platformLocale)),
                style = AppTheme.type.sectionTitle,
                color = AppTheme.colors.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
            )
            Text(
                stringResource(R.string.reports_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}
