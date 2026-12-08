package br.vendas.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import br.vendas.app.reminders.ReminderNotifications
import br.vendas.app.ui.VendasApp
import br.vendas.app.ui.theme.VendasTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** Set by a tap on the daily reminder; the app opens "Avisos" once it is on screen. */
    private var openInbox by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A restored activity already handled the tap that started it.
        if (savedInstanceState == null) readInboxExtra(intent)
        // The app is always light (cream), so the system bars keep dark icons even in dark mode.
        val light = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = light, navigationBarStyle = light)
        setContent {
            VendasTheme {
                VendasApp(openInbox = openInbox, onInboxOpened = { openInbox = false })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readInboxExtra(intent)
    }

    private fun readInboxExtra(intent: Intent?) {
        if (intent?.getBooleanExtra(ReminderNotifications.EXTRA_OPEN_INBOX, false) == true) {
            openInbox = true
            intent.removeExtra(ReminderNotifications.EXTRA_OPEN_INBOX)
        }
    }
}
