package io.github.ajmcastro.telemetrydashboard.probe

/** One line of the report. */
data class Finding(val label: String, val value: String)

data class ProbeSection(val title: String, val findings: List<Finding>)

/** What this car allows, in a form that can be published. Everything passes through [redact]. */
class ProbeReport(sections: List<ProbeSection>) {
    val sections: List<ProbeSection> = sections.map { section ->
        section.copy(findings = section.findings.map { it.copy(value = redact(it.value)) })
    }

    companion object {
        private val bluetoothAddress = Regex("""\b([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}\b""")
        private val vin = Regex("""\b[A-HJ-NPR-Za-hj-npr-z0-9]{17}\b""")

        /** Removes Bluetooth addresses and anything as long as a vehicle identification number. */
        fun redact(text: String): String =
            text.replace(bluetoothAddress, "<address>").replace(vin) { match ->
                if (match.value.count(Char::isDigit) >= 5) "<number>" else match.value
            }

        private val adapterName = Regex("obd|elm|vlink|v-link|scan", RegexOption.IGNORE_CASE)

        fun looksLikeAdapter(name: String?): Boolean = name != null && adapterName.containsMatchIn(name)

        /** Names of phones often hold the owner's name, so only names of adapters are shown. */
        fun deviceName(name: String?): String =
            if (looksLikeAdapter(name)) name!!.replace(serialNumber, "") else "Other device"

        /** Many adapters end their name with part of their serial number. */
        private val serialNumber = Regex("""\s+\d{4,}$""")

        /** Android's hidden code for why pairing ended. */
        fun pairingProblem(code: Int): String = when (code) {
            1 -> "not confirmed, or wrong PIN"
            2 -> "the adapter refused"
            3 -> "cancelled or not confirmed in the car"
            4 -> "the adapter didn't answer"
            5 -> "the car was still searching"
            6 -> "nobody confirmed in time"
            7 -> "too many attempts, wait a minute"
            8 -> "the adapter cancelled"
            9 -> "the pairing was removed"
            else -> "no reason given"
        } + " (code $code)"
    }
}
