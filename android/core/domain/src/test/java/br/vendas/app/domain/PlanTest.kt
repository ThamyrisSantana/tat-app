package br.vendas.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** What a plan allows, how long a saved copy holds without internet, and when the app speaks about it. */
class PlanTest {
    private val now = Instant.parse("2026-12-08T15:00:00Z")
    private val clock = Clock.fixed(now, SHOP_ZONE)
    private val free = Plan(proEnabled = true, pro = false, customerLimit = 30, customerCount = 12)

    private fun trial(endsIn: Duration) = free.copy(pro = true, source = PlanSource.TRIAL, expiresAt = now + endsIn, customerLimit = null)

    @Test
    fun `with Pro switched off everything is allowed`() {
        assertTrue(ProFeature.entries.all { Plan.OPEN.allows(it) })
        assertTrue(ProFeature.entries.all { free.copy(proEnabled = false).allows(it) })
    }

    @Test
    fun `the free plan allows only what the server lists, and Pro allows everything`() {
        assertFalse(ProFeature.entries.any { free.allows(it) })

        val withRankings = free.copy(features = setOf("rankings"))
        assertTrue(withRankings.allows(ProFeature.RANKINGS))
        assertFalse(withRankings.allows(ProFeature.YEAR_REPORT))

        assertTrue(ProFeature.entries.all { trial(Duration.ofDays(1)).allows(it) })
    }

    @Test
    fun `a saved Pro holds three days past its end and then becomes free`() {
        val plan = trial(Duration.ofDays(1))
        val end = now + Duration.ofDays(1)

        assertEquals(plan, plan.at(end + Plan.OFFLINE_GRACE))

        val over = plan.at(end + Plan.OFFLINE_GRACE + Duration.ofSeconds(1))
        assertFalse(over.pro)
        assertNull(over.source)
        assertNull(over.expiresAt)
    }

    @Test
    fun `a plan with no end, a free one, and one with Pro switched off never change by themselves`() {
        val later = now + Duration.ofDays(400)
        val gift = free.copy(pro = true, source = PlanSource.GIFT)
        assertEquals(gift, gift.at(later))
        assertEquals(free, free.at(later))
        val off = trial(Duration.ofDays(1)).copy(proEnabled = false)
        assertEquals(off, off.at(later))
    }

    @Test
    fun `the trial speaks only in its last three days`() {
        assertNull(trial(Duration.ofDays(4)).notice(clock))
        assertEquals(PlanNotice.TrialEnding(LocalDate.of(2026, 12, 11)), trial(Duration.ofDays(3)).notice(clock))
        assertEquals(PlanNotice.TrialEnding(LocalDate.of(2026, 12, 8)), trial(Duration.ofHours(1)).notice(clock))
        assertNull(trial(Duration.ofDays(-1)).notice(clock))
    }

    @Test
    fun `the trial's last day is the one in Brazil`() {
        // 01:00 UTC on the 10th is still the evening of the 9th.
        val plan = trial(Duration.between(now, Instant.parse("2026-12-10T01:00:00Z")))
        assertEquals(PlanNotice.TrialEnding(LocalDate.of(2026, 12, 9)), plan.notice(clock))
    }

    @Test
    fun `a refused card is told, and a working subscription hides the trial's end`() {
        val plan = trial(Duration.ofDays(1))
        fun paying(status: SubscriptionStatus) = plan.copy(subscription = Subscription(PlanSource.PLAY, status, now + Duration.ofDays(30)))

        assertEquals(PlanNotice.PaymentProblem, paying(SubscriptionStatus.PAYMENT_PROBLEM).notice(clock))
        assertNull(paying(SubscriptionStatus.ACTIVE).notice(clock))
        assertNull(paying(SubscriptionStatus.CANCELED).notice(clock))
    }

    @Test
    fun `nothing is said about a gift, the free plan, or while Pro is switched off`() {
        assertNull(free.notice(clock))
        assertNull(trial(Duration.ofDays(1)).copy(source = PlanSource.GIFT).notice(clock))
        assertNull(trial(Duration.ofDays(1)).copy(proEnabled = false).notice(clock))
    }
}
