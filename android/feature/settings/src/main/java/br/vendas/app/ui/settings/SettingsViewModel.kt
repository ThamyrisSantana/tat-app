package br.vendas.app.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.PlanRepository
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.data.export.DataExport
import br.vendas.app.data.export.ExportLabels
import br.vendas.app.di.AppConfig
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.reminders.ReminderSettingsRepository
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.friendlyError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val auth: AuthGateway,
    private val reminders: ReminderSettingsRepository,
    private val sales: SalesRepository,
    private val plans: PlanRepository,
    config: AppConfig,
    private val text: AppText,
) : ViewModel() {
    /** True while "Exportar meus dados" builds the file. */
    var exporting by mutableStateOf(false)
        private set
    var exportError by mutableStateOf<String?>(null)
        private set

    /**
     * Writes all of the seller's data as spreadsheets in a .zip in [folder] (emptied first, so only
     * the last export stays on the phone) and hands the file to [onReady] for sharing.
     * Works offline: it uses the copy saved on the phone.
     */
    fun export(folder: File, fileName: String, labels: ExportLabels, onReady: (File) -> Unit) {
        if (exporting) return
        exporting = true
        exportError = null
        viewModelScope.launch {
            try {
                val snapshot = sales.snapshot()
                val file = withContext(Dispatchers.IO) {
                    folder.mkdirs()
                    folder.listFiles()?.forEach { it.delete() }
                    File(folder, fileName).also { file -> file.outputStream().use { DataExport.write(snapshot, labels, it) } }
                }
                onReady(file)
            } catch (e: Exception) {
                exportError = text.friendlyError(e)
            } finally {
                exporting = false
            }
        }
    }

    /** Shown under "Seu plano" once Pro is switched on. */
    val plan = plans.plan

    init {
        // The number of customers changes all the time, and a purchase may have just been confirmed.
        viewModelScope.launch { plans.refresh() }
    }

    /** The app's version, shown under "Sobre". */
    val versionName = config.versionName

    /** The daily charge reminder: on or off, and at what hour. */
    val reminder = reminders.settings

    /** Called once the notification permission is settled: turning on without it would show nothing. */
    fun setReminderEnabled(enabled: Boolean) = reminders.setEnabled(enabled)

    fun changeReminderHour(by: Int) = reminders.setHour(reminder.value.hour + by)

    private val current = repository.settings.value
    var name by mutableStateOf(current.name)
    var phone by mutableStateOf(current.phone.takeIf { it.isNotBlank() }?.let(PhoneNumbers::format).orEmpty())
    var phoneError by mutableStateOf<String?>(null)
        private set
    var saved by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Typing again clears an error as soon as the field holds a valid value, without waiting for Save. */
    fun updatePhone(value: String) {
        phone = value
        if (phoneError != null && (value.isBlank() || PhoneNumbers.normalize(value) != null)) phoneError = null
    }

    fun save() {
        val normalized = if (phone.isBlank()) "" else PhoneNumbers.normalize(phone)
        phoneError = if (normalized == null) text.get(R.string.phone_invalid) else null
        error = if (name.isBlank()) text.get(R.string.shop_name_required) else null
        if (normalized == null || error != null || saving) return
        saving = true
        viewModelScope.launch {
            try {
                repository.save(ShopSettings(name = name, phone = normalized))
                saved = true
            } catch (e: Exception) {
                error = text.friendlyError(e)
            } finally {
                saving = false
            }
        }
    }

    /** "Trocar senha", or "Criar senha" for an account that only signs in with Google. */
    var hasPassword by mutableStateOf(auth.hasPassword)
        private set
    var newPassword by mutableStateOf("")
    var confirmPassword by mutableStateOf("")
    var passwordError by mutableStateOf<String?>(null)
        private set
    var changingPassword by mutableStateOf(false)
        private set

    /** Shown under the row after a change, until the screen closes. */
    var passwordNotice by mutableStateOf<String?>(null)
        private set

    fun resetPasswordForm() {
        newPassword = ""
        confirmPassword = ""
        passwordError = null
    }

    fun changePassword(onDone: () -> Unit) {
        if (changingPassword) return
        passwordError = when {
            newPassword.length < AuthGateway.MIN_PASSWORD_LENGTH ->
                text.get(R.string.password_too_short, AuthGateway.MIN_PASSWORD_LENGTH)
            newPassword != confirmPassword -> text.get(R.string.passwords_differ)
            else -> null
        }
        if (passwordError != null) return
        changingPassword = true
        viewModelScope.launch {
            try {
                auth.changePassword(newPassword)
                passwordNotice = text.get(if (hasPassword) R.string.password_changed else R.string.password_created)
                hasPassword = true
                resetPasswordForm()
                onDone()
            } catch (e: Exception) {
                passwordError = text.friendlyError(e)
            } finally {
                changingPassword = false
            }
        }
    }
}
