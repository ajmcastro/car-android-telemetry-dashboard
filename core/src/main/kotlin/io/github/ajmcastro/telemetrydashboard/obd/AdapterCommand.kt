package io.github.ajmcastro.telemetrydashboard.obd

/**
 * A command that is safe to send to the adapter.
 *
 * This type is how the app stays read-only towards the car: [ObdTransport] accepts nothing else, and the only way to
 * make one checks it against an allow-list. Clearing codes (mode 04), tests (mode 08) and manufacturer requests can't
 * be expressed.
 */
class AdapterCommand private constructor(val text: String) {
    /** What goes over the wire. */
    val bytes: ByteArray get() = (text + "\r").toByteArray(Charsets.US_ASCII)

    override fun equals(other: Any?) = other is AdapterCommand && other.text == text
    override fun hashCode() = text.hashCode()
    override fun toString() = text

    companion object {
        /** Settings and questions for the adapter itself. None of them reaches the car. */
        private val adapterCommands = setOf(
            "ATZ", // restart the adapter
            "ATI", "STDI", // who are you
            "ATE0", "ATL0", "ATS0", // no echo, line feeds or spaces in answers
            "ATH1", // say which control unit answers
            "ATSP0", // find the car's protocol by itself
            "ATSPA6", "ATSPA7", "ATSPA8", "ATSPA9", // the same, but try the CAN protocol of last time first
            "ATDPN", // which protocol was found
            "ATRV", // voltage at the OBD socket
        )

        /** Standard modes that only read: live data, freeze frame, stored/pending/permanent codes, vehicle info. */
        private val readModes = setOf("01", "02", "03", "07", "09", "0A")

        /** @return null when the command isn't on the allow-list. */
        fun parse(raw: String): AdapterCommand? {
            val text = raw.filter { it != ' ' }.uppercase()
            return if (isAllowed(text)) AdapterCommand(text) else null
        }

        /** Asks for one to six live values in one request (mode 01). */
        fun live(vararg pids: Int): AdapterCommand {
            require(pids.size in 1..6) { "one request holds 1 to 6 values" }
            require(pids.all { it in 0..0xFF }) { "a PID is one byte" }
            return AdapterCommand("01" + pids.joinToString("") { "%02X".format(it) })
        }

        private fun isAllowed(text: String): Boolean {
            if (text in adapterCommands) return true
            // Requests: whole bytes in hexadecimal, a read-only mode first, one CAN frame at most (7 bytes).
            return text.length % 2 == 0 && text.length in 2..14 &&
                text.all { it in '0'..'9' || it in 'A'..'F' } && text.take(2) in readModes
        }
    }
}
