package br.vendas.app.data

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Shop details shown on receipts and in reminders. */
data class ShopSettings(
    val name: String = "",
    /** WhatsApp number in E.164 format, or empty. */
    val phone: String = "",
) {
    val displayName: String get() = name.ifBlank { "Minha loja" }
}

/** Where the seller's shop lives on the server. */
interface ShopRemote {
    /** The signed-in seller's shop, or null when she has not set it up yet. */
    suspend fun load(): ShopSettings?

    suspend fun save(settings: ShopSettings)
}

enum class ShopStatus {
    /** Checking the server, with nothing saved on the phone yet. */
    LOADING,

    /** The account has no shop yet: ask for its name before anything else. */
    MISSING,
    READY,
}

/**
 * The shop is kept on the server (one per account) and copied to the phone
 * (SharedPreferences), so receipts work offline and the app opens without waiting.
 */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val remote: ShopRemote,
    private val auth: AuthGateway,
) {
    private val preferences = context.getSharedPreferences("shop_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSaved())
    val settings: StateFlow<ShopSettings> = _settings.asStateFlow()

    private val _status = MutableStateFlow(ShopStatus.LOADING)
    val status: StateFlow<ShopStatus> = _status.asStateFlow()

    /** Called once signed in: brings the shop from the server. Never blocks the app when offline. */
    suspend fun refresh() {
        val owner = auth.userId
        val savedOwner = preferences.getString(KEY_OWNER, null)
        // A copy saved for another account is not hers.
        if (savedOwner != null && savedOwner != owner) clearSaved()
        val saved = readSaved()
        _settings.value = saved
        _status.value = if (saved.name.isNotBlank()) ShopStatus.READY else ShopStatus.LOADING

        _status.value = try {
            val shop = remote.load()
            when {
                shop != null -> {
                    keep(shop, owner)
                    ShopStatus.READY
                }
                // Versions before 0.7 kept the shop only on the phone: send it up instead of asking again.
                savedOwner == null && saved.name.isNotBlank() -> {
                    remote.save(saved)
                    keep(saved, owner)
                    ShopStatus.READY
                }
                else -> ShopStatus.MISSING
            }
        } catch (e: Exception) {
            // Offline, or the database is not updated yet: carry on with what the phone has.
            Log.w(TAG, "Could not load the shop", e)
            ShopStatus.READY
        }
    }

    /** Saves on the server first, then on the phone. */
    suspend fun save(settings: ShopSettings) {
        val clean = settings.copy(name = settings.name.trim())
        remote.save(clean)
        keep(clean, auth.userId)
        _status.value = ShopStatus.READY
    }

    /** On sign-out or account deletion: the shop belongs to that account. */
    fun clear() {
        clearSaved()
        _settings.value = ShopSettings()
        _status.value = ShopStatus.LOADING
    }

    private fun keep(settings: ShopSettings, owner: String?) {
        preferences.edit()
            .putString(KEY_NAME, settings.name)
            .putString(KEY_PHONE, settings.phone)
            .putString(KEY_OWNER, owner)
            .apply()
        _settings.value = settings
    }

    private fun readSaved() = ShopSettings(
        name = preferences.getString(KEY_NAME, "").orEmpty(),
        phone = preferences.getString(KEY_PHONE, "").orEmpty(),
    )

    private fun clearSaved() {
        preferences.edit().clear().apply()
    }

    private companion object {
        const val TAG = "Vendas"
        const val KEY_NAME = "name"
        const val KEY_PHONE = "phone"
        const val KEY_OWNER = "owner"
    }
}
