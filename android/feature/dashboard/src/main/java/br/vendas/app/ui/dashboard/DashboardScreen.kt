package br.vendas.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.ui.R
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.RemovedCustomerTag
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AmountWithPill
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.HeroCard
import br.vendas.app.ui.design.HeroStat
import br.vendas.app.ui.design.HeroStyle
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenCustomer: (String) -> Unit,
    onOpenOverdueCustomers: () -> Unit,
    onOpenReceivables: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotices: () -> Unit,
    /** "Cobrar" on a late installment: opens that purchase's receipt, which goes to the customer's WhatsApp. */
    onCharge: (String) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()
    val unreadNotices by viewModel.unreadNotices.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandLogo(height = 40.dp)
            Spacer(Modifier.weight(1f))
            NoticesButton(unreadNotices, onOpenNotices)
            Spacer(Modifier.width(8.dp))
            CircleIconButton(AppIcons.Settings, stringResource(R.string.settings_title), onOpenSettings)
        }
        LoadStateContent(state, onRetry = viewModel.loader::retry) { data ->
            PullToRefreshBox(isRefreshing = viewModel.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    // Room at the bottom for the "Nova venda" button and the navigation bar.
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 190.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        HeroCard(
                            label = stringResource(R.string.total_to_receive),
                            amount = data.totalOpen.format(),
                            actionLabel = stringResource(R.string.dashboard_report),
                            actionIcon = AppIcons.BarChart,
                            onAction = onOpenReports,
                            onClick = onOpenReceivables,
                            style = HeroStyle.NAVY_CIRCLES,
                        ) {
                            OpenAmountBar(data)
                            OpenAmountStats(data, onOpenOverdueCustomers = onOpenOverdueCustomers, onOpenReceivables = onOpenReceivables)
                        }
                    }
                    if (data.overdue.isNotEmpty()) {
                        item { ListTitle(stringResource(R.string.dashboard_overdue_installments)) }
                        item {
                            InstallmentList(data.overdue) { item ->
                                ListRow(
                                    title = item.customerName,
                                    subtitle = stringResource(
                                        R.string.installment_overdue_line,
                                        item.installment.number,
                                        item.installmentCount,
                                        item.installment.dueDate.formatShort(),
                                    ),
                                    subtitleColor = AppTheme.colors.dangerText,
                                    leading = { Avatar(item.customerName, tone = Tone.DANGER) },
                                    tag = if (item.customerRemoved) ({ RemovedCustomerTag() }) else null,
                                    trailing = {
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(item.installment.remaining.format(), style = AppTheme.type.amount, color = AppTheme.colors.ink, maxLines = 1)
                                            PrimaryButton(
                                                stringResource(R.string.action_charge),
                                                onClick = { onCharge(item.installment.purchaseId) },
                                                dark = true,
                                                compact = true,
                                            )
                                        }
                                    },
                                    onClick = { onOpenCustomer(item.customerId) },
                                )
                            }
                        }
                    }
                    item { ListTitle(stringResource(R.string.dashboard_due_next_7_days)) }
                    item {
                        if (data.upcoming.isEmpty()) {
                            Panel { Text(stringResource(R.string.dashboard_nothing_due), style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.muted) }
                        } else {
                            InstallmentList(data.upcoming) { item ->
                                ListRow(
                                    title = item.customerName,
                                    subtitle = stringResource(R.string.installment_number, item.installment.number, item.installmentCount) +
                                        if (item.installment.isPartiallyPaid) stringResource(R.string.installment_paid_part, item.installment.paidAmount.format()) else "",
                                    leading = { Avatar(item.customerName) },
                                    tag = if (item.customerRemoved) ({ RemovedCustomerTag() }) else null,
                                    trailing = {
                                        val dueToday = item.installment.dueDate == today()
                                        AmountWithPill(
                                            amount = item.installment.remaining.format(),
                                            pill = if (dueToday) stringResource(R.string.dashboard_due_today) else weekdayAndDate(item.installment.dueDate),
                                            tone = if (dueToday) Tone.WARNING else Tone.NEUTRAL,
                                        )
                                    },
                                    onClick = { onOpenCustomer(item.customerId) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Splits what is open into late (orange), due in 7 days (white) and later (faint). */
@Composable
private fun OpenAmountBar(data: DashboardData) {
    val colors = AppTheme.colors
    val parts = listOf(
        data.overdueTotal.cents to colors.gold,
        data.dueSoonTotal.cents to colors.onInverseCard,
        data.laterTotal.cents to colors.onInverseTrack,
    )
    Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (data.totalOpen.cents == 0L) {
            Box(Modifier.weight(1f).fillMaxHeight().background(colors.onInverseTrack))
        }
        parts.filter { it.first > 0 }.forEach { (cents, color) ->
            Box(Modifier.weight(cents.toFloat()).fillMaxHeight().background(color))
        }
    }
}

/** The three parts of the bar side by side, each with its amount: the legend of the bar. */
@Composable
private fun OpenAmountStats(data: DashboardData, onOpenOverdueCustomers: () -> Unit, onOpenReceivables: () -> Unit) {
    val colors = AppTheme.colors
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HeroStat(
            label = stringResource(R.string.overdue),
            value = data.overdueTotal.format(),
            dotColor = colors.gold,
            caption = if (data.overdue.isEmpty()) stringResource(R.string.dashboard_nothing_overdue)
            else pluralStringResource(R.plurals.installments_count, data.overdue.size, data.overdue.size),
            onClick = onOpenOverdueCustomers,
            modifier = Modifier.weight(1f),
        )
        HeroStat(
            label = stringResource(R.string.bar_in_7_days),
            value = data.dueSoonTotal.format(),
            dotColor = colors.onInverseCard,
            caption = pluralStringResource(R.plurals.installments_count, data.upcoming.size, data.upcoming.size),
            onClick = onOpenReceivables,
            modifier = Modifier.weight(1f),
        )
        HeroStat(
            label = stringResource(R.string.bar_later),
            value = data.laterTotal.format(),
            dotColor = colors.onDarkCardMuted,
            caption = stringResource(R.string.dashboard_later_caption),
            onClick = onOpenReceivables,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ListTitle(title: String) {
    SectionHeader(title)
}

@Composable
private fun InstallmentList(items: List<OpenInstallment>, row: @Composable (OpenInstallment) -> Unit) {
    Panel(contentPadding = PaddingValues(vertical = 4.dp)) {
        items.forEachIndexed { index, item ->
            if (index > 0) RowDivider(Modifier.padding(horizontal = 16.dp))
            row(item)
        }
    }
}

/** "sex, 22/05" */
private fun weekdayAndDate(date: LocalDate): String =
    date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).removeSuffix(".") + ", " + date.formatShort()

/** The bell that opens "Avisos", with an orange dot while a daily reminder is unread. */
@Composable
private fun NoticesButton(unread: Int, onClick: () -> Unit) {
    val description = if (unread > 0) {
        pluralStringResource(R.plurals.notices_unread, unread, unread)
    } else {
        stringResource(R.string.notices_title)
    }
    Box {
        CircleIconButton(AppIcons.Bell, description, onClick)
        if (unread > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 11.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(AppTheme.colors.gold),
            )
        }
    }
}
