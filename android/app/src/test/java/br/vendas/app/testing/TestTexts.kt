package br.vendas.app.testing

import br.vendas.app.ui.common.AppText

/**
 * Stand-in for the app's translated texts in unit tests: a text is its resource id and arguments,
 * as "text:2131820600[R$ 10,00]". A test compares it with [text] for the same id, so it checks which
 * message the ViewModel chose without depending on the Portuguese or English wording.
 */
object TestTexts : AppText.Source {
    override fun get(id: Int, args: Array<out Any>): String = text(id, *args)

    override fun plural(id: Int, count: Int): String = "plural:$id[$count]"

    fun text(id: Int, vararg args: Any): String = "text:$id" + if (args.isEmpty()) "" else args.joinToString(prefix = "[", postfix = "]")

    fun install() = AppText.useForTests(this)
}
