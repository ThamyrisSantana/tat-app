package br.vendas.app.ui.reports

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.vendas.app.core.ui.R
import br.vendas.app.domain.PeriodReport
import br.vendas.app.domain.YearSummary
import br.vendas.app.ui.common.formatCompact
import br.vendas.app.ui.common.longName
import br.vendas.app.ui.common.rememberAppText
import br.vendas.app.ui.common.shortName
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.Bar
import br.vendas.app.ui.design.BarChart
import br.vendas.app.ui.design.HeroCard
import br.vendas.app.ui.design.HeroStyle
import br.vendas.app.ui.design.KpiRow
import br.vendas.app.ui.design.KpiTile
import br.vendas.app.ui.theme.AppTheme
import java.time.YearMonth
import java.time.format.TextStyle
import kotlin.math.abs

/**
 * The year on the violet card: total sold, the change on the year before, and
 * one bar per month (the best month in gold). Tapping a month opens its report.
 */
@Composable
internal fun YearHero(
    summary: YearSummary,
    report: PeriodReport,
    currentMonth: YearMonth,
    onOpenMonth: (YearMonth) -> Unit,
) {
    val colors = AppTheme.colors
    val appText = rememberAppText()
    HeroCard(
        label = stringResource(R.string.reports_sold_in_year),
        amount = report.total.format(),
        caption = salesCaption(report),
        style = HeroStyle.NAVY,
    ) {
        changeText(summary)?.let {
            Text(
                it,
                style = AppTheme.type.legend,
                color = colors.onInverseCard,
            )
        }
        BarChart(
            bars = summary.months.map {
                Bar(
                    // Twelve bars leave room for one letter each; TalkBack reads the whole name.
                    label = it.month.shortName().take(1),
                    value = it.total.cents,
                    valueLabel = it.total.formatCompact(appText),
                    highlighted = it.month == summary.bestMonth?.month,
                    spokenLabel = it.month.longName(),
                    clickable = it.month <= currentMonth,
                )
            },
            onBarClick = { onOpenMonth(summary.months[it].month) },
            chartHeight = 64.dp,
            highlightColor = colors.gold,
            barColor = colors.onInverseMuted.copy(alpha = 0.35f),
            highlightTextColor = colors.onInverseCard,
            textColor = colors.snackbarAction,
            showValues = false,
            spacing = 4.dp,
        )
        if (summary.bestMonth != null) {
            Text(
                stringResource(R.string.reports_tap_month),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onInverseMuted,
            )
        }
    }
}

/** "23% a mais que no mesmo período de 2025", or null without sales the year before. */
@Composable
private fun changeText(summary: YearSummary): String? {
    val change = summary.changePercent ?: return null
    val previousYear = summary.year - 1
    val running = summary.year >= today().year
    return when {
        change > 0 -> stringResource(if (running) R.string.reports_change_up_to_date else R.string.reports_change_up, change, previousYear)
        change < 0 -> stringResource(if (running) R.string.reports_change_down_to_date else R.string.reports_change_down, abs(change), previousYear)
        else -> stringResource(if (running) R.string.reports_change_same_to_date else R.string.reports_change_same, previousYear)
    }
}

/** Best month and the average per month, below the received and average-sale tiles. */
@Composable
internal fun YearKpis(summary: YearSummary, onOpenMonth: (YearMonth) -> Unit) {
    val best = summary.bestMonth ?: return
    val locale = LocalLocale.current.platformLocale
    KpiRow {
        KpiTile(
            label = stringResource(R.string.reports_best_month),
            value = best.month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.uppercase(locale) },
            caption = best.total.format(),
            modifier = Modifier.weight(1f),
            onClick = { onOpenMonth(best.month) },
        )
        KpiTile(
            label = stringResource(R.string.reports_monthly_average),
            value = summary.monthlyAverage.format(),
            caption = pluralStringResource(R.plurals.reports_over_months, summary.monthsCounted, summary.monthsCounted),
            modifier = Modifier.weight(1f),
        )
    }
}
