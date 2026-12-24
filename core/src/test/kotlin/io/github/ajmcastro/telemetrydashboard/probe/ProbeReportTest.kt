package io.github.ajmcastro.telemetrydashboard.probe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProbeReportTest {
    @Test
    fun `removes what identifies a car or an adapter`() {
        assertEquals("at <address>", ProbeReport.redact("at 00:00:00:aa:bb:cc"))
        assertEquals("is <number>.", ProbeReport.redact("is JMZTESTCAR0012345."))
        val report = ProbeReport(listOf(ProbeSection("a", listOf(Finding("b", "00-00-00-11-22-33")))))
        assertEquals("<address>", report.sections.single().findings.single().value)
    }

    @Test
    fun `keeps ordinary text`() {
        for (text in listOf("ELM327 v1.4b", "OBDLink MX+ r3.1.3", "1920 x 1080", "internationalised")) {
            assertEquals(text, ProbeReport.redact(text))
        }
    }

    @Test
    fun `shows names of adapters only`() {
        assertEquals("OBDLink MX+", ProbeReport.deviceName("OBDLink MX+ 12345"))
        assertEquals("ELM327", ProbeReport.deviceName("ELM327"))
        assertEquals("Other device", ProbeReport.deviceName("Somebody's phone"))
        assertTrue(ProbeReport.looksLikeAdapter("OBDII"))
        assertFalse(ProbeReport.looksLikeAdapter(null))
    }
}
