package br.vendas.app.catalog

import com.airbnb.android.showkase.annotation.ShowkaseRoot
import com.airbnb.android.showkase.annotation.ShowkaseRootModule

/**
 * Tells Showkase to collect here every @Preview it found in the modules this app depends on
 * (:core:designsystem), and to generate `Showkase.getBrowserIntent`.
 */
@ShowkaseRoot
class CatalogRootModule : ShowkaseRootModule
