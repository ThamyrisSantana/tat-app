package br.vendas.app.ui.common

import java.text.Normalizer

/** True when [text] contains [query], ignoring case and accents ("jose" finds "José"). A blank query matches everything. */
fun matchesSearch(text: String, query: String): Boolean =
    query.isBlank() || text.withoutAccents().contains(query.trim().withoutAccents(), ignoreCase = true)

private fun String.withoutAccents(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
