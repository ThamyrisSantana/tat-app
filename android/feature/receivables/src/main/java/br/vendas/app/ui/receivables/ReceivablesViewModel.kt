package br.vendas.app.ui.receivables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.OpenInstallment
import br.vendas.app.domain.ReceivableMonth
import br.vendas.app.domain.Receivables
import br.vendas.app.domain.Reports
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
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
class ReceivablesViewModel @Inject constructor(
    repository: SalesRepository,
    private val text: AppText,
    private val clock: Clock,
) : ViewModel() {
    val loader = AutoLoader(viewModelScope, repository.changes, text) {
        val snapshot = repository.snapshot()
        val today = clock.today()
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
