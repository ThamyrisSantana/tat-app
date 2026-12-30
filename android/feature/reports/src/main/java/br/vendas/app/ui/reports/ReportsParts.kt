package br.vendas.app.ui.reports

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.core.ui.R
import br.vendas.app.data.demo.DemoRepository
import br.vendas.app.domain.Money
import br.vendas.app.domain.PeriodReport
import br.vendas.app.domain.ProFeature
import br.vendas.app.domain.Reports
import br.vendas.app.domain.SHOP_CLOCK
import br.vendas.app.domain.today
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.BarChart
import br.vendas.app.ui.design.IconBadge
import br.vendas.app.ui.design.KpiRow
import br.vendas.app.ui.design.KpiTile
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.ProgressLine
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.plan.ProLockedCard
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme
import kotlinx.coroutines.runBlocking
import java.time.YearMonth
import java.time.format.TextStyle

@Composable
internal fun Kpis(report: PeriodReport, isYear: Boolean) {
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
internal fun PaymentSplit(report: PeriodReport) {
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
            if (report.interestTotal > Money.ZERO) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.reports_interest), style = AppTheme.type.legend, color = colors.muted, modifier = Modifier.weight(1f))
                    Text(report.interestTotal.format(), style = AppTheme.type.legendAmount, color = colors.muted)
                }
            }
        }
    }
}

@Composable
internal fun TopProducts(report: PeriodReport) {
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
internal fun TopCustomers(report: PeriodReport, onOpenCustomer: (String) -> Unit) {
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

/** What this report would show, on a plan that does not have it. */
@Composable
internal fun LockedReport(feature: ProFeature, onOpenPro: () -> Unit) {
    val (title, body) = when (feature) {
        ProFeature.YEAR_REPORT -> R.string.reports_locked_year to R.string.reports_locked_year_body
        ProFeature.OLD_MONTHS -> R.string.reports_locked_month to R.string.reports_locked_month_body
        else -> R.string.reports_locked_rankings to R.string.reports_locked_rankings_body
    }
    ProLockedCard(stringResource(title), stringResource(body), onSeePro = onOpenPro)
}

@Composable
internal fun EmptyMonth(month: YearMonth) {
    EmptyPeriod(month.month.getDisplayName(TextStyle.FULL_STANDALONE, LocalLocale.current.platformLocale), R.string.reports_empty_hint)
}

@Composable
internal fun EmptyPeriod(name: String, @StringRes hint: Int) {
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

/** The current year's report over the demo data the app shows without Supabase. */
private fun previewReport(): PeriodReport {
    val snapshot = runBlocking { DemoRepository().snapshot() }
    return Reports.yearReport(snapshot.purchases, snapshot.payments, snapshot.customerNames, SHOP_CLOCK.today().year)
}

@Preview(name = "Números e pagamento", showBackground = true)
@Composable
private fun KpisAndSplitPreview() {
    val report = previewReport()
    VendasTheme {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Kpis(report, isYear = true)
            PaymentSplit(report)
        }
    }
}

@Preview(name = "Mais vendidos", showBackground = true)
@Composable
private fun TopListsPreview() {
    val report = previewReport()
    VendasTheme {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TopProducts(report)
            TopCustomers(report, onOpenCustomer = {})
        }
    }
}
