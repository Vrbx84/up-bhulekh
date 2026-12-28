package com.upbhulekh.app.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/**
 * Pure Android-free GPS formatting, compass direction, accuracy labels,
 * and EXIF rational helpers for GPS Land Camera.
 */
object GpsLandHelper {
    const val DISCLAIMER_HI =
        "नोट: GPS सटीकता ±3–10m होती है। यह फ़ोटो केवल व्यक्तिगत रिकॉर्ड हेतु है; वैध मेड़बंदी/सीमांकन के लिए लेखपाल / धारा 24 ही मान्य है।"

    fun formatDecimal(lat: Double, lon: Double): String =
        String.format(Locale.US, "%.6f, %.6f", lat, lon)

    fun toDms(value: Double, isLatitude: Boolean): String {
        val hemisphere = when {
            isLatitude && value >= 0 -> "N"
            isLatitude -> "S"
            value >= 0 -> "E"
            else -> "W"
        }
        val absVal = abs(value)
        val deg = floor(absVal).toInt()
        val minFull = (absVal - deg) * 60.0
        val min = floor(minFull).toInt()
        val sec = (minFull - min) * 60.0
        return String.format(Locale.US, "%d°%02d'%04.1f\"%s", deg, min, sec, hemisphere)
    }

    fun toExifRational(coordinate: Double): String {
        val absVal = abs(coordinate)
        val deg = floor(absVal).toInt()
        val minFull = (absVal - deg) * 60.0
        val min = floor(minFull).toInt()
        val secScaled = ((minFull - min) * 60.0 * 10000.0).toInt()
        return "$deg/1,$min/1,$secScaled/10000"
    }

    fun compassDirectionHi(bearingDeg: Float): String {
        val norm = ((bearingDeg % 360f) + 360f) % 360f
        return when {
            norm < 22.5f || norm >= 337.5f -> "उत्तर (N)"
            norm < 67.5f -> "उत्तर-पूर्व (NE)"
            norm < 112.5f -> "पूर्व (E)"
            norm < 157.5f -> "दक्षिण-पूर्व (SE)"
            norm < 202.5f -> "दक्षिण (S)"
            norm < 247.5f -> "दक्षिण-पश्चिम (SW)"
            norm < 292.5f -> "पश्चिम (W)"
            else -> "उत्तर-पश्चिम (NW)"
        }
    }

    fun accuracyLabelHi(accuracyMeters: Float): String {
        if (accuracyMeters <= 0f) return "सटीकता अज्ञात"
        val rounded = String.format(Locale.US, "±%.1fm", accuracyMeters)
        val tier = when {
            accuracyMeters <= 5f -> "उत्कृष्ट"
            accuracyMeters <= 12f -> "अच्छी"
            accuracyMeters <= 30f -> "सामान्य"
            else -> "कमज़ोर"
        }
        return "$rounded ($tier)"
    }
}
