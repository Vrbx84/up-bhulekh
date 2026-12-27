package com.upbhulekh.app

import com.upbhulekh.app.data.OfflineDbHelpers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineDbHelpersTest {

    @Test
    fun sanitizesFts5PrefixQueriesSafely() {
        assertEquals("\"SBI\"* \"Pratapgarh\"* \"230\"*", OfflineDbHelpers.buildFtsPrefixQuery("SBI Pratapgarh-230*"))
        assertEquals("\"Lucknow\"* \"Gomti\"*", OfflineDbHelpers.buildFtsPrefixQuery("Lucknow AND \"Gomti\" OR NOT"))
        assertEquals("", OfflineDbHelpers.buildFtsPrefixQuery("!!! ***"))
    }

    @Test
    fun encodesAndDecodesIfscPaymentBitmask() {
        val mask = OfflineDbHelpers.encodeIfscFlags("1011")
        assertEquals(listOf(true, false, true, true), OfflineDbHelpers.decodeIfscFlags(mask))
        assertEquals(0, OfflineDbHelpers.encodeIfscFlags("0000"))
        assertEquals(15, OfflineDbHelpers.encodeIfscFlags("1111"))
    }

    @Test
    fun parsesIfscAndPincodeTsvRows() {
        val ifsc = OfflineDbHelpers.parseIfscTsvRow(
            "SBIN0000157\tState Bank of India\tPRATAPGARH\tSTATION ROAD\tPRATAPGARH\tPRATAPGARH\tUTTAR PRADESH\t230002002\t+915342220001\t1111"
        )
        assertNotNull(ifsc)
        assertEquals("SBIN0000157", ifsc!!.ifsc)
        assertEquals("State Bank of India", ifsc.bank)
        assertTrue(ifsc.upi && ifsc.imps && ifsc.neft && ifsc.rtgs)
        assertNull(OfflineDbHelpers.parseIfscTsvRow("BAD\tSHORT"))

        val pin = OfflineDbHelpers.parsePincodeTsvRow(
            "230001\tPratapgarh H.O\tNA\tPratapgarh\tUTTAR PRADESH\tPratapgarh\tDelivery"
        )
        assertNotNull(pin)
        assertEquals("230001", pin!!.pincode)
        assertEquals("", pin.block)
        assertEquals("Pratapgarh", pin.district)
        assertNull(OfflineDbHelpers.parsePincodeTsvRow("999\tInvalid\tNA\tX\tY"))
    }
}
