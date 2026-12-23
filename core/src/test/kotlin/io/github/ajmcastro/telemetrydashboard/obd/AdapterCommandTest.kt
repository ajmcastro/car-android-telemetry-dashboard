package io.github.ajmcastro.telemetrydashboard.obd

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class AdapterCommandTest {
    @Test
    fun `refuses everything that is not a plain read`() {
        val refused = listOf(
            "04", "08", "0400", "10 03", "11 01", "14FFFFFF", "22F190", "2E1234", "27 01", "31 01", "3E 00",
            "ATMA", "ATH0", "ATSPA1", "ATSH7E0", "ATPP 00 ON", "STPX H:7E0,D:04", "STSLU ON,ON", "", "0", "01 0", "01 0G",
            "010C\r04", "010C\n04", "01\uFF10C", "010C0D0B0405110F",
        )
        for (text in refused) assertNull(text, AdapterCommand.parse(text))
    }

    /** Tries every possible one-byte mode: only the six that read get through. */
    @Test
    fun `only six modes exist`() {
        val allowed = (0..255).map { "%02X".format(it) }.filter { AdapterCommand.parse(it + "00") != null }
        assertEquals(listOf("01", "02", "03", "07", "09", "0A"), allowed)
    }

    @Test
    fun `sends exact bytes`() {
        assertArrayEquals("010C\r".toByteArray(), AdapterCommand.parse("01 0c")!!.bytes)
        assertEquals("010C0D49", AdapterCommand.live(0x0C, 0x0D, 0x49).text)
    }

    @Test
    fun `live takes one to six bytes`() {
        assertThrows(IllegalArgumentException::class.java) { AdapterCommand.live() }
        assertThrows(IllegalArgumentException::class.java) { AdapterCommand.live(1, 2, 3, 4, 5, 6, 7) }
        assertThrows(IllegalArgumentException::class.java) { AdapterCommand.live(0x100) }
    }
}
