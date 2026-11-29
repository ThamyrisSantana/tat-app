package br.vendas.app.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.Money
import br.vendas.app.domain.MonthlySales
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.domain.Reports
import br.vendas.app.domain.sum
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.formatCompact
import br.vendas.app.ui.common.formatLong
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.longName
import br.vendas.app.ui.common.plural
import br.vendas.app.ui.common.shortName
import br.vendas.app.ui.design.AmountWithPill
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.Bar
import br.vendas.app.ui.design.BarChart
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.HeroCard
import br.vendas.app.ui.design.KpiRow
import br.vendas.app.ui.design.KpiTile
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.OverdueAlert
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.design.TextLink
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class DashboardData(
    val totalOpen: Money,
    val overdueCustomers: List<CustomerBalance>,
    val overdueTotal: Money,
    val soldThisMonth: Money,
    val salesThisMonth: Int,
    val receivedThisMonth: Money,
    val paymentsThisMonth: Int,
    /** "novembro" */
    val monthName: String,
    /** Customers who still owe something. */
    val customerCount: Int,
    /** Installments not yet fully paid, of any due date. */
    val openInstallments: Int,
    val lastMonths: List<MonthlySales>,
    val upcoming: List<OpenInstallment>,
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
        val month = YearMonth.from(today)
        val balances = snapshot.customerBalances(today)
        val report = Reports.monthReport(snapshot.purchases, snapshot.payments, snapshot.customerNames, month)
        val overdue = balances.filter { it.isOverdue }.sortedByDescending { it.overdueAmount }
        DashboardData(
            totalOpen = balances.map { it.openAmount }.sum(),
            overdueCustomers = overdue,
            overdueTotal = overdue.map { it.overdueAmount }.sum(),
            soldThisMonth = report.total,
            salesThisMonth = report.purchaseCount,
            receivedThisMonth = report.received,
            paymentsThisMonth = snapshot.payments.count { YearMonth.from(it.paidOn) == month },
            monthName = month.longName().substringBefore(" de ").lowercase(),
            customerCount = balances.count { it.openAmount > Money.ZERO },
            openInstallments = snapshot.openInstallmentsDueUntil(LocalDate.MAX).size,
            lastMonths = Reports.salesByMonth(snapshot.purchases, Reports.monthsUpTo(month, 6)),
            upcoming = snapshot.openInstallmentsDueUntil(today.plusDays(7)).filterNot { it.installment.isOverdue(today) },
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

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandLogo()
            Spacer(Modifier.weight(1f))
            CircleIconButton(AppIcons.Settings, "Ajustes", onOpenSettings)
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 18.dp)) {
            Text(
                if (settings.name.isBlank()) "Olá!" else "Olá, ${settings.name}",
                style = AppTheme.type.screenTitle,
                color = AppTheme.colors.inverseCard,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Text(today().formatLong(), style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.muted)
        }
        LoadStateContent(state, onRetry = viewModel.loader::retry) { data ->
            PullToRefreshBox(isRefreshing = viewModel.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    // Room at the bottom for the "Nova venda" button and the navigation bar.
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 190.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (data.overdueCustomers.isNotEmpty()) {
                        item {
                            OverdueAlert(
                                customerCount = data.overdueCustomers.size,
                                total = data.overdueTotal,
                                names = data.overdueCustomers.map { it.name },
                                onClick = onOpenOverdueCustomers,
                            )
                        }
                    }
                    item {
                        val received = data.receivedThisMonth.cents
                        val open = data.totalOpen.cents
                        HeroCard(
                            label = "A receber",
                            amount = data.totalOpen.format(),
                            caption = plural(data.openInstallments, "parcela em aberto", "parcelas em aberto") + " · " +
                                plural(data.customerCount, "cliente", "clientes"),
                            actionLabel = "Ver parcelas",
                            onClick = onOpenReceivables,
                            // Share of this month's money already received.
                            progress = if (received + open == 0L) 0f else received.toFloat() / (received + open),
                            progressCaption = "Recebido em ${data.monthName}: ${data.receivedThisMonth.format()}",
                        )
                    }
                    item {
                        KpiRow {
                            KpiTile(
                                label = "Atrasado",
                                value = data.overdueTotal.format(),
                                caption = if (data.overdueCustomers.isEmpty()) "nenhuma"
                                else plural(data.overdueCustomers.size, "cliente", "clientes"),
                                valueColor = if (data.overdueCustomers.isEmpty()) null else AppTheme.colors.dangerText,
                                onClick = onOpenOverdueCustomers,
                                modifier = Modifier.weight(1f),
                            )
                            KpiTile(
                                label = "Vendas ${data.monthName.take(3)}.",
                                value = data.soldThisMonth.format(),
                                caption = plural(data.salesThisMonth, "venda", "vendas"),
                                onClick = onOpenReports,
                                modifier = Modifier.weight(1f),
                            )
                            KpiTile(
                                label = "Recebido",
                                value = data.receivedThisMonth.format(),
                                caption = plural(data.paymentsThisMonth, "pagamento", "pagamentos"),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item {
                        Panel {
                            SectionHeader("Vendas", action = { TextLink("Últimos 6 meses", onOpenReports) })
                            BarChart(
                                bars = data.lastMonths.mapIndexed { index, month ->
                                    Bar(
                                        label = month.month.shortName(),
                                        value = month.total.cents,
                                        valueLabel = month.total.formatCompact(),
                                        highlighted = index == data.lastMonths.lastIndex,
                                    )
                                },
                                onBarClick = { onOpenReports() },
                                modifier = Modifier.padding(top = 14.dp),
                            )
                        }
                    }
                    item {
                        Panel(contentPadding = PaddingValues(top = 18.dp, bottom = 6.dp)) {
                            SectionHeader(
                                "Próximos vencimentos",
                                subtitle = if (data.upcoming.isEmpty()) "Nada vence nos próximos 7 dias." else "Nos próximos 7 dias",
                                modifier = Modifier.padding(horizontal = 18.dp).padding(bottom = 6.dp),
                            )
                            data.upcoming.forEach { item ->
                                RowDivider(Modifier.padding(horizontal = 18.dp))
                                val installment = item.installment
                                ListRow(
                                    title = item.customerName,
                                    subtitle = "Parcela ${installment.number}/${item.installmentCount}" +
                                        if (installment.isPartiallyPaid) " · pagou ${installment.paidAmount.format()}" else "",
                                    leading = { Avatar(item.customerName) },
                                    trailing = {
                                        AmountWithPill(installment.remaining.format(), installment.dueDate.formatShort(), Tone.WARNING)
                                    },
                                    onClick = { onOpenCustomer(item.customerId) },
                                    modifier = Modifier.padding(horizontal = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
