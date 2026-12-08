package br.vendas.app.ui.products

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.Money
import br.vendas.app.domain.Product
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.friendlyError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A product in the list, and whether any sale (a canceled one too) has it: then it can be turned off but not deleted. */
data class ProductRow(val product: Product, val inSales: Boolean)

@HiltViewModel
class ProductListViewModel @Inject constructor(
    private val repository: SalesRepository,
    private val text: AppText,
) : ViewModel() {
    val loader = AutoLoader(viewModelScope, repository.changes, text) {
        val snapshot = repository.snapshot()
        snapshot.products(includeInactive = true).map { ProductRow(it, inSales = snapshot.productInUse(it.id)) }
    }

    var saving by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** The product open in the dialog, or null when it is closed. */
    var draft by mutableStateOf<ProductDraft?>(null)
        private set

    /** "Novo produto". */
    fun startNew() {
        error = null
        draft = ProductDraft(null, "", "", active = true, inSales = false)
    }

    fun edit(row: ProductRow) {
        val product = row.product
        error = null
        draft = ProductDraft(product.id, product.name, product.price.toInputText(), product.active, row.inSales)
    }

    fun closeDialog() {
        if (!saving) draft = null
    }

    /** "Apagar produto" was tapped: the confirmation is open. */
    var confirmingDelete by mutableStateOf(false)
        private set

    /** Does nothing for a product already in a sale: its delete button is off (ADR 0016). */
    fun askDelete() {
        if (draft?.inSales != false) return
        error = null
        confirmingDelete = true
    }

    fun cancelDelete() {
        if (saving) return
        confirmingDelete = false
        error = null
    }

    /**
     * Deletes the product open in the dialog. A sale made on another phone since the last sync can still put the
     * product in use; then it stays and the reason is shown.
     */
    fun delete() {
        val id = draft?.id ?: return
        saving = true
        error = null
        viewModelScope.launch {
            try {
                repository.deleteProduct(id)
                confirmingDelete = false
                draft = null
            } catch (e: Exception) {
                error = text.friendlyError(e)
            } finally {
                saving = false
            }
        }
    }

    /** Saves the dialog's product and closes it when it worked. */
    fun save(name: String, price: Money, active: Boolean) {
        val id = draft?.id
        saving = true
        error = null
        viewModelScope.launch {
            try {
                if (id == null) repository.createProduct(name, price) else repository.updateProduct(id, name, price, active)
                draft = null
            } catch (e: Exception) {
                error = text.friendlyError(e)
            } finally {
                saving = false
            }
        }
    }
}
