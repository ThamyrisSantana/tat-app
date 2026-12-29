package br.vendas.app.data

import android.content.Context
import android.util.Log
import br.vendas.app.data.supabase.PlanDto
import br.vendas.app.domain.Plan
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** The free plan keeps no more customers; TAT Pro does. */
class PlanLimitException : Exception("Customer limit of the free plan")

/** Asks the server which plan the signed-in account has. */
interface PlanRemote {
    suspend fun load(): Plan
}

/** The copy of the plan kept on the phone, with the account it belongs to. */
interface PlanStore {
    fun load(): Plan?

    val owner: String?

    fun save(plan: Plan, owner: String)

    fun clear()
}

class PreferencesPlanStore @Inject constructor(@ApplicationContext context: Context) : PlanStore {
    private val preferences = context.getSharedPreferences("plan", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun load(): Plan? {
        val saved = preferences.getString(KEY_PLAN, null) ?: return null
        return try {
            json.decodeFromString(PlanDto.serializer(), saved).toDomain()
        } catch (e: SerializationException) {
            // Written by another version of the app: the next refresh brings it again.
            Log.w(TAG, "Could not read the saved plan", e)
            null
        }
    }

    override val owner: String? get() = preferences.getString(KEY_OWNER, null)

    override fun save(plan: Plan, owner: String) {
        preferences.edit()
            .putString(KEY_PLAN, json.encodeToString(PlanDto.serializer(), PlanDto.from(plan)))
            .putString(KEY_OWNER, owner)
            .apply()
    }

    override fun clear() {
        preferences.edit().clear().apply()
    }

    private companion object {
        const val TAG = "Vendas"
        const val KEY_PLAN = "plan"
        const val KEY_OWNER = "owner"
    }
}

/**
 * The account's plan: decided on the server (current_plan), copied to the phone so it holds
 * offline. Whenever it is not known, nothing is restricted: the limits that matter are the
 * database's, and a seller must never lose a feature to a failed request.
 */
@Singleton
class PlanRepository @Inject constructor(
    private val store: PlanStore,
    private val remote: PlanRemote,
    private val auth: AuthGateway,
    private val clock: Clock,
) {
    private val refreshing = Mutex()
    private var lastRefresh: Instant? = null
    private val _plan = MutableStateFlow(store.load()?.at(clock.instant()) ?: Plan.OPEN)
    val plan: StateFlow<Plan> = _plan.asStateFlow()

    /**
     * Brings the plan from the server, unless it was brought less than [ifOlderThan] ago. Never
     * fails: false means the phone goes on with what it has.
     */
    suspend fun refresh(ifOlderThan: Duration = Duration.ZERO): Boolean = refreshing.withLock {
        val owner = auth.userId
        if (store.owner != owner) forget()
        when {
            owner == null -> false
            isFresh(ifOlderThan) -> true
            else -> download(owner)
        }
    }

    private fun isFresh(age: Duration): Boolean = lastRefresh?.let { Duration.between(it, clock.instant()) < age } ?: false

    private suspend fun download(owner: String): Boolean {
        val fresh = runCatching { remote.load() }.getOrElse { e ->
            if (e is CancellationException) throw e
            // Offline, or the database has no plans yet.
            Log.w(TAG, "Could not load the plan", e)
            null
        }
        // Signed out meanwhile: this plan is nobody's here any more.
        val stillHere = auth.userId == owner
        when {
            fresh == null -> _plan.value = _plan.value.at(clock.instant())
            stillHere -> {
                store.save(fresh, owner)
                _plan.value = fresh
                lastRefresh = clock.instant()
            }
        }
        return fresh != null && stillHere
    }

    /** On sign-out or account deletion: the plan belongs to that account. */
    fun clear() = forget()

    private fun forget() {
        store.clear()
        lastRefresh = null
        _plan.value = Plan.OPEN
    }

    private companion object {
        const val TAG = "Vendas"
    }
}
