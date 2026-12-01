package br.vendas.app.ui.dashboard

import androidx.compose.foundation.background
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.vendas.app.R
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.domain.Money
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.domain.sum
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.formatLong
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.openWhatsApp
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.HeroCard
import br.vendas.app.ui.design.KpiRow
import br.vendas.app.ui.design.KpiTile
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

data class DashboardData(
    val totalOpen: Money,
    val overdueTotal: Money,
    val dueSoonTotal: Money,
    /** Late installments, oldest first. */
    val overdue: List<OpenInstallment>,
    /** Installments due in the next 7 days. */
    val upcoming: List<OpenInstallment>,
    /** WhatsApp number of each customer, to charge from the list. */
    val phones: Map<String, String>,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: SalesRepository,
    settings: SettingsRepository,
) : ViewModel() {
    val settings = settings.settings

    val loader = AutoLoader(viewModelScope, repository.changes) {
        val snapshot = repository.snapshot()
        val today = today()
        val open = snapshot.openInstallmentsDueUntil(LocalDate.MAX)
        val overdue = open.filter { it.installment.isOverdue(today) }
        val upcoming = open.filter { !it.installment.isOverdue(today) && !it.installment.dueDate.isAfter(today.plusDays(7)) }
        DashboardData(
            totalOpen = open.map { it.installment.remaining }.sum(),
            overdueTotal = overdue.map { it.installment.remaining }.sum(),
            dueSoonTotal = upcoming.map { it.installment.remaining }.sum(),
            overdue = overdue,
            upcoming = upcoming,
            phones = snapshot.customers.associate { it.customer.id to it.customer.phone },
        )
    }

    var refreshing by mutableStateOf(false)
        private set

    fun refresh() {
        refreshing = true
        viewModelScope.launch {
            try {
                repository.refresh()
            } catch (e: Exception) {
                // The offline banner already tells the user.
            } finally {
                refreshing = false
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenCustomer: (String) -> Unit,
    onOpenOverdueCustomers: () -> Unit,
    onOpenReceivables: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandLogo(height = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(today().formatLong(), style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted)
                Text(
                    if (settings.name.isBlank()) stringResource(R.string.dashboard_hello) else stringResource(R.string.dashboard_hello_name, settings.name),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize * 1.1f),
                    color = AppTheme.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            }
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
                        ) {
                            OpenAmountBar(data)
                        }
                    }
                    item {
                        KpiRow {
                            KpiTile(
                                label = stringResource(R.string.overdue),
                                value = data.overdueTotal.format(),
                                caption = if (data.overdue.isEmpty()) stringResource(R.string.dashboard_nothing_overdue)
                                else pluralStringResource(R.plurals.overdue_installments_count, data.overdue.size, data.overdue.size),
                                valueColor = if (data.overdue.isEmpty()) null else AppTheme.colors.dangerText,
                                icon = AppIcons.Info,
                                iconTint = AppTheme.colors.dangerText,
                                iconBackground = AppTheme.colors.dangerBg,
                                onClick = onOpenOverdueCustomers,
                                modifier = Modifier.weight(1f),
                            )
                            KpiTile(
                                label = stringResource(R.string.dashboard_due_7_days),
                                value = data.dueSoonTotal.format(),
                                caption = pluralStringResource(R.plurals.installments_count, data.upcoming.size, data.upcoming.size),
                                icon = AppIcons.Calendar,
                                iconBackground = AppTheme.colors.card,
                                containerColor = AppTheme.colors.infoBg,
                                onClick = onOpenReceivables,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (data.overdue.isNotEmpty()) {
                        item { ListTitle(stringResource(R.string.dashboard_overdue_installments), data.overdue.size) }
                        item {
                            InstallmentList(data.overdue) { item ->
                                ListRow(
                                    title = item.customerName,
                                    subtitle = stringResource(
                                        R.string.installment_overdue_line,
                                        item.installment.number,
                                        item.installmentCount,
                                        item.installment.dueDate.formatShort(),
                                        item.installment.remaining.format(),
                                    ),
                                    subtitleColor = AppTheme.colors.dangerText,
                                    leading = { Avatar(item.customerName, tone = Tone.DANGER) },
                                    trailing = {
                                        PrimaryButton(
                                            stringResource(R.string.action_charge),
                                            onClick = {
                                                openWhatsApp(context, data.phones[item.customerId].orEmpty(), chargeMessage(item))
                                            },
                                            dark = true,
                                            compact = true,
                                        )
                                    },
                                    onClick = { onOpenCustomer(item.customerId) },
                                )
                            }
                        }
                    }
                    item { ListTitle(stringResource(R.string.dashboard_due_next_7_days), data.upcoming.size) }
                    item {
                        if (data.upcoming.isEmpty()) {
                            Panel { Text(stringResource(R.string.dashboard_nothing_due), style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.muted) }
                        } else {
                            InstallmentList(data.upcoming) { item ->
                                ListRow(
                                    title = item.customerName,
                                    subtitle = stringResource(R.string.installment_due_line, item.installment.number, item.installmentCount, weekdayAndDate(item.installment.dueDate)) +
                                        if (item.installment.isPartiallyPaid) stringResource(R.string.installment_paid_part, item.installment.paidAmount.format()) else "",
                                    leading = { Avatar(item.customerName) },
                                    trailing = { Text(item.installment.remaining.format(), style = AppTheme.type.amount, color = AppTheme.colors.ink) },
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

/** Splits what is open into late (orange), due in 7 days (white) and later (faint), with a legend. */
@Composable
private fun OpenAmountBar(data: DashboardData) {
    val colors = AppTheme.colors
    val later = data.totalOpen.cents - data.overdueTotal.cents - data.dueSoonTotal.cents
    val parts = listOf(
        Triple(stringResource(R.string.overdue), data.overdueTotal.cents, colors.gold),
        Triple(stringResource(R.string.bar_in_7_days), data.dueSoonTotal.cents, colors.onInverseCard),
        Triple(stringResource(R.string.bar_later), later, colors.onInverseTrack),
    )
    Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        if (data.totalOpen.cents == 0L) {
            Box(Modifier.weight(1f).fillMaxHeight().background(colors.onInverseTrack))
        }
        parts.filter { it.second > 0 }.forEach { (_, cents, color) ->
            Box(Modifier.weight(cents.toFloat()).fillMaxHeight().background(color))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        parts.forEach { (label, _, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (color == colors.onInverseTrack) colors.onInverseMuted else color))
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = colors.onInverseMuted)
            }
        }
    }
}

@Composable
private fun ListTitle(title: String, count: Int) {
    SectionHeader(title, action = { Text("$count", style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted) })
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

/** A friendly reminder of one late installment. The seller reviews it in WhatsApp before sending. */
private fun chargeMessage(item: OpenInstallment): String {
    val firstName = item.customerName.substringBefore(' ')
    return AppText.get(
        R.string.charge_message,
        firstName,
        item.installment.number,
        item.installmentCount,
        item.installment.remaining.format(),
        item.installment.dueDate.formatShort(),
    )
}
