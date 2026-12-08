package br.vendas.app.ui.purchases

import br.vendas.app.domain.Customer
import br.vendas.app.domain.Money
import br.vendas.app.domain.Product
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** Key of the sale being typed in the screen's `SavedStateHandle`. */
internal const val SAVED_SALE_KEY = "saleBeingTyped"

/**
 * What the seller has typed in the new-sale screen, kept in `SavedStateHandle` so it survives
 * Android killing the app in the background.
 *
 * It is stored as one JSON string: a String always fits in the saved-state Bundle, needs no
 * Parcelable code, and is read back in a plain JVM unit test. Products carry their name and price,
 * so the cart can be shown again before (or without) a new download.
 */
@Serializable
internal data class SavedSale(
    val customer: SavedCustomer? = null,
    val items: List<SavedCartItem> = emptyList(),
    /** ISO date, as `LocalDate.toString()`. */
    val purchaseDate: String,
    val onInstallments: Boolean = false,
    val installmentCount: Int,
    /** ISO date, or null when the first due date follows the purchase date. */
    val customFirstDueDate: String? = null,
    val notes: String = "",
    /** The interest field as typed ("10", "2,5"); empty is no interest. */
    val interestText: String = "",
)

@Serializable
internal data class SavedCustomer(val id: String, val name: String, val phone: String, val notes: String? = null)

@Serializable
internal data class SavedCartItem(
    val productId: String,
    val name: String,
    val priceCents: Long,
    val active: Boolean,
    val quantity: Int,
    val unitPriceCents: Long,
)

private val json = Json { ignoreUnknownKeys = true }

internal fun SavedSale.encode(): String = json.encodeToString(SavedSale.serializer(), this)

/** The saved sale, or null when there is none or it cannot be read (an older format, for example). */
internal fun decodeSavedSale(text: String?): SavedSale? =
    text?.let {
        runCatching {
            json.decodeFromString(SavedSale.serializer(), it).also { sale ->
                sale.purchaseDate()
                sale.customFirstDueDate()
            }
        }.getOrNull()
    }

internal fun Customer.toSaved() = SavedCustomer(id, name, phone, notes)

internal fun SavedCustomer.toCustomer() = Customer(id, name, phone, notes)

internal fun CartItem.toSaved() = SavedCartItem(
    productId = product.id,
    name = product.name,
    priceCents = product.price.cents,
    active = product.active,
    quantity = quantity,
    unitPriceCents = unitPrice.cents,
)

internal fun SavedCartItem.toCartItem() =
    CartItem(Product(productId, name, Money(priceCents), active), quantity, Money(unitPriceCents))

internal fun SavedSale.purchaseDate(): LocalDate = LocalDate.parse(purchaseDate)

internal fun SavedSale.customFirstDueDate(): LocalDate? = customFirstDueDate?.let(LocalDate::parse)
