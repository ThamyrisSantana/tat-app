package br.vendas.app.data.supabase

import br.vendas.app.domain.PlanSource
import br.vendas.app.domain.Subscription
import br.vendas.app.domain.SubscriptionStatus
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** current_plan()'s answer and the rows of entitlements, read and kept on the phone. */
class PlanDtoTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun read(text: String) = json.decodeFromString(PlanDto.serializer(), text)

    @Test
    fun `reads the answer of current_plan, also with a field this version does not know`() {
        val plan = read(
            """{"pro_enabled": true, "pro": true, "source": "trial", "expires_at": "2026-12-20T03:00:00+00:00",
               "features": ["rankings"], "customer_limit": null, "customer_count": 7, "something_new": 1}""",
        ).toDomain()

        assertTrue(plan.proEnabled && plan.pro)
        assertEquals(PlanSource.TRIAL, plan.source)
        assertEquals(Instant.parse("2026-12-20T03:00:00Z"), plan.expiresAt)
        assertEquals(setOf("rankings"), plan.features)
        assertNull(plan.customerLimit)
        assertEquals(7, plan.customerCount)
    }

    @Test
    fun `on the free plan the source that already ended is left out`() {
        val plan = read(
            """{"pro_enabled": true, "pro": false, "source": "trial", "expires_at": "2026-12-01T03:00:00+00:00",
               "features": [], "customer_limit": 30, "customer_count": 12}""",
        ).toDomain()

        assertFalse(plan.pro)
        assertNull(plan.source)
        assertNull(plan.expiresAt)
        assertEquals(30, plan.customerLimit)
    }

    @Test
    fun `the copy on the phone comes back the same, subscription included`() {
        val end = Instant.parse("2027-01-08T15:00:00Z")
        SubscriptionStatus.entries.forEach { status ->
            val plan = read("""{"pro_enabled": true, "pro": true, "source": "play", "expires_at": "$end"}""")
                .toDomain(Subscription(PlanSource.PLAY, status, end))

            val saved = json.encodeToString(PlanDto.serializer(), PlanDto.from(plan))

            assertEquals(plan, read(saved).toDomain())
        }
    }

    @Test
    fun `only a store subscription that still counts is a subscription`() {
        fun row(source: String, status: String) = EntitlementDto(source, status, "2027-01-08T15:00:00Z").toSubscription()

        assertEquals(SubscriptionStatus.ACTIVE, row("play", "active")?.status)
        assertEquals(PlanSource.APP_STORE, row("app_store", "canceled")?.source)
        assertNull(row("trial", "active"))
        assertNull(row("gift", "active"))
        assertNull(row("play", "expired"))
        assertNull(row("a_new_store", "active"))
    }
}
