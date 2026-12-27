package com.upbhulekh.app

import com.upbhulekh.app.data.HindiMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HindiMatcherTest {

    @Test
    fun devanagariAndRomanCrossMatch() {
        assertTrue(HindiMatcher.matches("asgar ali", "असगर अली"))
        assertTrue(HindiMatcher.matches("असगर अली", "Asgar Ali"))
        assertTrue(HindiMatcher.matches("kansapatti", "कंसा पट्टी"))
        assertTrue(HindiMatcher.matches("patti", "पट्टी"))
        assertTrue(HindiMatcher.matches("प्रतापगढ़", "प्रतापगढ"))
    }

    @Test
    fun matchesCommonHindiAbbreviationsAndAliases() {
        assertTrue(HindiMatcher.matches("mohd ali", "मो० अली"))
        assertTrue(HindiMatcher.matches("mo ali", "मोहम्मद अली"))
        assertTrue(HindiMatcher.matches("abdul", "अब्दुल रऊफ"))
        assertFalse(HindiMatcher.matches("राम", "अब्दुल खालिक"))
    }

    @Test
    fun numericQueryHandlesAsciiAndDevanagariDigits() {
        assertTrue(HindiMatcher.isNumericQuery("551"))
        assertTrue(HindiMatcher.isNumericQuery("523क"))
        assertTrue(HindiMatcher.isNumericQuery("690मि"))
        assertTrue(HindiMatcher.isNumericQuery("५५१"))
        assertFalse(HindiMatcher.isNumericQuery("Asgar Ali"))
    }

    @Test
    fun normalizeRawAndScores() {
        assertEquals("551", HindiMatcher.normalizeRaw("५५१"))
        assertTrue(HindiMatcher.containsDevanagari("खतौनी"))
        assertFalse(HindiMatcher.containsDevanagari("Khatauni"))
        assertEquals(1000, HindiMatcher.matchScore("551", "551"))
        assertTrue(HindiMatcher.matchScore("ram", "राम प्रसाद") > 0)
        assertEquals(0, HindiMatcher.matchScore("zzzzzz", "राम प्रसाद"))
    }

    @Test
    fun consonantSkeletonAlignsVariants() {
        val dev = HindiMatcher.consonantSkeleton("असगर अली")
        val rom = HindiMatcher.consonantSkeleton("Asgar Ali")
        assertEquals(dev, rom)
    }
}
