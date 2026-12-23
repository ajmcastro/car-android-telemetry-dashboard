package io.github.ajmcastro.telemetrydashboard.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class AskTest {
    private class Scripted(vararg pieces: String) : ObdTransport {
        private val left = ArrayDeque(pieces.toList())
        val sent = mutableListOf<String>()
        override fun open() = Unit
        override fun send(command: AdapterCommand) { sent += command.text }
        override fun close() = Unit
        override fun read(buffer: ByteArray): Int {
            val piece = left.removeFirstOrNull()?.toByteArray() ?: return -1
            piece.copyInto(buffer)
            return piece.size
        }
    }

    private val who = AdapterCommand.parse("ATI")!!

    @Test
    fun `joins an answer that arrives in pieces and drops the echo`() {
        val link = Scripted("ATI\rELM3", "27 v1.4b\r", "\r>")
        assertEquals("ELM327 v1.4b", link.ask(who))
        assertEquals(listOf("ATI"), link.sent)
    }

    @Test
    fun `reports a link that ends halfway`() {
        assertThrows(IOException::class.java) { Scripted("ELM3").ask(who) }
    }

    @Test
    fun `gives up on an answer that never ends`() {
        val noise = Array(100) { "x".repeat(200) }
        assertThrows(IOException::class.java) { Scripted(*noise).ask(who) }
    }
}
