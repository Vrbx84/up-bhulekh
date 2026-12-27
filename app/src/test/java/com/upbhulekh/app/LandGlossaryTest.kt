package com.upbhulekh.app

import com.upbhulekh.app.data.LandGlossary
import com.upbhulekh.app.data.LandGlossary.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LandGlossaryTest {

    @Test
    fun containsAllCoreUpRevenueTerms() {
        assertEquals(22, LandGlossary.terms.size)
        assertEquals(4, LandGlossary.search("", Category.SECTION).size)
    }

    @Test
    fun bilingualHindiMatcherSearchFindsExpectedTerms() {
        val varasatHits = LandGlossary.search("varasat")
        assertTrue(varasatHits.any { it.id == "varasat" })

        val mutationHits = LandGlossary.search("dakhil kharij")
        assertTrue(mutationHits.any { it.id == "dakhil_kharij" })

        val sec24Hindi = LandGlossary.search("धारा 24")
        assertTrue(sec24Hindi.any { it.id == "dhara_24" })

        val sec116Roman = LandGlossary.search("dhara 116")
        assertTrue(sec116Roman.any { it.id == "dhara_116" })
    }
}
