package br.vendas.app.data

import br.vendas.app.testing.FakeAuthGateway
import br.vendas.app.testing.FakeShopRemote
import br.vendas.app.testing.MemoryShopSettingsStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The shop: kept on the server, copied to the phone for the signed-in account only. */
class SettingsRepositoryTest {
    private val auth = FakeAuthGateway(AuthState.SIGNED_IN, userId = "seller-1")
    private val ana = ShopSettings("Loja da Ana", "+5521977776666")

    @Test
    fun `opens with the copy saved on the phone, before asking the server`() {
        val repository = SettingsRepository(MemoryShopSettingsStore(ana, owner = "seller-1"), FakeShopRemote(), auth)

        assertEquals(ana, repository.settings.value)
        assertEquals(ShopStatus.LOADING, repository.status.value)
    }

    @Test
    fun `refresh brings the shop from the server and keeps it for this account`() = runTest {
        val store = MemoryShopSettingsStore()
        val repository = SettingsRepository(store, FakeShopRemote(ana), auth)

        repository.refresh()

        assertEquals(ShopStatus.READY, repository.status.value)
        assertEquals(ana, repository.settings.value)
        assertEquals(ana, store.saved)
        assertEquals("seller-1", store.owner)
    }

    @Test
    fun `a copy saved for another account is thrown away and a new account is asked for its shop`() = runTest {
        val store = MemoryShopSettingsStore(ana, owner = "seller-2")
        val repository = SettingsRepository(store, FakeShopRemote(shop = null), auth)

        repository.refresh()

        assertEquals(ShopStatus.MISSING, repository.status.value)
        assertEquals(ShopSettings(), repository.settings.value)
        assertEquals(ShopSettings(), store.saved)
    }

    @Test
    fun `a shop kept only on the phone before 0_7 is sent to the server instead of asked again`() = runTest {
        val remote = FakeShopRemote(shop = null)
        val store = MemoryShopSettingsStore(ana, owner = null)
        val repository = SettingsRepository(store, remote, auth)

        repository.refresh()

        assertEquals(ShopStatus.READY, repository.status.value)
        assertEquals(ana, remote.shop)
        assertEquals("seller-1", store.owner)
    }

    @Test
    fun `save trims the name and keeps it on the server and on the phone`() = runTest {
        val remote = FakeShopRemote()
        val store = MemoryShopSettingsStore()
        val repository = SettingsRepository(store, remote, auth)

        repository.save(ShopSettings("  Loja da Ana  ", "+5521977776666"))

        assertEquals(ana, remote.shop)
        assertEquals(ana, store.saved)
        assertEquals(ana, repository.settings.value)
        assertEquals(ShopStatus.READY, repository.status.value)
    }

    @Test
    fun `clear forgets the shop on the phone`() = runTest {
        val store = MemoryShopSettingsStore(ana, owner = "seller-1")
        val repository = SettingsRepository(store, FakeShopRemote(ana), auth)
        repository.refresh()

        repository.clear()

        assertEquals(ShopSettings(), repository.settings.value)
        assertEquals(ShopStatus.LOADING, repository.status.value)
        assertNull(store.owner)
    }
}
