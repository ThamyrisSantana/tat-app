package br.vendas.app.ui.common

import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What a screen shows: a spinner, a failure, or its data.
 *
 * [Ready.refreshError] is set when a reload failed after the data was already on screen: the data stays
 * (it is the saved copy, still useful) and a slim bar says the update failed, with a way to try again.
 */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Failed(val message: String, val kind: ErrorKind = ErrorKind.PROBLEM) : LoadState<Nothing>
    data class Ready<T>(val data: T, val refreshError: Failed? = null) : LoadState<T>
}

/** The failure to show for [error]: a friendly message in the app's language and its [ErrorKind]. */
fun failureOf(error: Throwable, text: AppText): LoadState.Failed = LoadState.Failed(text.friendlyError(error), errorKind(error))

/**
 * Runs [load] now and again after every repository change, so a screen that
 * stays in the back stack shows fresh data when the user returns to it.
 *
 * Data already on screen is never thrown away: it stays while reloading, while retrying, and when a reload
 * fails (the failure goes into [LoadState.Ready.refreshError]). Only a record that no longer exists
 * ([ErrorKind.GONE]) replaces it, since showing it would be wrong.
 */
class AutoLoader<T>(
    scope: CoroutineScope,
    changes: Flow<Int>,
    private val text: AppText,
    private val load: suspend () -> T,
) {
    private val retries = MutableStateFlow(0)
    private val _state = MutableStateFlow<LoadState<T>>(LoadState.Loading)
    val state: StateFlow<LoadState<T>> = _state.asStateFlow()

    init {
        scope.launch {
            combine(changes, retries) { change, retry -> change to retry }.collectLatest {
                _state.value = try {
                    LoadState.Ready(withContext(workDispatcher) { load() })
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed(failureOf(e, text))
                }
            }
        }
    }

    private fun failed(failure: LoadState.Failed): LoadState<T> {
        val shown = _state.value
        return if (shown is LoadState.Ready && failure.kind != ErrorKind.GONE) shown.copy(refreshError = failure) else failure
    }

    /** Loads again. A failed screen goes back to the spinner; data on screen stays, without its error bar. */
    fun retry() {
        val shown = _state.value
        _state.value = if (shown is LoadState.Ready) shown.copy(refreshError = null) else LoadState.Loading
        retries.value += 1
    }

    companion object {
        /**
         * Where [load] runs, off the main thread. Unit tests put their test dispatcher here
         * (MainDispatcherRule), so a load runs when the test says, not on another thread.
         */
        @Volatile
        @VisibleForTesting
        var workDispatcher: CoroutineDispatcher = Dispatchers.Default
    }
}
