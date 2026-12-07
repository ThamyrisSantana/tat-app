package br.vendas.app.testing

import br.vendas.app.ui.common.AutoLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Runs a ViewModel's coroutines on one test dispatcher instead of Android's main thread.
 *
 * `viewModelScope` uses Dispatchers.Main, which does not exist in a JVM unit test, and AutoLoader
 * loads on a background thread. Both go to [dispatcher], whose virtual clock `runTest` shares: work
 * queued by the ViewModel runs only when the test lets it (`advanceUntilIdle()`, or while a Turbine
 * `awaitItem()` waits), so each step can be checked in order and no test depends on thread timing.
 * Texts come from [TestTexts], since Android resources are not loaded either.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = StandardTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
        AutoLoader.workDispatcher = dispatcher
        TestTexts.install()
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
        AutoLoader.workDispatcher = Dispatchers.Default
    }
}
