package com.upbhulekh.app.ui

import androidx.compose.runtime.saveable.Saver
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.Village
import org.json.JSONArray
import org.json.JSONObject

const val DISCLAIMER =
    "नोट: यह उद्धरण खतौनी की अप्रमाणित प्रति है, केवल जानकारी हेतु। " +
        "न्यायालय/बैंक/सरकारी कार्य हेतु प्रमाणित प्रति ही मान्य है। डेटा स्रोत: upbhulekh.gov.in"

data class Preset(
    val district: District,
    val tehsil: Tehsil,
    val village: Village
)

sealed class Screen {
    object Home : Screen()
    data class Khatauni(
        val preset: Preset? = null,
        val khasraMode: Boolean = false,
        val initialDistrict: District? = null
    ) : Screen()
    data class Web(val title: String, val url: String, val jsAfterLoad: String? = null) : Screen()
    object Tools : Screen()
    object SavedPdfs : Screen()
    data class Officers(val initialDistrict: District? = null) : Screen()
    object EdistrictStatus : Screen()
    object Varasat : Screen()
    object Jansunwai : Screen()
    object CircleRate : Screen()
    object MandiRate : Screen()
    data class Weather(val initialDistrictEnglish: String? = null) : Screen()
    data class PostalPin(val initialQuery: String = "") : Screen()
    data class Ifsc(val initialQuery: String = "") : Screen()
    object UpPolice : Screen()
    object Ecourts : Screen()
    object Ncert : Screen()
    object StampDuty : Screen()
    object Glossary : Screen()
    object DistrictMap : Screen()
    object OcrScanner : Screen()
    object GpsLandCamera : Screen()
    data class Registry(val district: District? = null) : Screen()
    data class Vaad(
        val mode: Int,
        val gata: String? = null,
        val partyName: String? = null,
        val districtName: String? = null,
        val tehsilName: String? = null,
        val parganaName: String? = null,
        val villageName: String? = null
    ) : Screen()
    data class Naksha(
        val districtName: String? = null,
        val tehsilName: String? = null,
        val villageName: String? = null,
        val gata: String? = null
    ) : Screen()
    object Monitor : Screen()
    object Settings : Screen()
    data class PdfViewer(val title: String, val uriString: String) : Screen()
}

/**
 * Pure JSON serializer for the navigation back stack so rotation and
 * process death preserve the exact screen history without requiring
 * parcelize plugins or navigation-compose.
 */
object ScreenStackSerializer {
    private fun encodeDistrict(d: District): JSONObject =
        JSONObject().put("c", d.code).put("h", d.hindi).put("e", d.english)

    private fun decodeDistrict(o: JSONObject?): District? {
        o ?: return null
        val code = o.optString("c")
        if (code.isEmpty()) return null
        return District(code, o.optString("h"), o.optString("e"))
    }

    private fun encodeTehsil(t: Tehsil): JSONObject =
        JSONObject().put("c", t.code).put("h", t.hindi).put("e", t.english)

    private fun decodeTehsil(o: JSONObject?): Tehsil? {
        o ?: return null
        val code = o.optString("c")
        if (code.isEmpty()) return null
        return Tehsil(code, o.optString("h"), o.optString("e"))
    }

    private fun encodeVillage(v: Village): JSONObject =
        JSONObject().put("c", v.code).put("h", v.hindi).put("e", v.english).put("p", v.pargana)

    private fun decodeVillage(o: JSONObject?): Village? {
        o ?: return null
        val code = o.optString("c")
        if (code.isEmpty()) return null
        return Village(code, o.optString("h"), o.optString("e"), o.optString("p"))
    }

    private fun optNullableString(o: JSONObject, key: String): String? =
        if (o.has(key) && !o.isNull(key)) o.optString(key) else null

