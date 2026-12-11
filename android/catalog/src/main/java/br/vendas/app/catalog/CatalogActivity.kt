package br.vendas.app.catalog

import android.app.Activity
import android.os.Bundle
import com.airbnb.android.showkase.models.Showkase

/** The launcher icon's activity: opens Showkase's component browser and steps out of the way. */
class CatalogActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Showkase.getBrowserIntent(this))
        finish()
    }
}
