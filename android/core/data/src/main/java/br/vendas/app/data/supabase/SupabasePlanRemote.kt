package br.vendas.app.data.supabase

import br.vendas.app.data.PlanRemote
import br.vendas.app.domain.Plan
import br.vendas.app.domain.PlanSource
import br.vendas.app.domain.Subscription
import br.vendas.app.domain.SubscriptionStatus
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime

/** What current_plan() answers. Also how the phone keeps its copy, then with [subscription]. */
@Serializable
internal data class PlanDto(
    val pro: Boolean,
    @SerialName("pro_enabled") val proEnabled: Boolean,
    val source: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    val features: List<String> = emptyList(),
    @SerialName("customer_limit") val customerLimit: Int? = null,
    @SerialName("customer_count") val customerCount: Int = 0,
    val subscription: EntitlementDto? = null,
) {
    fun toDomain(subscription: Subscription? = this.subscription?.toSubscription()) = Plan(
        proEnabled = proEnabled,
        pro = pro,
        // current_plan names the last source even after it ended.
        source = if (pro) planSource(source) else null,
        expiresAt = if (pro) expiresAt?.let(::instant) else null,
        features = features.toSet(),
        customerLimit = customerLimit,
        customerCount = customerCount,
        subscription = subscription,
    )

    companion object {
        fun from(plan: Plan) = PlanDto(
            pro = plan.pro,
            proEnabled = plan.proEnabled,
            source = plan.source?.name?.lowercase(),
            expiresAt = plan.expiresAt?.toString(),
            features = plan.features.toList(),
            customerLimit = plan.customerLimit,
            customerCount = plan.customerCount,
            subscription = plan.subscription?.let(EntitlementDto::from),
        )
    }
}

/** A row of public.entitlements. */
@Serializable
internal data class EntitlementDto(
    val source: String,
    val status: String,
    @SerialName("expires_at") val expiresAt: String,
) {
    /** Null for a trial or a gift, and for a subscription that is over. */
    fun toSubscription(): Subscription? {
        val store = planSource(source)?.takeIf { it == PlanSource.PLAY || it == PlanSource.APP_STORE }
        val current = when (status) {
            "active" -> SubscriptionStatus.ACTIVE
            "canceled" -> SubscriptionStatus.CANCELED
            "billing_issue" -> SubscriptionStatus.PAYMENT_PROBLEM
            else -> null
        }
        return if (store != null && current != null) Subscription(store, current, instant(expiresAt)) else null
    }

    companion object {
        fun from(subscription: Subscription) = EntitlementDto(
            source = subscription.source.name.lowercase(),
            status = when (subscription.status) {
                SubscriptionStatus.ACTIVE -> "active"
                SubscriptionStatus.CANCELED -> "canceled"
                SubscriptionStatus.PAYMENT_PROBLEM -> "billing_issue"
            },
            expiresAt = subscription.paidUntil.toString(),
        )
    }
}

/** Null for a source this version of the app does not know. */
private fun planSource(name: String?): PlanSource? = PlanSource.entries.find { it.name.equals(name, ignoreCase = true) }

private fun instant(text: String): Instant = OffsetDateTime.parse(text).toInstant()

/** The plan from current_plan(), with the store subscription from the seller's own entitlements. */
class SupabasePlanRemote(private val client: SupabaseClient, private val clock: Clock) : PlanRemote {
    override suspend fun load(): Plan {
        val plan = client.postgrest.rpc("current_plan").decodeAs<PlanDto>()
        if (!plan.proEnabled) return plan.toDomain()
        // current_plan only names what lasts longest, which may be the trial or a gift.
        val subscription = client.postgrest["entitlements"]
            .select(Columns.list("source", "status", "expires_at"))
            .decodeList<EntitlementDto>()
            .mapNotNull { it.toSubscription() }
            .filter { it.paidUntil > clock.instant() }
            .maxByOrNull { it.paidUntil }
        return plan.toDomain(subscription)
    }
}
