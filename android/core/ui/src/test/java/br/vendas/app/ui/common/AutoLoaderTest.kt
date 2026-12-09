package br.vendas.app.ui.common

import app.cash.turbine.test
import br.vendas.app.core.ui.R
import br.vendas.app.data.NotFoundException
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/**
 * The loading rules every screen shares: data on screen is kept when a reload fails or is retried,
 * and only a record that no longer exists replaces it.
 */
class AutoLoaderTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val changes = MutableStateFlow(0)
    private var version = 0
    private var failWith: Exception? = null

    private fun load(): String {
        failWith?.let {
            failWith = null
            throw it
        }
        version += 1
        return "data $version"
    }

    private val offline = LoadState.Failed(text(R.string.error_offline), ErrorKind.OFFLINE)

    @Test
    fun `a first load without internet fails, and retry shows the spinner then the data`() = runTest {
        failWith = IOException("no route to host")
        val loader = AutoLoader(backgroundScope, changes, TestTexts, ::load)

        loader.state.test {
            assertEquals(LoadState.Loading, awaitItem())
            assertEquals(offline, awaitItem())

            loader.retry()

            assertEquals(LoadState.Loading, awaitItem())
            assertEquals(LoadState.Ready("data 1"), awaitItem())
        }
    }

    @Test
    fun `a reload that fails keeps the data on screen with the reason`() = runTest {
        val loader = AutoLoader(backgroundScope, changes, TestTexts, ::load)

        loader.state.test {
            assertEquals(LoadState.Loading, awaitItem())
            assertEquals(LoadState.Ready("data 1"), awaitItem())

            failWith = IOException("timeout")
            changes.value += 1

            assertEquals(LoadState.Ready("data 1", refreshError = offline), awaitItem())
        }
    }

    @Test
    fun `retry over data keeps it on screen, without the spinner, and clears the reason`() = runTest {
        val loader = AutoLoader(backgroundScope, changes, TestTexts, ::load)

        loader.state.test {
            assertEquals(LoadState.Loading, awaitItem())
            assertEquals(LoadState.Ready("data 1"), awaitItem())
            failWith = IOException("timeout")
            changes.value += 1
            assertEquals(LoadState.Ready("data 1", refreshError = offline), awaitItem())

            loader.retry()

            assertEquals(LoadState.Ready("data 1"), awaitItem())
            assertEquals(LoadState.Ready("data 2"), awaitItem())
        }
    }

    @Test
    fun `a record that no longer exists replaces the data, without a way to retry`() = runTest {
        val loader = AutoLoader(backgroundScope, changes, TestTexts, ::load)

        loader.state.test {
            assertEquals(LoadState.Loading, awaitItem())
            assertEquals(LoadState.Ready("data 1"), awaitItem())

            failWith = NotFoundException()
            changes.value += 1

            assertEquals(LoadState.Failed(text(R.string.error_not_found), ErrorKind.GONE), awaitItem())
        }
    }
}
