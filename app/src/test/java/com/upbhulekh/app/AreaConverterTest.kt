package com.upbhulekh.app

import com.upbhulekh.app.data.AreaConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AreaConverterTest {

    @Test
    fun convertsOneHectareAccurately() {
        val r = AreaConverter.convert(1.0)
        assertEquals(10_000.0, r.sqMeters, 1e-6)
        assertEquals(2.47105, r.acres, 1e-6)
        assertEquals(3.95, r.bigha, 1e-6)
        assertEquals(107_639.0, r.sqFeet, 1e-6)
    }

    @Test
    fun convertsFractionalAndZeroValues() {
        val zero = AreaConverter.convert(0.0)
        assertEquals(0.0, zero.sqMeters, 1e-9)
        assertEquals(0.0, zero.acres, 1e-9)

        val part = AreaConverter.convert(0.603)
        assertEquals(6_030.0, part.sqMeters, 1e-4)
        assertEquals(0.603 * 2.47105, part.acres, 1e-6)
        assertEquals(0.603 * 3.95, part.bigha, 1e-6)
    }

    @Test
    fun parseHectareRejectsInvalidAndNegativeInput() {
        assertNotNull(AreaConverter.parseHectare(" 0.25 "))
        assertEquals(0.25, AreaConverter.parseHectare(" 0.25 ")!!, 1e-9)
        assertNull(AreaConverter.parseHectare(""))
        assertNull(AreaConverter.parseHectare("abc"))
        assertNull(AreaConverter.parseHectare("-1.5"))
        assertNull(AreaConverter.parseHectare("NaN"))
        assertNull(AreaConverter.parseHectare("Infinity"))
    }
}
