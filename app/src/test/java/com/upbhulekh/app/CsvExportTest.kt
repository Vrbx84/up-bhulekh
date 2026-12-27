package com.upbhulekh.app

import com.upbhulekh.app.ui.CsvExport
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvExportTest {

    @Test
    fun plainAndNullValues() {
        assertEquals("", CsvExport.esc(null))
        assertEquals("", CsvExport.esc("   "))
        assertEquals("कंसा पट्टी", CsvExport.esc("  कंसा पट्टी  "))
    }

    @Test
    fun escapesCommasQuotesAndNewlines() {
        assertEquals("\"पट्टी, प्रतापगढ़\"", CsvExport.esc("पट्टी, प्रतापगढ़"))
        assertEquals("\"खाता \"\"00152\"\"\"", CsvExport.esc("खाता \"00152\""))
        assertEquals("लाइन1 लाइन2", CsvExport.esc("लाइन1\r\nलाइन2"))
        assertEquals("\"a, b\nc\"", CsvExport.esc("a, b\nc"))
    }
}
