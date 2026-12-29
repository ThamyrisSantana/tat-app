package br.vendas.app.billing

import android.content.Context
import com.revenuecat.purchases.DeviceIdentifierCollectionMode
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.awaitLogIn
import com.revenuecat.purchases.awaitOfferings
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitRestore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Google Play through RevenueCat, which tells the server about each purchase (revenuecat-webhook).
 * RevenueCat knows the account by its id only: no name, e-mail, phone or advertising id is sent.
 * The prices come from RevenueCat's current offering, with one monthly and one yearly package.
 */
class RevenueCatBilling(private val context: Context, private val apiKey: String) : BillingSource {
    override val available = true

    /** The app and the TAT Pro screen may start it at the same time. */
    private val starting = Mutex()

    override suspend fun start(accountId: String): Unit = starting.withLock {
        when {
            !Purchases.isConfigured -> configure(accountId)
            store().appUserID != accountId -> translated { store().awaitLogIn(accountId) }
        }
    }

    private fun configure(accountId: String) {
        // Its messages can carry the account's id.
        Purchases.logLevel = LogLevel.ERROR
        Purchases.configure(
            PurchasesConfiguration.Builder(context, apiKey)
                .appUserID(accountId)
                .deviceIdentifierCollectionMode(DeviceIdentifierCollectionMode.MANUAL_ONLY)
                .adTrackingEnabled(false)
                .build(),
        )
    }

    override suspend fun offers(): List<ProOffer> {
        val offering = translated { store().awaitOfferings().current }
        return BillingPeriod.entries.mapNotNull { period -> offering?.packageFor(period)?.toOffer(period) }
    }

    override suspend fun buy(host: PurchaseHost, offer: ProOffer): PurchaseOutcome {
        val item = translated { store().awaitOfferings().current }?.packageFor(offer.period) ?: throw BillingException(BillingProblem.STORE)
        return try {
            store().awaitPurchase(purchaseOf(host, item))
            PurchaseOutcome.PAID
        } catch (e: PurchasesException) {
            afterRefusal(e)
        }
    }

    /** What a purchase that did not go through means. */
    private suspend fun afterRefusal(e: PurchasesException): PurchaseOutcome = when (e.code) {
        PurchasesErrorCode.PurchaseCancelledError -> PurchaseOutcome.CANCELED
        PurchasesErrorCode.PaymentPendingError -> PurchaseOutcome.WAITING_FOR_PAYMENT
        // Bought before, and the app did not hear of it: claim it for this account.
        PurchasesErrorCode.ProductAlreadyPurchasedError ->
            if (restore()) PurchaseOutcome.PAID else throw BillingException(BillingProblem.OTHER_ACCOUNT, e)
        else -> throw BillingException(problemOf(e.code), e)
    }

    override suspend fun restore(): Boolean = translated { store().awaitRestore().activeSubscriptions.isNotEmpty() }

    private fun store(): Purchases =
        if (Purchases.isConfigured) Purchases.sharedInstance else throw BillingException(BillingProblem.STORE)

    private fun Offering.packageFor(period: BillingPeriod): Package? = when (period) {
        BillingPeriod.MONTHLY -> monthly
        BillingPeriod.YEARLY -> annual
    }

    private fun Package.toOffer(period: BillingPeriod) = ProOffer(
        period = period,
        price = product.price.formatted,
        priceMicros = product.price.amountMicros,
        pricePerMonth = if (period == BillingPeriod.YEARLY) product.formattedPricePerMonth() else null,
    )

    /** Always the plan at the price on screen. The free trial is the server's, so a trial or discount set up in Play is not used. */
    private fun purchaseOf(host: PurchaseHost, item: Package): PurchaseParams {
        val basePlan = item.product.subscriptionOptions?.basePlan
        val builder = if (basePlan != null) PurchaseParams.Builder(host.activity(), basePlan) else PurchaseParams.Builder(host.activity(), item)
        return builder.build()
    }

    private inline fun <T> translated(call: () -> T): T = try {
        call()
    } catch (e: PurchasesException) {
        throw BillingException(problemOf(e.code), e)
    }
}

internal fun problemOf(code: PurchasesErrorCode): BillingProblem = when (code) {
    PurchasesErrorCode.NetworkError -> BillingProblem.OFFLINE
    PurchasesErrorCode.ReceiptAlreadyInUseError -> BillingProblem.OTHER_ACCOUNT
    PurchasesErrorCode.PurchaseNotAllowedError, PurchasesErrorCode.InsufficientPermissionsError -> BillingProblem.NOT_ALLOWED
    else -> BillingProblem.STORE
}
