package br.vendas.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.AuthState
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.di.AppConfig
import br.vendas.app.reminders.ReminderInbox
import br.vendas.app.reminders.ReminderSettingsRepository
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.UserMessage
import br.vendas.app.ui.common.UserMessages
import br.vendas.app.ui.common.friendlyError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(
    private val auth: AuthGateway,
    private val repository: SalesRepository,
    private val userMessages: UserMessages,
    private val settings: SettingsRepository,
    private val reminders: ReminderSettingsRepository,
    private val reminderInbox: ReminderInbox,
    config: AppConfig,
    private val text: AppText,
) : ViewModel() {
    val isDemo = config.isDemo
    val authState = auth.state
    val shopStatus = settings.status
    val syncStatus = repository.syncStatus
    val pendingWrites = repository.pendingWrites
    val messages = userMessages.messages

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
    }

    /** Runs the undo here, so it finishes even if the snackbar or the screen that sent it goes away. */
    fun undo(message: UserMessage) {
        val undo = message.undo ?: return
        viewModelScope.launch {
            val result = try {
                undo()
                message.undoneText
            } catch (e: Exception) {
                text.get(R.string.undo_failed, text.friendlyError(e))
            }
            result?.let { userMessages.show(UserMessage(it)) }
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
        }
    }
}
