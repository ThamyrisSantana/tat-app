package br.vendas.app.ui.products

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.Money
import br.vendas.app.domain.Product
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.friendlyError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProductListViewModel @Inject constructor(private val repository: SalesRepository) : ViewModel() {
    val loader = AutoLoader(viewModelScope, repository.changes) { repository.products(includeInactive = true) }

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
        draft = ProductDraft(null, "", "", active = true)
    }

    fun edit(product: Product) {
        error = null
        draft = ProductDraft(product.id, product.name, product.price.toInputText(), product.active)
    }

    fun closeDialog() {
        if (!saving) draft = null
    }

    /** "Apagar produto" was tapped: the confirmation is open. */
    var confirmingDelete by mutableStateOf(false)
        private set

    fun askDelete() {
        error = null
        confirmingDelete = true
    }

    fun cancelDelete() {
        if (saving) return
        confirmingDelete = false
        error = null
    }

    /** Deletes the product open in the dialog; a product already in a sale stays, with the reason shown. */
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
                error = friendlyError(e)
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
                error = friendlyError(e)
            } finally {
                saving = false
            }
        }
    }
}
