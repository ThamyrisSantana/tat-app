package br.vendas.app.ui.common

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import br.vendas.app.domain.SHOP_CLOCK
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject

/**
 * Translated texts for code that runs outside the screens (ViewModels, error messages).
 * Screens use stringResource; ViewModels get this injected, so a unit test can pass stand-in
 * texts (TestTexts) without Android resources.
 */
interface AppText {
    fun get(@StringRes id: Int, vararg args: Any): String

    fun plural(@PluralsRes id: Int, count: Int): String
}

/** [AppText] read from the app's resources, in the language the app is showing. */
class ResourceText @Inject constructor(@ApplicationContext private val context: Context) : AppText {
    override fun get(id: Int, vararg args: Any): String = context.getString(id, *args)

    override fun plural(id: Int, count: Int): String = context.resources.getQuantityString(id, count, count)
}

/** [AppText] for a composable that builds a text outside stringResource, such as a message to share. */
@Composable
fun rememberAppText(): AppText {
    val context = LocalContext.current
    return remember(context) { ResourceText(context) }
}

/**
 * The clock the screens read "today" from. MainActivity provides the injected one, so UI tests can
 * fix the day; previews use the real clock.
 */
val LocalClock = staticCompositionLocalOf { SHOP_CLOCK }

/** Today's date for a composable, from [LocalClock]. */
@Composable
@ReadOnlyComposable
fun today(): LocalDate = LocalDate.now(LocalClock.current)
