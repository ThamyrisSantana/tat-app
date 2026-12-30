package br.vendas.app.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.billing.BillingException
import br.vendas.app.billing.BillingSource
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.AuthState
import br.vendas.app.data.PlanRepository
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopStatus
import br.vendas.app.di.AppConfig
import br.vendas.app.reminders.ReminderInbox
import br.vendas.app.reminders.ReminderSettingsRepository
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.UserMessage
import br.vendas.app.ui.common.UserMessages
import br.vendas.app.ui.common.friendlyError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.Duration
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(
    private val auth: AuthGateway,
    private val repository: SalesRepository,
    private val userMessages: UserMessages,
    private val settings: SettingsRepository,
    private val reminders: ReminderSettingsRepository,
    private val reminderInbox: ReminderInbox,
    private val plans: PlanRepository,
    private val billing: BillingSource,
    config: AppConfig,
    private val text: AppText,
) : ViewModel() {
    val isDemo = config.isDemo
    val authState = auth.state
    val shopStatus = settings.status
    val syncStatus = repository.syncStatus
    val pendingWrites = repository.pendingWrites
    val messages = userMessages.messages
    val plan = plans.plan

    init {
        // Each time someone signs in, bring her shop from the server and put the daily reminder back.
        viewModelScope.launch {
            auth.state.collect {
                if (it == AuthState.SIGNED_IN) {
                    reminders.ensureScheduled()
                    settings.refresh()
                }
            }
        }
        // The free trial starts with the shop, so a new account has no plan before it.
        viewModelScope.launch {
            settings.status.collect { if (it == ShopStatus.READY) refreshPlan() }
        }
    }

    /**
     * Brings the plan from the server when the one here is getting old, and opens the store so it
     * finishes a purchase the app did not see the end of. While Pro is switched off the store is
     * never opened, so nothing reaches it.
     */
    fun refreshPlan() {
        viewModelScope.launch {
            plans.refresh(ifOlderThan = PLAN_AGE)
            val account = auth.userId
            if (account == null || !billing.available || !plan.value.proEnabled) return@launch
            try {
                billing.start(account)
            } catch (e: BillingException) {
                // Offline or no Play on this phone: the TAT Pro screen tries again and says so.
                Log.w(TAG, "Could not open the store", e)
            }
        }
    }

    fun discardPendingWrite(id: String) {
        viewModelScope.launch {
            try {
                repository.discardPendingWrite(id)
            } catch (e: Exception) {
                userMessages.show(UserMessage(text.friendlyError(e)))
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            auth.signOut()
            reminders.stop()
            reminderInbox.clear()
            // The saved copy belongs to the signed-in shop: do not leave it on the phone.
            repository.clearLocalData()
            settings.clear()
            plans.clear()
        }
    }

    /** Runs here, not in the settings screen, which goes away as soon as the account is gone. */
    fun deleteAccount(onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                auth.deleteAccount()
            } catch (e: Exception) {
                onError(text.friendlyError(e))
                return@launch
            }
            reminders.stop()
            reminderInbox.clear()
            repository.clearLocalData()
            settings.clear()
            plans.clear()
        }
    }

    private companion object {
        const val TAG = "Vendas"
        val PLAN_AGE: Duration = Duration.ofHours(1)
    }
}
