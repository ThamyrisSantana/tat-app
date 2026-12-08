package br.vendas.app.ui.common

import br.vendas.app.data.DuplicateProductException
import br.vendas.app.data.NotFoundException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.UnknownHostException

/** Which kind of failure a screen shows: no internet, a record that is gone, or any other problem. */
class ErrorKindTest {

    @Test
    fun `a lost connection is offline, also when wrapped in another error`() {
        assertEquals(ErrorKind.OFFLINE, errorKind(UnknownHostException("example")))
        assertEquals(ErrorKind.OFFLINE, errorKind(IllegalStateException("request failed", IOException("reset"))))
    }

    @Test
    fun `a record that does not exist is gone`() {
        assertEquals(ErrorKind.GONE, errorKind(NotFoundException()))
    }

    @Test
    fun `everything else is a problem worth another try`() {
        assertEquals(ErrorKind.PROBLEM, errorKind(DuplicateProductException()))
        assertEquals(ErrorKind.PROBLEM, errorKind(IllegalStateException("HTTP 500")))
    }
}
