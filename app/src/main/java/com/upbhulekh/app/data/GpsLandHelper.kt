package com.upbhulekh.app.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

data class GpsStampData(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timeMs: Long = 0L,
    val headingDeg: Float? = null
)

/**
 * Pure Android-free GPS formatting, compass direction, accuracy labels,
 * locality extraction, and EXIF rational helpers for GPS Land Camera.
 */
object GpsLandHelper {
    const val DISCLAIMER_HI =
        "नोट: GPS सटीकता ±3–10m होती है। यह फ़ोटो केवल व्यक्तिगत रिकॉर्ड हेतु है; वैध मेड़बंदी/सीमांकन के लिए लेखपाल / धारा 24 ही मान्य है।"

    fun isValidCoordinate(lat: Double, lon: Double): Boolean =
        lat.isFinite() && lon.isFinite() &&
            lat in -90.0..90.0 && lon in -180.0..180.0 &&
            !(lat == 0.0 && lon == 0.0)

    fun normalizeAzimuthDeg(bearingDeg: Float): Float =
        if (!bearingDeg.isFinite()) 0f else ((bearingDeg % 360f) + 360f) % 360f

    fun shouldUpdateHeading(
        currentDeg: Float,
        nextDeg: Float,
        minDeltaDeg: Float = 1.5f
    ): Boolean {
        if (!nextDeg.isFinite()) return false
        if (currentDeg.isNaN() || !currentDeg.isFinite()) return true
        val diff = abs(normalizeAzimuthDeg(nextDeg) - normalizeAzimuthDeg(currentDeg))
        val circularDiff = minOf(diff, 360f - diff)
        return circularDiff >= minDeltaDeg
    }

    fun formatGpsLineHi(fix: GpsStampData): String =
        "GPS: ${formatDecimal(fix.latitude, fix.longitude)}  (${accuracyLabelHi(fix.accuracyMeters)})"

    fun formatDmsLineHi(fix: GpsStampData): String {
        val heading = fix.headingDeg
            ?.takeIf { it.isFinite() && !it.isNaN() }
            ?.let { " • दिशा: ${compassDirectionHi(it)}" }
            .orEmpty()
        return "DMS: ${toDms(fix.latitude, true)} ${toDms(fix.longitude, false)}$heading"
    }

    fun extractLocalitySuggestion(
        subLocality: String?,
        locality: String?,
        subAdminArea: String?,
        addressLine: String?
    ): String? {
        val direct = listOf(subLocality, locality, subAdminArea)
            .firstOrNull { !it.isNullOrBlank() }
            ?.trim()
        if (!direct.isNullOrBlank()) return direct
        val line = addressLine?.trim().orEmpty()
        if (line.isEmpty()) return null
        return line.split(",")
            .map { it.trim() }
            .firstOrNull { part ->
                part.length >= 2 &&
                    !part.matches(Regex("^\\d{6}$")) &&
                    !part.contains("+") &&
                    !part.equals("India", ignoreCase = true) &&
                    !part.equals("भारत", ignoreCase = true) &&
                    !part.equals("Uttar Pradesh", ignoreCase = true) &&
                    !part.equals("उत्तर प्रदेश", ignoreCase = true)
            }
    }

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
        var deg = floor(absVal).toInt()
        val minFull = (absVal - deg) * 60.0
        var min = floor(minFull).toInt()
        var secTenths = kotlin.math.round((minFull - min) * 600.0).toInt()
        if (secTenths >= 600) {
            secTenths = 0
            min += 1
        }
        if (min >= 60) {
            min = 0
            deg += 1
        }
        val sec = secTenths / 10.0
        return String.format(Locale.US, "%d°%02d'%04.1f\"%s", deg, min, sec, hemisphere)
    }

    fun toExifRational(coordinate: Double): String {
        val absVal = abs(coordinate)
        var deg = floor(absVal).toInt()
        val minFull = (absVal - deg) * 60.0
        var min = floor(minFull).toInt()
        var secScaled = kotlin.math.round((minFull - min) * 60.0 * 10000.0).toInt()
        if (secScaled >= 600000) {
            secScaled = 0
            min += 1
        }
        if (min >= 60) {
            min = 0
            deg += 1
        }
        return "$deg/1,$min/1,$secScaled/10000"
    }

    fun compassDirectionHi(bearingDeg: Float): String {
        val norm = normalizeAzimuthDeg(bearingDeg)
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
