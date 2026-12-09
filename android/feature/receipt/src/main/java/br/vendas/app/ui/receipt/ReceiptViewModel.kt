package br.vendas.app.ui.receipt

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.Customer
import br.vendas.app.domain.Purchase
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.navigation.ReceiptRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

data class ReceiptData(val purchase: Purchase, val customer: Customer)

@HiltViewModel
class ReceiptViewModel internal constructor(
    repository: SalesRepository,
    val settings: StateFlow<ShopSettings>,
    private val purchaseId: String,
    private val text: AppText,
) : ViewModel() {
    /** Reads the purchase from the route the screen was opened with; unit tests pass the id and shop directly. */
    @Inject
    constructor(
        repository: SalesRepository,
        settings: SettingsRepository,
        savedStateHandle: SavedStateHandle,
        text: AppText,
    ) : this(repository, settings.settings, savedStateHandle.toRoute<ReceiptRoute>().purchaseId, text)

    val loader = AutoLoader(viewModelScope, repository.changes, text) {
        val snapshot = repository.snapshot()
        val purchase = snapshot.purchase(purchaseId)
        ReceiptData(purchase, snapshot.customer(purchase.customerId))
    }
}
