package br.vendas.app.ui.receipt

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.core.ui.R
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.Customer
import br.vendas.app.domain.Purchase
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.formatShort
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
    /** Opened from "Cobrar": the receipt goes to the customer's WhatsApp with what is still open. */
    val charge: Boolean = false,
) : ViewModel() {
    /** Reads the purchase from the route the screen was opened with; unit tests pass the id and shop directly. */
    @Inject
    constructor(
        repository: SalesRepository,
        settings: SettingsRepository,
        savedStateHandle: SavedStateHandle,
        text: AppText,
    ) : this(repository, settings.settings, savedStateHandle.toRoute<ReceiptRoute>(), text)

    private constructor(repository: SalesRepository, settings: StateFlow<ShopSettings>, route: ReceiptRoute, text: AppText) :
        this(repository, settings, route.purchaseId, text, route.charge)

    val loader = AutoLoader(viewModelScope, repository.changes, text) {
        val snapshot = repository.snapshot()
        val purchase = snapshot.purchase(purchaseId)
        ReceiptData(purchase, snapshot.customer(purchase.customerId))
    }

    /** The text that goes with the image: a greeting; when charging, the receipt itself shows what is open. */
    fun caption(data: ReceiptData): String {
        val firstName = data.customer.name.trim().substringBefore(' ')
        val date = data.purchase.purchaseDate.formatShort()
        return text.get(if (charge) R.string.charge_caption else R.string.receipt_caption, firstName, date)
    }
}
