package br.vendas.app.ui.design.catalog

/**
 * The catalog's sections, one per kind of component. They are the `group` of every @Preview in
 * this package, so Android Studio, the :catalog app (Showkase) and the screenshot file names
 * all sort the components the same way.
 */
internal object CatalogGroup {
    const val FOUNDATIONS = "Fundamentos"
    const val BUTTONS = "Botões"
    const val CARDS = "Cartões"
    const val LISTS = "Listas e avisos"
    const val CHOICES = "Escolhas e campos"
    const val CHARTS = "Gráficos"
    const val DIALOGS = "Diálogos"
    const val LAYOUT = "Estrutura da tela"
}

/** Width of every preview: a common phone (Pixel 5 and most mid-range phones are 360-393dp). */
internal const val PREVIEW_WIDTH = 360

/**
 * The 200% text size, the largest Android offers under Accessibility. Every category has a
 * preview at this scale, so a label that wraps badly or a value that gets cut shows up in the
 * catalog and in the screenshot tests.
 */
internal const val LARGE_FONT = 2f
