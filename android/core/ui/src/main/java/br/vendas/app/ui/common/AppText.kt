package br.vendas.app.ui.common

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting

/**
 * Translated texts for code that runs outside the screens (ViewModels, error messages).
 * Screens use stringResource; this reads the same resources through the application, in the
 * language the app is showing.
 */
object AppText {
    /** Where the texts come from: the app's resources, or stand-in texts in a unit test. */
    interface Source {
        fun get(@StringRes id: Int, args: Array<out Any>): String

        fun plural(@PluralsRes id: Int, count: Int): String
    }

    private lateinit var source: Source

    fun init(context: Context) {
        val app = context.applicationContext
        source = object : Source {
            override fun get(id: Int, args: Array<out Any>) = app.getString(id, *args)

            override fun plural(id: Int, count: Int) = app.resources.getQuantityString(id, count, count)
        }
    }

    /** Unit tests run without Android resources, so they give their own texts. */
    @VisibleForTesting
    fun useForTests(testSource: Source) {
        source = testSource
    }

    fun get(@StringRes id: Int, vararg args: Any): String = source.get(id, args)

    fun plural(@PluralsRes id: Int, count: Int): String = source.plural(id, count)
}
