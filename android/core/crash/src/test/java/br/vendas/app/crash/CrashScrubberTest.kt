package br.vendas.app.crash

import io.sentry.Breadcrumb
import io.sentry.SentryEvent
import io.sentry.protocol.Device
import io.sentry.protocol.Message
import io.sentry.protocol.Request
import io.sentry.protocol.SentryException
import io.sentry.protocol.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashScrubberTest {

    @Test
    fun `phone numbers are removed with or without separators`() {
        assertEquals("phone [number] taken", CrashScrubber.scrubText("phone 5511987654321 taken"))
        assertEquals("call [number]", CrashScrubber.scrubText("call +55 (11) 98765-4321"))
    }

    @Test
    fun `short numbers stay so counts and codes still read`() {
        assertEquals("count must be 2..24, was 30", CrashScrubber.scrubText("count must be 2..24, was 30"))
        assertEquals("HTTP 409", CrashScrubber.scrubText("HTTP 409"))
    }

    @Test
    fun `emails are removed`() {
        assertEquals("no user [email] here", CrashScrubber.scrubText("no user maria.silva+loja@gmail.com here"))
    }

    @Test
    fun `quoted values and postgres key details are removed`() {
        val text = "duplicate key value violates unique constraint \"customers_phone\" " +
            "Key (owner_id, name)=(abc, Maria Souza) already exists, name 'Ana'"
        assertEquals(
            "duplicate key value violates unique constraint \"…\" Key (owner_id, name)=(…) already exists, name '…'",
            CrashScrubber.scrubText(text),
        )
    }

    @Test
    fun `tokens, keys, headers and query strings are removed`() {
        val text = "URL: https://x.supabase.co/rest/v1/customers?name=eq.Maria&phone=eq.5511\n" +
            "Headers: [Authorization=[Bearer abc.def], apikey=[eyJhbGciOi.eyJyb2xlIjoi.c2ln]]\n" +
            "token eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sig key sb_publishable_AbC123 auth Bearer xyz"
        val scrubbed = CrashScrubber.scrubText(text)!!
        assertEquals(
            "URL: https://x.supabase.co/rest/v1/customers?[query]\n" +
                "Headers: [removed]\n" +
                "token [token] key [key] auth Bearer [token]",
            scrubbed,
        )
    }

    @Test
    fun `long text is cut`() {
        val scrubbed = CrashScrubber.scrubText("a".repeat(2_000))!!
        assertEquals(CrashScrubber.MAX_TEXT_LENGTH + 1, scrubbed.length)
        assertTrue(scrubbed.endsWith("…"))
    }

    @Test
    fun `null stays null`() {
        assertNull(CrashScrubber.scrubText(null))
    }

    @Test
    fun `event loses user, request, server name, extras and device name and id`() {
        val event = SentryEvent().apply {
            user = User().apply {
                id = "install-id"
                ipAddress = "{{auto}}"
                email = "a@b.com"
            }
            request = Request().apply { url = "https://x" }
            serverName = "phone"
            setExtra("customer", "Maria")
            contexts.setDevice(
                Device().apply {
                    id = "install-id"
                    name = "Celular da Maria"
                    model = "Moto G"
                },
            )
        }

        val scrubbed = CrashScrubber.scrubEvent(event)

        assertNull(scrubbed.user)
        assertNull(scrubbed.request)
        assertNull(scrubbed.serverName)
        assertTrue(scrubbed.extras.isNullOrEmpty())
        assertNull(scrubbed.contexts.device?.name)
        assertNull(scrubbed.contexts.device?.id)
        assertEquals("Moto G", scrubbed.contexts.device?.model)
    }

    @Test
    fun `exception messages and log messages are scrubbed, types kept`() {
        val event = SentryEvent().apply {
            exceptions = listOf(
                SentryException().apply {
                    type = "IllegalStateException"
                    value = "customer \"Maria\" phone 11987654321"
                },
            )
            message = Message().apply {
                message = "sent to %s"
                formatted = "sent to ana@x.com"
                params = listOf("ana@x.com")
            }
        }

        val scrubbed = CrashScrubber.scrubEvent(event)

        val exception = scrubbed.exceptions!!.single()
        assertEquals("IllegalStateException", exception.type)
        assertEquals("customer \"…\" phone [number]", exception.value)
        assertEquals("sent to [email]", scrubbed.message!!.formatted)
        assertNull(scrubbed.message!!.params)
    }

    @Test
    fun `only screen and app state breadcrumbs are kept`() {
        val lifecycle = Breadcrumb().apply { category = "ui.lifecycle" }
        val click = Breadcrumb().apply { category = "ui.click" }
        val log = Breadcrumb().apply {
            category = "console"
            message = "Maria paid"
        }
        val noCategory = Breadcrumb("typed text")

        assertSame(lifecycle, CrashScrubber.keepBreadcrumb(lifecycle))
        assertNull(CrashScrubber.keepBreadcrumb(click))
        assertNull(CrashScrubber.keepBreadcrumb(log))
        assertNull(CrashScrubber.keepBreadcrumb(noCategory))

        val event = SentryEvent().apply { breadcrumbs = mutableListOf(lifecycle, click, log) }
        val kept = CrashScrubber.scrubEvent(event).breadcrumbs!!
        assertEquals(listOf("ui.lifecycle"), kept.map { it.category })
        assertFalse(kept.any { it.message == "Maria paid" })
    }
}
