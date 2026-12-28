package com.upbhulekh.app

import com.upbhulekh.app.data.GpsLandHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsLandHelperTest {

    @Test
    fun formatsDecimalAndDmsCoordinates() {
        assertEquals("25.897200, 81.945300", GpsLandHelper.formatDecimal(25.8972, 81.9453))
        assertEquals("25°53'49.9\"N", GpsLandHelper.toDms(25.8972, isLatitude = true))
        assertEquals("81°56'43.1\"E", GpsLandHelper.toDms(81.9453, isLatitude = false))
        assertEquals("12°30'00.0\"S", GpsLandHelper.toDms(-12.5, isLatitude = true))
        assertEquals("77°15'00.0\"W", GpsLandHelper.toDms(-77.25, isLatitude = false))
    }

    @Test
    fun mapsAllEightCompassDirectionsInHindi() {
        assertEquals("उत्तर (N)", GpsLandHelper.compassDirectionHi(0f))
        assertEquals("उत्तर (N)", GpsLandHelper.compassDirectionHi(355f))
        assertEquals("उत्तर-पूर्व (NE)", GpsLandHelper.compassDirectionHi(45f))
        assertEquals("पूर्व (E)", GpsLandHelper.compassDirectionHi(90f))
        assertEquals("दक्षिण-पूर्व (SE)", GpsLandHelper.compassDirectionHi(135f))
        assertEquals("दक्षिण (S)", GpsLandHelper.compassDirectionHi(180f))
        assertEquals("दक्षिण-पश्चिम (SW)", GpsLandHelper.compassDirectionHi(225f))
        assertEquals("पश्चिम (W)", GpsLandHelper.compassDirectionHi(270f))
        assertEquals("उत्तर-पश्चिम (NW)", GpsLandHelper.compassDirectionHi(315f))
        assertEquals("पश्चिम (W)", GpsLandHelper.compassDirectionHi(-90f))
    }

    @Test
    fun formatsAccuracyLabelsAndDisclaimer() {
        assertEquals("सटीकता अज्ञात", GpsLandHelper.accuracyLabelHi(0f))
        assertTrue(GpsLandHelper.accuracyLabelHi(4.2f).contains("उत्कृष्ट"))
        assertTrue(GpsLandHelper.accuracyLabelHi(9.5f).contains("अच्छी"))
        assertTrue(GpsLandHelper.accuracyLabelHi(20.0f).contains("सामान्य"))
        assertTrue(GpsLandHelper.accuracyLabelHi(45.0f).contains("कमज़ोर"))
        assertTrue(GpsLandHelper.DISCLAIMER_HI.contains("धारा 24"))
    }
}
