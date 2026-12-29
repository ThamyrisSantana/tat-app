package br.vendas.app.data

import br.vendas.app.domain.Plan
import br.vendas.app.domain.PlanSource
import br.vendas.app.testing.FREE_PLAN
import br.vendas.app.testing.FakeAuthGateway
import br.vendas.app.testing.FakePlanRemote
import br.vendas.app.testing.MemoryPlanStore
import br.vendas.app.testing.fixedClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.time.Duration

/** The plan: decided on the server, copied to the phone for the signed-in account only. */
class PlanRepositoryTest {
    private val clock = fixedClock()
    private val auth = FakeAuthGateway(AuthState.SIGNED_IN, userId = "seller-1")
    private val trial = FREE_PLAN.copy(pro = true, source = PlanSource.TRIAL, expiresAt = clock.instant() + Duration.ofDays(5))

    private fun repository(store: PlanStore = MemoryPlanStore(), remote: PlanRemote = FakePlanRemote(FREE_PLAN)) =
        PlanRepository(store, remote, auth, clock)

    @Test
    fun `nothing is restricted before the first answer from the server`() {
        assertEquals(Plan.OPEN, repository().plan.value)
    }

    @Test
    fun `refresh brings the plan and keeps it for this account`() = runTest {
        val store = MemoryPlanStore()
        val repository = repository(store)

        assertTrue(repository.refresh())

        assertEquals(FREE_PLAN, repository.plan.value)
        assertEquals(FREE_PLAN, store.saved)
        assertEquals("seller-1", store.owner)
    }

    @Test
    fun `without internet the saved plan goes on`() = runTest {
        val remote = FakePlanRemote(FREE_PLAN).apply { failNext = IOException("no route to host") }
        val repository = repository(MemoryPlanStore(trial, owner = "seller-1"), remote)

        assertFalse(repository.refresh())

        assertEquals(trial, repository.plan.value)
    }

    @Test
    fun `a saved Pro that ended long ago opens as the free plan`() {
        val ended = trial.copy(expiresAt = clock.instant() - Duration.ofDays(4))

        assertFalse(repository(MemoryPlanStore(ended, owner = "seller-1")).plan.value.pro)
    }

    @Test
    fun `a plan saved for another account is thrown away, even offline`() = runTest {
        val store = MemoryPlanStore(FREE_PLAN, owner = "seller-2")
        val remote = FakePlanRemote().apply { failNext = IOException("no route to host") }
        val repository = repository(store, remote)

        repository.refresh()

        assertEquals(Plan.OPEN, repository.plan.value)
        assertNull(store.saved)
    }

    @Test
    fun `a fresh plan is asked for again only when no age is accepted`() = runTest {
        val remote = FakePlanRemote(FREE_PLAN)
        val repository = repository(remote = remote)

        repository.refresh(ifOlderThan = Duration.ofHours(1))
        repository.refresh(ifOlderThan = Duration.ofHours(1))
        assertEquals(1, remote.loads)

        repository.refresh()
        assertEquals(2, remote.loads)
    }

    @Test
    fun `an answer that arrives after signing out is not kept`() = runTest {
        val store = MemoryPlanStore()
        val remote = FakePlanRemote(FREE_PLAN).apply { onLoad = { auth.userId = null } }
        val repository = repository(store, remote)

        assertFalse(repository.refresh())

        assertEquals(Plan.OPEN, repository.plan.value)
        assertNull(store.saved)
    }

    @Test
    fun `signed out there is nothing to ask`() = runTest {
        auth.userId = null
        val remote = FakePlanRemote(FREE_PLAN)

        assertFalse(repository(remote = remote).refresh())
        assertEquals(0, remote.loads)
    }

    @Test
    fun `clear leaves nothing of the plan on the phone`() = runTest {
        val store = MemoryPlanStore()
        val repository = repository(store)
        repository.refresh()

        repository.clear()

        assertEquals(Plan.OPEN, repository.plan.value)
        assertNull(store.saved)
        assertNull(store.owner)
    }

    @Test
    fun `leaving the screen is not a failure`() = runTest {
        val remote = FakePlanRemote().apply { failNext = CancellationException("left") }
        try {
            repository(remote = remote).refresh()
            fail("The cancellation was swallowed")
        } catch (e: CancellationException) {
            assertEquals("left", e.message)
        }
    }
}
