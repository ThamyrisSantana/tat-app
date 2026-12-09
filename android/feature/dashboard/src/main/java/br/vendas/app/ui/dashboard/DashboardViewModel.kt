package br.vendas.app.ui.dashboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.Money
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.domain.sum
import br.vendas.app.domain.today
import br.vendas.app.reminders.ReminderInbox
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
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
class DashboardViewModel internal constructor(
    private val repository: SalesRepository,
    val settings: StateFlow<ShopSettings>,
    inbox: ReminderInbox,
    private val text: AppText,
    private val clock: Clock,
) : ViewModel() {
    /** Takes the shop from SettingsRepository; unit tests pass it directly, without Android's storage. */
    @Inject
    constructor(
        repository: SalesRepository,
        settings: SettingsRepository,
        inbox: ReminderInbox,
        text: AppText,
        clock: Clock,
    ) : this(repository, settings.settings, inbox, text, clock)

    /** Daily reminders not seen in "Avisos" yet: the dot on the bell. */
    val unreadNotices: StateFlow<Int> = inbox.entries
        .map { entries -> entries.count { !it.read } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), inbox.entries.value.count { !it.read })

    val loader = AutoLoader(viewModelScope, repository.changes, text) {
        val snapshot = repository.snapshot()
        val today = clock.today()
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

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
