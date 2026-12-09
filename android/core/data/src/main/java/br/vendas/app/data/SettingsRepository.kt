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

/** The copy of the shop kept on the phone, with the account it belongs to. */
interface ShopSettingsStore {
    fun load(): ShopSettings

    /** The account the saved copy belongs to; null when nothing was saved, or it was saved before 0.7. */
    val owner: String?

    fun save(settings: ShopSettings, owner: String?)

    fun clear()
}

class PreferencesShopSettingsStore @Inject constructor(@ApplicationContext context: Context) : ShopSettingsStore {
    private val preferences = context.getSharedPreferences("shop_settings", Context.MODE_PRIVATE)

    override fun load() = ShopSettings(
        name = preferences.getString(KEY_NAME, "").orEmpty(),
        phone = preferences.getString(KEY_PHONE, "").orEmpty(),
    )

    override val owner: String? get() = preferences.getString(KEY_OWNER, null)

    override fun save(settings: ShopSettings, owner: String?) {
        preferences.edit()
            .putString(KEY_NAME, settings.name)
            .putString(KEY_PHONE, settings.phone)
            .putString(KEY_OWNER, owner)
            .apply()
    }

    override fun clear() {
        preferences.edit().clear().apply()
    }

    private companion object {
        const val KEY_NAME = "name"
        const val KEY_PHONE = "phone"
        const val KEY_OWNER = "owner"
    }
}

/**
 * The shop is kept on the server (one per account) and copied to the phone
 * ([ShopSettingsStore]), so receipts work offline and the app opens without waiting.
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val store: ShopSettingsStore,
    private val remote: ShopRemote,
    private val auth: AuthGateway,
) {
    private val _settings = MutableStateFlow(store.load())
    val settings: StateFlow<ShopSettings> = _settings.asStateFlow()

    private val _status = MutableStateFlow(ShopStatus.LOADING)
    val status: StateFlow<ShopStatus> = _status.asStateFlow()

    /** Called once signed in: brings the shop from the server. Never blocks the app when offline. */
    suspend fun refresh() {
        val owner = auth.userId
        val savedOwner = store.owner
        // A copy saved for another account is not hers.
        if (savedOwner != null && savedOwner != owner) store.clear()
        val saved = store.load()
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
        store.clear()
        _settings.value = ShopSettings()
        _status.value = ShopStatus.LOADING
    }

    private fun keep(settings: ShopSettings, owner: String?) {
        store.save(settings, owner)
        _settings.value = settings
    }

    private companion object {
        const val TAG = "Vendas"
    }
}
