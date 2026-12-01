package br.vendas.app.ui.common

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/**
 * Translated texts for code that runs outside the screens (ViewModels, error messages).
 * Screens use stringResource; this reads the same resources through the application, in the
 * language the app is showing.
 */
object AppText {
    private lateinit var context: Context

    fun init(context: Context) {
        this.context = context.applicationContext
    }

    fun get(@StringRes id: Int, vararg args: Any): String = context.getString(id, *args)

    fun plural(@PluralsRes id: Int, count: Int): String = context.resources.getQuantityString(id, count, count)
}
