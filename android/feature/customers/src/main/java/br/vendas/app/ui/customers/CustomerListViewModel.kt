package br.vendas.app.ui.customers

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.core.ui.R
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.Money
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.navigation.CustomersRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class CustomerFilter(@StringRes val label: Int) {
    ALL(R.string.filter_all),
    OVERDUE(R.string.filter_overdue),
    ON_TIME(R.string.on_time),
    SETTLED(R.string.filter_settled),
    ;

    fun accepts(customer: CustomerBalance): Boolean = when (this) {
        ALL -> true
        OVERDUE -> customer.isOverdue
        ON_TIME -> !customer.isOverdue && customer.openAmount > Money.ZERO
        SETTLED -> customer.openAmount == Money.ZERO
    }
}

@HiltViewModel
class CustomerListViewModel internal constructor(
    private val repository: SalesRepository,
    overdueOnly: Boolean,
    private val text: AppText,
) : ViewModel() {
    /** Reads the filter from the route the screen was opened with; unit tests pass it directly. */
    @Inject
    constructor(
        repository: SalesRepository,
        savedStateHandle: SavedStateHandle,
        text: AppText,
    ) : this(repository, savedStateHandle.toRoute<CustomersRoute>().overdueOnly, text)

    val initialFilter = if (overdueOnly) CustomerFilter.OVERDUE else CustomerFilter.ALL

    val loader = AutoLoader(viewModelScope, repository.changes, text) { repository.customerBalances() }

    var refreshing by mutableStateOf(false)
        private set

    fun refresh() {
        refreshing = true
        viewModelScope.launch {
            try {
                repository.refresh()
            } catch (e: Exception) {
                // The offline banner already tells the user; the list keeps the saved data.
            } finally {
                refreshing = false
            }
        }
    }
}
