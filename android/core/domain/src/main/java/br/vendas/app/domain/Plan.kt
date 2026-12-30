package br.vendas.app.domain

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The features the app asks about, by the name they have in the database's plan_features table. */
enum class ProFeature(val key: String) {
    UNLIMITED_CUSTOMERS("unlimited_customers"),

    /** The Ano view in Relatórios. */
    YEAR_REPORT("year_report"),

    /** Reports of the months before the previous one. */
    OLD_MONTHS("old_months"),

    /** Best sellers and best customers. */
    RANKINGS("rankings"),
}

/** What gives an account Pro. */
enum class PlanSource { TRIAL, PLAY, APP_STORE, GIFT }

enum class SubscriptionStatus {
    /** Renews by itself on [Subscription.paidUntil]. */
    ACTIVE,

    /** Will not renew; Pro lasts until [Subscription.paidUntil]. */
    CANCELED,

    /** The store could not charge the card and is trying again. */
    PAYMENT_PROBLEM,
}

/** A subscription paid through a store that still gives access. */
data class Subscription(val source: PlanSource, val status: SubscriptionStatus, val paidUntil: Instant)

/**
 * The account's plan, as current_plan() answers it. [OPEN] stands for "nothing is restricted":
 * Pro is switched off on the server, or the app does not know the plan yet.
 */
data class Plan(
    /** The server's switch. While it is off, nothing about plans shows in the app. */
    val proEnabled: Boolean,
    val pro: Boolean,
    /** What gives Pro for the longest time; null on the free plan. */
    val source: PlanSource? = null,
    val expiresAt: Instant? = null,
    /** Every feature this account may use, by [ProFeature.key]. */
    val features: Set<String> = emptySet(),
    /** Null when the account has no limit. */
    val customerLimit: Int? = null,
    val customerCount: Int = 0,
    /** Kept apart from [source]: a trial or a gift can last longer than the month already paid. */
    val subscription: Subscription? = null,
) {
    fun allows(feature: ProFeature): Boolean = !proEnabled || pro || feature.key in features

    /**
     * This plan as it stands [now], for a copy saved some time ago. Without internet Pro lasts
     * [OFFLINE_GRACE] past its end, so a renewal the phone could not hear about takes nothing away.
     */
    fun at(now: Instant): Plan {
        val over = expiresAt != null && now > expiresAt + OFFLINE_GRACE
        return if (proEnabled && pro && over) {
            copy(pro = false, source = null, expiresAt = null, subscription = null)
        } else {
            this
        }
    }

    companion object {
        val OFFLINE_GRACE: Duration = Duration.ofDays(3)

        val OPEN = Plan(proEnabled = false, pro = true)
    }
}

/** What the app tells the seller about the plan without being asked. */
sealed interface PlanNotice {
    /** The free trial's last days. */
    data class TrialEnding(val lastDay: LocalDate) : PlanNotice

    data object PaymentProblem : PlanNotice
}

/** From how many days before its end the trial says so. */
private const val TRIAL_NOTICE_DAYS = 3L

/** The date in the shop's time zone, as shown on screen. */
fun Instant.shopDate(): LocalDate = atZone(SHOP_ZONE).toLocalDate()

fun Plan.notice(clock: Clock): PlanNotice? = when {
    !proEnabled -> null
    subscription != null -> PlanNotice.PaymentProblem.takeIf { subscription.status == SubscriptionStatus.PAYMENT_PROBLEM }
    pro && source == PlanSource.TRIAL ->
        expiresAt?.shopDate()
            ?.takeIf { ChronoUnit.DAYS.between(clock.today(), it) in 0..TRIAL_NOTICE_DAYS }
            ?.let { PlanNotice.TrialEnding(it) }
    else -> null
}
