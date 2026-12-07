package br.vendas.app.crash

import io.sentry.Breadcrumb
import io.sentry.SentryEvent

/**
 * Removes personal data from a crash report before it leaves the phone.
 *
 * The seller's customers (names, phone numbers, amounts) must never reach the crash service, so a
 * report keeps only what explains the bug: exception types, stack traces, the app version and the
 * device model. Free text that may carry data (exception messages, log messages) is cleaned by
 * [scrubText], and everything that names a person (user, IP, device name, extras) is dropped.
 */
object CrashScrubber {

    /** Breadcrumbs that only say which screen or app state the phone was in. */
    val ALLOWED_BREADCRUMB_CATEGORIES = setOf(
        "app.lifecycle",
        "ui.lifecycle",
        "device.orientation",
        "device.event",
        "network.event",
    )

    /** Longest message kept, so a long server answer is not sent whole. */
    const val MAX_TEXT_LENGTH = 500

    private val replacements: List<Pair<Regex, String>> = listOf(
        // Request headers in supabase-kt errors carry the session token and the API key.
        Regex("""Headers: .*""") to "Headers: [removed]",
        Regex("""(?i)bearer\s+\S+""") to "Bearer [token]",
        Regex("""eyJ[\w-]+\.[\w-]+\.[\w-]*""") to "[token]",
        Regex("""sb_(publishable|secret)_\S+""") to "[key]",
        Regex("""[\w.+-]+@[\w-]+(\.[\w-]+)+""") to "[email]",
        // Query strings hold the filters of a request (customer ids, phone numbers, names).
        Regex("""(https?://[^\s?]+)\?\S*""") to "$1?[query]",
        // Postgres details such as "Key (owner_id, phone)=(…, 5511…) already exists".
        Regex("""=\([^)]*\)""") to "=(…)",
        Regex(""""[^"]*"""") to """"…"""",
        Regex("'[^']*'") to "'…'",
        // Phone numbers, documents and other long digit runs, with or without separators.
        Regex("""\+?\d[\d ().-]{6,}\d""") to "[number]",
    )

    /** [text] without emails, tokens, quoted values, query strings or long numbers. */
    fun scrubText(text: String?): String? {
        if (text == null) return null
        val cleaned = replacements.fold(text) { current, (pattern, replacement) ->
            pattern.replace(current, replacement)
        }
        return if (cleaned.length > MAX_TEXT_LENGTH) cleaned.take(MAX_TEXT_LENGTH) + "…" else cleaned
    }

    /** The same [event], cleaned: no user, install id, IP, device name, request, extras or personal text. */
    fun scrubEvent(event: SentryEvent): SentryEvent {
        event.user = null
        event.request = null
        event.serverName = null
        event.extras = null
        event.contexts.device?.let { device ->
            device.id = null
            device.name = null
        }
        event.exceptions?.forEach { it.value = scrubText(it.value) }
        event.message?.let { message ->
            message.formatted = scrubText(message.formatted)
            message.message = scrubText(message.message)
            message.params = null
        }
        event.breadcrumbs = event.breadcrumbs?.mapNotNull(::keepBreadcrumb)
        return event
    }

    /** [breadcrumb] when it only records app or screen state; null drops it. */
    fun keepBreadcrumb(breadcrumb: Breadcrumb): Breadcrumb? =
        breadcrumb.takeIf { it.category in ALLOWED_BREADCRUMB_CATEGORIES }
}
