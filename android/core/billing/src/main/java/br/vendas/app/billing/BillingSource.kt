package br.vendas.app.billing

import android.app.Activity

enum class BillingPeriod { MONTHLY, YEARLY }

/** One way to subscribe, with prices as the store writes them for this account. */
data class ProOffer(
    val period: BillingPeriod,
    /** "R$ 14,90", for the whole period. */
    val price: String,
    /** The same price in millionths of the currency, to compare offers. */
    val priceMicros: Long,
    /** A yearly offer's price per month ("R$ 9,99"). */
    val pricePerMonth: String? = null,
)

/** How a purchase ended, when nothing went wrong. */
enum class PurchaseOutcome {
    /** Paid. The server gives Pro a moment later, when the store tells it. */
    PAID,

    /** The store waits for the payment (cash, Pix or a slow card). Pro comes when it is confirmed. */
    WAITING_FOR_PAYMENT,

    /** Closed without buying. */
    CANCELED,
}

enum class BillingProblem {
    OFFLINE,

    /** This store account already pays for TAT Pro in another TAT account. */
    OTHER_ACCOUNT,

    /** Google Play is missing or refuses purchases on this phone. */
    NOT_ALLOWED,
    STORE,
}

class BillingException(val problem: BillingProblem, cause: Throwable? = null) : Exception("Billing: $problem", cause)

/** Gives the screen the purchase opens over. Asked only at that moment, so a ViewModel never holds an Activity. */
fun interface PurchaseHost {
    fun activity(): Activity
}

/**
 * The store that sells TAT Pro. It never says who has Pro: after a purchase the store tells the
 * server, and the app reads the plan from there. Failures are [BillingException]s.
 */
interface BillingSource {
    /** False in a build that cannot sell: demo, CI, or no store key. */
    val available: Boolean

    /**
     * Opens the store for this TAT account, by its id only. Also finishes a purchase the app did
     * not see the end of, so it is called at sign-in and not only on the TAT Pro screen.
     */
    suspend fun start(accountId: String)

    suspend fun offers(): List<ProOffer>

    suspend fun buy(host: PurchaseHost, offer: ProOffer): PurchaseOutcome

    /** Looks for a subscription this phone's store account already pays. False when there is none. */
    suspend fun restore(): Boolean
}

/** A build that cannot sell. */
class NoBilling : BillingSource {
    override val available = false

    override suspend fun start(accountId: String) = Unit

    override suspend fun offers(): List<ProOffer> = emptyList()

    override suspend fun buy(host: PurchaseHost, offer: ProOffer): PurchaseOutcome = throw BillingException(BillingProblem.NOT_ALLOWED)

    override suspend fun restore(): Boolean = false
}

private const val MONTHS_IN_A_YEAR = 12
private const val PERCENT = 100

/** How much less a year costs than twelve months, in whole percent; null when it is no cheaper. */
fun yearlySavingPercent(offers: List<ProOffer>): Int? {
    val month = offers.find { it.period == BillingPeriod.MONTHLY }?.priceMicros ?: 0L
    val year = offers.find { it.period == BillingPeriod.YEARLY }?.priceMicros ?: 0L
    val twelveMonths = month * MONTHS_IN_A_YEAR
    return if (year in 1 until twelveMonths) ((twelveMonths - year) * PERCENT / twelveMonths).toInt().takeIf { it > 0 } else null
}
