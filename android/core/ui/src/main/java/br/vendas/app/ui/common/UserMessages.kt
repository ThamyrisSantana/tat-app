package br.vendas.app.ui.common

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/** A short message shown at the top of the app, with an X to close it. */
class UserMessage(val text: String)

/**
 * Carries messages from any screen to the snackbar drawn by the app, so a
 * message stays visible even after the screen that sent it is closed.
 */
@Singleton
class UserMessages @Inject constructor() {
    private val _messages = MutableSharedFlow<UserMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UserMessage> = _messages

    fun show(message: UserMessage) {
        _messages.tryEmit(message)
    }
}
