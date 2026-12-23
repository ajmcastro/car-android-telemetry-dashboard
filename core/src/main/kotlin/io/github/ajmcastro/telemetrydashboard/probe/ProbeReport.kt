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
        fun deviceName(name: String?): String = if (looksLikeAdapter(name)) name!! else "Other device"
    }
}
