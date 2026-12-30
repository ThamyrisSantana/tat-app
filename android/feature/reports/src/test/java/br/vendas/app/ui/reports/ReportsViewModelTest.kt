package br.vendas.app.ui.reports

import br.vendas.app.domain.Plan
import br.vendas.app.domain.ProFeature
import br.vendas.app.testing.FREE_PLAN
import br.vendas.app.testing.FakeSalesRepository
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.TEST_TODAY
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.fixedClock
import br.vendas.app.testing.planRepository
import br.vendas.app.ui.common.LoadState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.YearMonth

/** The reports screen's period: month or year, going back and forward, never past today. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class ReportsViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val thisMonth = YearMonth.from(TEST_TODAY)
    private val repository = FakeSalesRepository()

    private fun viewModel() = ReportsViewModel(repository, TestTexts, fixedClock(), planRepository())

    @Test
    fun `opens on this month, with the sales loaded`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(ReportPeriod.MONTH, viewModel.period)
        assertEquals(thisMonth, viewModel.month)
        assertEquals(thisMonth, viewModel.currentMonth)
        assertEquals(thisMonth.year, viewModel.year)
        assertFalse(viewModel.canGoForward)
        assertTrue(viewModel.loader.state.value is LoadState.Ready)
    }

    @Test
    fun `goes back a month and forward again, but not past this month`() {
        val viewModel = viewModel()

        viewModel.next()
        assertEquals(thisMonth, viewModel.month)

        viewModel.previous()
        viewModel.previous()
        assertEquals(thisMonth.minusMonths(2), viewModel.month)
        assertTrue(viewModel.canGoForward)

        viewModel.next()
        viewModel.next()
        viewModel.next()
        assertEquals(thisMonth, viewModel.month)
    }

    @Test
    fun `the year view starts on the year of the month being looked at and moves by years`() {
        val viewModel = viewModel()
        viewModel.select(thisMonth.minusMonths(13))

        viewModel.choose(ReportPeriod.YEAR)

        assertEquals(ReportPeriod.YEAR, viewModel.period)
        assertEquals(thisMonth.minusMonths(13).year, viewModel.year)
        assertTrue(viewModel.canGoForward)
        viewModel.next()
        viewModel.next()
        assertEquals(thisMonth.year, viewModel.year)
        assertFalse(viewModel.canGoForward)
        viewModel.previous()
        assertEquals(thisMonth.year - 1, viewModel.year)
    }

    @Test
    fun `a month tapped on the year chart opens its report, unless it is still to come`() {
        val viewModel = viewModel()
        viewModel.choose(ReportPeriod.YEAR)

        viewModel.openMonth(thisMonth.plusMonths(1))
        assertEquals(ReportPeriod.YEAR, viewModel.period)

        viewModel.openMonth(thisMonth.minusMonths(3))
        assertEquals(ReportPeriod.MONTH, viewModel.period)
        assertEquals(thisMonth.minusMonths(3), viewModel.month)
    }

    @Test
    fun `the free plan has this month and the previous one, and Pro has everything`() {
        val viewModel = viewModel()
        assertNull(viewModel.lockedBy(FREE_PLAN))

        viewModel.previous()
        assertNull(viewModel.lockedBy(FREE_PLAN))

        viewModel.previous()
        assertEquals(ProFeature.OLD_MONTHS, viewModel.lockedBy(FREE_PLAN))
        assertNull(viewModel.lockedBy(FREE_PLAN.copy(pro = true)))
        assertNull(viewModel.lockedBy(Plan.OPEN))

        viewModel.choose(ReportPeriod.YEAR)
        assertEquals(ProFeature.YEAR_REPORT, viewModel.lockedBy(FREE_PLAN))
        assertNull(viewModel.lockedBy(Plan.OPEN))
    }
}
