package org.cyphr.app.ui

import org.junit.Assert.*
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun formatFingerprintGridFormats64HexIntoFourRowsOfFourGroups() {
        val fp = "0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF"
        val grid = formatFingerprintGrid(fp)
        val lines = grid.lines()
        assertEquals(4, lines.size)
        assertEquals("0123 4567 89AB CDEF", lines[0])
        assertEquals("0123 4567 89AB CDEF", lines[3])
    }

    @Test
    fun formatLocalTimestampFallsBackOnInvalidInput() {
        assertEquals("", formatLocalTimestamp(""))
        assertEquals("not-a-date", formatLocalTimestamp("not-a-date"))
    }

    @Test
    fun formatLocalTimestampFormatsValidIsoInstant() {
        val formatted = formatLocalTimestamp("2026-12-17T13:15:00Z")
        assertTrue(formatted.isNotBlank())
        assertNotEquals("2026-12-17T13:15:00Z", formatted)
    }
}
