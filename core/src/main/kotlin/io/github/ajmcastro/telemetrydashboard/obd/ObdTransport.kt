package io.github.ajmcastro.telemetrydashboard.obd

import java.io.Closeable
import java.io.IOException

/**
 * The wire to an adapter. Calls block, so they belong on a background thread. [close] may be called from any thread and
 * ends a call that is waiting.
 */
interface ObdTransport : Closeable {
    @Throws(IOException::class)
    fun open()

    @Throws(IOException::class)
    fun send(command: AdapterCommand)

    /** Waits for bytes. @return how many were put in [buffer], or -1 when the link has ended. */
    @Throws(IOException::class)
    fun read(buffer: ByteArray): Int
}

/** Sends one command and collects its answer, which ends with the adapter's `>` prompt. */
@Throws(IOException::class)
fun ObdTransport.ask(command: AdapterCommand): String {
    send(command)
    val answer = StringBuilder()
    val buffer = ByteArray(256)
    while (true) {
        val count = read(buffer)
        if (count < 0) throw IOException("link ended")
        val text = String(buffer, 0, count, Charsets.US_ASCII)
        answer.append(text.substringBefore('>'))
        if ('>' in text) break
        // A healthy answer is far shorter. Something else is talking.
        if (answer.length > MAX_ANSWER) throw IOException("answer without an end")
    }
    return answer.lines().map(String::trim).filter { it.isNotEmpty() && it != command.text }.joinToString(" | ")
}

private const val MAX_ANSWER = 8192
