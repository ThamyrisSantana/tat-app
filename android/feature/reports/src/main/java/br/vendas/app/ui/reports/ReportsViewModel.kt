package br.vendas.app.ui.reports

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.data.PlanRepository
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.Plan
import br.vendas.app.domain.ProFeature
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.YearMonth
import javax.inject.Inject

/** Whether the screen sums up one month or a whole year. */
enum class ReportPeriod { MONTH, YEAR }

@HiltViewModel
class ReportsViewModel @Inject constructor(
    repository: SalesRepository,
    private val text: AppText,
    private val clock: Clock,
    plans: PlanRepository,
) : ViewModel() {
    val plan = plans.plan

    val loader = AutoLoader(viewModelScope, repository.changes, text) { repository.snapshot() }

    var period by mutableStateOf(ReportPeriod.MONTH)
        private set

    var month by mutableStateOf(YearMonth.from(clock.today()))
        private set

    var year by mutableStateOf(clock.today().year)
        private set

    val currentMonth: YearMonth get() = YearMonth.from(clock.today())

    val canGoForward: Boolean
        get() = if (period == ReportPeriod.MONTH) month < currentMonth else year < currentMonth.year

    /** The Pro feature the period on screen needs and [plan] does not have; null when the report can be shown. */
    fun lockedBy(plan: Plan): ProFeature? {
        val needed = when {
            period == ReportPeriod.YEAR -> ProFeature.YEAR_REPORT
            month < currentMonth.minusMonths(1) -> ProFeature.OLD_MONTHS
            else -> null
        }
        return needed?.takeUnless(plan::allows)
    }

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
