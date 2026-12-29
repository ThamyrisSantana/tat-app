package br.vendas.app.ui.navigation

import kotlinx.serialization.Serializable

// Type-safe destinations: the compiler checks every argument a screen needs.

@Serializable
data object DashboardRoute

/** [overdueOnly] opens the list already filtered to late customers. */
@Serializable
data class CustomersRoute(val overdueOnly: Boolean = false)

@Serializable
data object ReceivablesRoute

@Serializable
data object ReportsRoute

@Serializable
data object ProductsRoute

@Serializable
data object SettingsRoute

/** "TAT Pro": the plan, its prices and the subscription. */
@Serializable
data object ProRoute

/** "Avisos": the daily reminders received on this phone. */
@Serializable
data object NoticesRoute

@Serializable
data class CustomerRoute(val customerId: String)

/** New customer when [customerId] is null, edit otherwise. */
@Serializable
data class CustomerFormRoute(val customerId: String? = null)

/**
 * Without a customer the screen starts by asking who is buying.
 * With [purchaseId] the same screen edits that purchase instead of recording a new one.
 */
@Serializable
data class NewPurchaseRoute(val customerId: String? = null, val purchaseId: String? = null)

@Serializable
data class PurchaseRoute(val purchaseId: String)

@Serializable
data class ReceiptRoute(
    val purchaseId: String,
    /** Opened from "Cobrar": the receipt goes straight to the customer's WhatsApp with what is still open. */
    val charge: Boolean = false,
)
