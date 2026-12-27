package com.upbhulekh.app

import com.upbhulekh.app.data.OcrExtractors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrExtractorsTest {

    @Test
    fun extractsSrnCnrIfscPinKhataAndGataFromHindiEnglishOcr() {
        val sample = """
            ई-डिस्ट्रिक्ट रसीद आवेदन संख्या: 26173001004512
            कोर्ट नोटिस CNR: UPPG010012342024
            बैंक IFSC: SBIN0000157, शाखा प्रतापगढ़ 230001
            खाता संख्या: 00152, गाटा संख्या 551क
            पता: कंसा पट्टी, पट्टी 230135
        """.trimIndent()

        val found = OcrExtractors.extractAll(sample)
        assertEquals(listOf("26173001004512"), found.srns)
        assertEquals(listOf("UPPG010012342024"), found.cnrs)
        assertEquals(listOf("SBIN0000157"), found.ifscs)
        assertEquals(listOf("230001", "230135"), found.pincodes)
        assertEquals(listOf("00152"), found.khataNumbers)
        assertEquals(listOf("551क"), found.gataNumbers)
    }

    @Test
    fun handlesDevanagariDigitsAndIgnoresNoise() {
        val sample = "खसरा सं. ५५१ खाता ००१२८ पिन २३०००१"
        val found = OcrExtractors.extractAll(sample)
        assertEquals(listOf("00128"), found.khataNumbers)
        assertEquals(listOf("551"), found.gataNumbers)
        assertEquals(listOf("230001"), found.pincodes)

        assertTrue(OcrExtractors.extractAll("सामान्य पाठ बिना किसी कोड के").isEmpty)
        assertTrue(OcrExtractors.extractAll("99999 000000 ABCD1234567").isEmpty)
    }
}