    fun encode(stack: List<Screen>): String {
        val arr = JSONArray()
        for (s in stack) {
            val o = JSONObject()
            when (s) {
                is Screen.Home -> o.put("t", "home")
                is Screen.Khatauni -> {
                    o.put("t", "khatauni").put("km", s.khasraMode)
                    s.preset?.let { p ->
                        o.put(
                            "preset",
                            JSONObject()
                                .put("d", encodeDistrict(p.district))
                                .put("th", encodeTehsil(p.tehsil))
                                .put("v", encodeVillage(p.village))
                        )
                    }
                    s.initialDistrict?.let { o.put("id", encodeDistrict(it)) }
                }
                is Screen.Web -> {
                    o.put("t", "web").put("title", s.title).put("url", s.url)
                    if (s.jsAfterLoad != null) o.put("js", s.jsAfterLoad)
                }
                is Screen.Tools -> o.put("t", "tools")
                is Screen.SavedPdfs -> o.put("t", "saved_pdfs")
                is Screen.Officers -> {
                    o.put("t", "officers")
                    s.initialDistrict?.let { o.put("d", encodeDistrict(it)) }
                }
                is Screen.EdistrictStatus -> o.put("t", "edistrict")
                is Screen.Varasat -> o.put("t", "varasat")
                is Screen.Jansunwai -> o.put("t", "jansunwai")
                is Screen.CircleRate -> o.put("t", "circle_rate")
                is Screen.MandiRate -> o.put("t", "mandi")
                is Screen.Weather -> {
                    o.put("t", "weather")
                    s.initialDistrictEnglish?.let { o.put("de", it) }
                }
                is Screen.PostalPin -> {
                    o.put("t", "postal_pin")
                    if (s.initialQuery.isNotEmpty()) o.put("q", s.initialQuery)
                }
                is Screen.Ifsc -> {
                    o.put("t", "ifsc")
                    if (s.initialQuery.isNotEmpty()) o.put("q", s.initialQuery)
                }
                is Screen.UpPolice -> o.put("t", "up_police")
                is Screen.Ecourts -> o.put("t", "ecourts")
                is Screen.Ncert -> o.put("t", "ncert")
                is Screen.StampDuty -> o.put("t", "stamp_duty")
                is Screen.Glossary -> o.put("t", "glossary")
                is Screen.DistrictMap -> o.put("t", "district_map")
                is Screen.OcrScanner -> o.put("t", "ocr_scanner")
                is Screen.GpsLandCamera -> o.put("t", "gps_land_camera")
                is Screen.Registry -> {
                    o.put("t", "registry")
                    s.district?.let { o.put("d", encodeDistrict(it)) }
                }
                is Screen.Vaad -> {
                    o.put("t", "vaad").put("m", s.mode)
                    s.gata?.let { o.put("g", it) }
                    s.partyName?.let { o.put("pn", it) }
                    s.districtName?.let { o.put("dn", it) }
                    s.tehsilName?.let { o.put("tn", it) }
                    s.parganaName?.let { o.put("pgn", it) }
                    s.villageName?.let { o.put("vn", it) }
                }
                is Screen.Naksha -> {
                    o.put("t", "naksha")
                    s.districtName?.let { o.put("dn", it) }
                    s.tehsilName?.let { o.put("tn", it) }
                    s.villageName?.let { o.put("vn", it) }
                    s.gata?.let { o.put("g", it) }
                }
                is Screen.Monitor -> o.put("t", "monitor")
                is Screen.Settings -> o.put("t", "settings")
                is Screen.PdfViewer -> o.put("t", "pdf").put("title", s.title).put("uri", s.uriString)
            }
            arr.put(o)
        }
        return arr.toString()
    }

    fun decode(raw: String?): List<Screen> {
        if (raw.isNullOrBlank()) return listOf(Screen.Home)
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<Screen>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val screen: Screen? = when (o.optString("t")) {
                    "home" -> Screen.Home
                    "khatauni" -> {
                        val pObj = o.optJSONObject("preset")
                        val preset = if (pObj != null) {
                            val d = decodeDistrict(pObj.optJSONObject("d"))
                            val t = decodeTehsil(pObj.optJSONObject("th"))
                            val v = decodeVillage(pObj.optJSONObject("v"))
                            if (d != null && t != null && v != null) Preset(d, t, v) else null
                        } else null
                        Screen.Khatauni(
                            preset = preset,
                            khasraMode = o.optBoolean("km", false),
                            initialDistrict = decodeDistrict(o.optJSONObject("id"))
                        )
                    }
                    "web" -> {
                        val url = o.optString("url")
                        if (url.isBlank()) null
                        else Screen.Web(
                            title = o.optString("title"),
                            url = url,
                            jsAfterLoad = optNullableString(o, "js")
                        )
                    }
                    "tools" -> Screen.Tools
                    "saved_pdfs" -> Screen.SavedPdfs
                    "officers" -> Screen.Officers(decodeDistrict(o.optJSONObject("d")))
                    "edistrict" -> Screen.EdistrictStatus
                    "varasat" -> Screen.Varasat
                    "jansunwai" -> Screen.Jansunwai
                    "circle_rate" -> Screen.CircleRate
                    "mandi" -> Screen.MandiRate
                    "weather" -> Screen.Weather(optNullableString(o, "de"))
                    "postal_pin" -> Screen.PostalPin(o.optString("q", ""))
                    "ifsc" -> Screen.Ifsc(o.optString("q", ""))
                    "up_police" -> Screen.UpPolice
                    "ecourts" -> Screen.Ecourts
                    "ncert" -> Screen.Ncert
                    "stamp_duty" -> Screen.StampDuty
                    "glossary" -> Screen.Glossary
                    "district_map" -> Screen.DistrictMap
                    "ocr_scanner" -> Screen.OcrScanner
                    "gps_land_camera" -> Screen.GpsLandCamera
                    "registry" -> Screen.Registry(decodeDistrict(o.optJSONObject("d")))
                    "vaad" -> Screen.Vaad(
                        mode = o.optInt("m", 0),
                        gata = optNullableString(o, "g"),
                        partyName = optNullableString(o, "pn"),
                        districtName = optNullableString(o, "dn"),
                        tehsilName = optNullableString(o, "tn"),
                        parganaName = optNullableString(o, "pgn"),
                        villageName = optNullableString(o, "vn")
                    )
                    "naksha" -> Screen.Naksha(
                        districtName = optNullableString(o, "dn"),
                        tehsilName = optNullableString(o, "tn"),
                        villageName = optNullableString(o, "vn"),
                        gata = optNullableString(o, "g")
                    )
                    "monitor" -> Screen.Monitor
                    "settings" -> Screen.Settings
                    "pdf" -> {
                        val u = o.optString("uri")
                        if (u.isBlank()) null else Screen.PdfViewer(o.optString("title"), u)
                    }
                    else -> null
                }
                if (screen != null) result.add(screen)
            }
            if (result.isEmpty()) listOf(Screen.Home) else result
        } catch (_: Exception) {
            listOf(Screen.Home)
        }
    }
}

val ScreenStackSaver: Saver<List<Screen>, String> = Saver(
    save = { ScreenStackSerializer.encode(it) },
    restore = { ScreenStackSerializer.decode(it) }
)
