package br.vendas.app.ui.settings

import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthState
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.data.ShopStatus
import br.vendas.app.testing.FakeAuthGateway
import br.vendas.app.testing.FakeShopRemote
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.MemoryShopSettingsStore
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** First access: the new account names its shop, and the app opens once it is saved. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class ShopSetupViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val remote = FakeShopRemote()
    private val settings = SettingsRepository(MemoryShopSettingsStore(), remote, FakeAuthGateway(AuthState.SIGNED_IN, userId = "seller-1"))
    private val viewModel = ShopSetupViewModel(settings, TestTexts)

    @Test
    fun `saving the name and WhatsApp keeps the shop with the number in international format and opens the app`() = runTest {
        viewModel.updateName("Loja da Ana")
        viewModel.updatePhone("(21) 97777-6666")

        viewModel.save()
        assertTrue(viewModel.busy)
        advanceUntilIdle()

        assertEquals(ShopSettings("Loja da Ana", "+5521977776666"), remote.shop)
        assertEquals(ShopStatus.READY, settings.status.value)
        assertFalse(viewModel.busy)
        assertNull(viewModel.error)
    }

    @Test
    fun `the WhatsApp number is optional`() = runTest {
        viewModel.updateName("Loja da Ana")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(ShopSettings("Loja da Ana", ""), remote.shop)
    }

    @Test
    fun `an empty name and a wrong number show both errors and save nothing`() = runTest {
        viewModel.updateName("   ")
        viewModel.updatePhone("123")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(text(R.string.shop_name_required), viewModel.nameError)
        assertEquals(text(R.string.phone_invalid), viewModel.phoneError)
        assertFalse(viewModel.busy)
        assertEquals(0, remote.saves)
    }

    @Test
    fun `typing a valid value clears its error before saving again`() {
        viewModel.save()
        assertEquals(text(R.string.shop_name_required), viewModel.nameError)

        viewModel.updateName("L")
        assertNull(viewModel.nameError)

        viewModel.updatePhone("9")
        viewModel.save()
        assertEquals(text(R.string.phone_invalid), viewModel.phoneError)
        viewModel.updatePhone("(21) 9777")
        assertEquals(text(R.string.phone_invalid), viewModel.phoneError)
        viewModel.updatePhone("(21) 97777-6666")
        assertNull(viewModel.phoneError)
    }

    @Test
    fun `without internet the error shows and saving again works`() = runTest {
        viewModel.updateName("Loja da Ana")
        remote.failNext = IOException("no route to host")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(text(R.string.error_offline), viewModel.error)
        assertFalse(viewModel.busy)
        assertEquals(ShopStatus.LOADING, settings.status.value)

        viewModel.save()
        advanceUntilIdle()

        assertNull(viewModel.error)
        assertEquals(ShopStatus.READY, settings.status.value)
    }

    @Test
    fun `a second tap while saving sends the shop once`() = runTest {
        viewModel.updateName("Loja da Ana")

        viewModel.save()
        viewModel.save()
        advanceUntilIdle()

        assertEquals(1, remote.saves)
    }
}
