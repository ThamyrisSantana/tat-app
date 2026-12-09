package br.vendas.app.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import br.vendas.app.core.ui.R

/** The public pages in `site/`, published to GitHub Pages (pt-BR only). */
object LegalPages {
    private const val BASE = "https://thamyrissantana.github.io/tat-app"
    const val TERMS = "$BASE/termos/"
    const val PRIVACY = "$BASE/privacidade/"
}

/** Opens [url] in the browser, or says there is none. */
fun openWebPage(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (ignored: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.browser_missing), Toast.LENGTH_LONG).show()
    }
}
