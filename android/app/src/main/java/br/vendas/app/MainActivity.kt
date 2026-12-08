package br.vendas.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import br.vendas.app.reminders.ReminderNotifications
import br.vendas.app.ui.VendasApp
import br.vendas.app.ui.theme.VendasTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always light (cream), so the system bars keep dark icons even in dark mode.
        val light = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = light, navigationBarStyle = light)
        setContent {
            VendasTheme {
                VendasApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Opening the app counts as reading the daily reminder, so its notification and icon dot go away.
        ReminderNotifications.dismiss(this)
    }
}
