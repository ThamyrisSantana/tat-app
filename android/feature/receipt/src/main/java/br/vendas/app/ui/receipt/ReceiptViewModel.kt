package br.vendas.app.ui.receipt

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.domain.Customer
import br.vendas.app.domain.Purchase
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.navigation.ReceiptRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

data class ReceiptData(val purchase: Purchase, val customer: Customer)

@HiltViewModel
class ReceiptViewModel @Inject constructor(
    repository: SalesRepository,
    settings: SettingsRepository,
    savedStateHandle: SavedStateHandle,
    private val text: AppText,
) : ViewModel() {
    private val purchaseId = savedStateHandle.toRoute<ReceiptRoute>().purchaseId
    val settings = settings.settings

    val loader = AutoLoader(viewModelScope, repository.changes, text) {
        val snapshot = repository.snapshot()
        val purchase = snapshot.purchase(purchaseId)
        ReceiptData(purchase, snapshot.customer(purchase.customerId))
    }
}
