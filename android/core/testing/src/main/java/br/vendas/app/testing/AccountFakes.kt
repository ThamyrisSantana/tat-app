package br.vendas.app.testing

import br.vendas.app.data.AuthGateway
import br.vendas.app.data.AuthState
import br.vendas.app.data.ShopRemote
import br.vendas.app.data.ShopSettings
import br.vendas.app.data.ShopSettingsStore
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Accounts in memory, for the sign-in, settings and root ViewModels. Every call is written to
 * [calls] (as "signIn:ana@x.com"); [failNext] makes the next call throw (a wrong password, no
 * internet...), and [onCall] lets a test throw a different error for one call by name.
 */
class FakeAuthGateway(
    initial: AuthState = AuthState.SIGNED_OUT,
    override var userId: String? = null,
    override var hasPassword: Boolean = true,
) : AuthGateway {
    override val state = MutableStateFlow(initial)
    val calls = mutableListOf<String>()
    var failNext: Exception? = null

    /** Runs before a call by its name ("signIn"), after [failNext]: throw from it to fail only that call. */
    var onCall: (String) -> Unit = {}

    var lastPassword: String? = null
        private set

    private fun call(name: String, vararg args: String) {
        calls += (listOf(name) + args).joinToString(":")
        failNext?.let {
            failNext = null
            throw it
        }
        onCall(name)
    }

    private fun signedIn(id: String = userId ?: "seller-1") {
        userId = id
        state.value = AuthState.SIGNED_IN
    }

    override suspend fun signIn(email: String, password: String) {
        call("signIn", email)
        lastPassword = password
        signedIn()
    }

    override suspend fun signOut() {
        call("signOut")
        userId = null
        state.value = AuthState.SIGNED_OUT
    }

    override suspend fun signInWithGoogle(idToken: String, rawNonce: String) {
        call("signInWithGoogle", idToken, rawNonce)
        signedIn()
    }

    override suspend fun signUp(email: String, password: String) {
        call("signUp", email)
        lastPassword = password
    }

    override suspend fun confirmSignUp(email: String, code: String) {
        call("confirmSignUp", email, code)
        signedIn()
    }

    override suspend fun resendSignUpCode(email: String) = call("resendSignUpCode", email)

    override suspend fun sendPasswordReset(email: String) = call("sendPasswordReset", email)

    override suspend fun resetPassword(email: String, code: String, newPassword: String) {
        call("resetPassword", email, code)
        lastPassword = newPassword
        signedIn()
    }

    override suspend fun changePassword(newPassword: String) {
        call("changePassword")
        lastPassword = newPassword
        hasPassword = true
    }

    override suspend fun deleteAccount() {
        call("deleteAccount")
        userId = null
        state.value = AuthState.SIGNED_OUT
    }
}

/** The shop on the "server", in memory. [failNext] makes the next load or save throw. */
class FakeShopRemote(var shop: ShopSettings? = null) : ShopRemote {
    var failNext: Exception? = null
    var saves = 0
        private set

    private fun fail() {
        failNext?.let {
            failNext = null
            throw it
        }
    }

    override suspend fun load(): ShopSettings? {
        fail()
        return shop
    }

    override suspend fun save(settings: ShopSettings) {
        fail()
        saves++
        shop = settings
    }
}

/** The phone's copy of the shop, in memory instead of SharedPreferences. */
class MemoryShopSettingsStore(
    var saved: ShopSettings = ShopSettings(),
    override var owner: String? = null,
) : ShopSettingsStore {
    override fun load() = saved

    override fun save(settings: ShopSettings, owner: String?) {
        saved = settings
        this.owner = owner
    }

    override fun clear() {
        saved = ShopSettings()
        owner = null
    }
}
