package com.upbhulekh.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SroOffice(val code: String, val name: String)
data class IgrsVillage(val code: String, val name: String)

/** One row of the registry index table, as plain cell texts. */
data class RegistryRow(val cells: List<String>)

/** A PDF link found on the circle-rate result page. */
data class RateDoc(val label: String, val url: String)

class CaptchaWrongException : Exception("captcha")

/**
 * IGRSUP (igrsup.gov.in) public registry index + circle-rate client.
 *
 * Verified live 2026-12-20:
 *  - SRO list: POST /igrsup/fehristNEWSroList (or getSroListJson),
 *    form field districtCode -> JSON {"287":"पट्टी", ...}. District codes
 *    match BhulekhApi.districts (Pratapgarh = 173).
 *  - Village list: POST /igrsup/fehristNEWGaonList with districtCode +
 *    sroCode -> JSON {"159132":"कंसा पट्टी", ...} (census village codes).
 *  - Registry search: POST /igrsup/fehristNEWOderedGaonList with
 *    districtCode, propNEWAddress, tehsilCode3 (=SRO code), gaonCode1
 *    (=village code), yearCode, enteredCaptcha, Struts token and submit
 *    field action:getPropNEWAddDetail. The captcha is validated
 *    server-side against the session, so the app shows the portal's
 *    captcha image and the user types it — same as on the website.
 *    Wrong captcha returns a generic "Sorry for inconvenience" page.
 *  - Circle rate: POST /igrsup/getUploadedRateList with districtCode,
 *    sroOfficeCode, enteredCaptcha, token, action:getUploadRateListDocForUser.
 *    Wrong captcha re-renders the form with "कृपया कैप्चा पुनः प्रयास करें।"
 *    Success lists uploaded rate-list PDF documents.
 *
 * The logged-in सम्पत्ति खोजें wizard (propertySearchLinks) needs a user
 * account; the public fehrist index above needs none and is what the
 * app uses.
 */
object IgrsApi {
    private const val BASE = "https://igrsup.gov.in/igrsup"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"

    private val plainClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val sroCache = mutableMapOf<String, List<SroOffice>>()
    private val villageCache = mutableMapOf<String, List<IgrsVillage>>()

    private suspend fun postJson(path: String, fields: Map<String, String>): JSONObject {
        // Portal is flaky (timeouts / empty replies); retry a few times.
        var lastError: Exception? = null
        repeat(4) { attempt ->
            try {
                return postJsonOnce(path, fields)
            } catch (e: Exception) {
                lastError = e
                if (attempt < 3) delay(600L * (attempt + 1))
            }
        }
        throw lastError ?: IllegalStateException("Request failed")
    }

    private suspend fun postJsonOnce(path: String, fields: Map<String, String>): JSONObject =
        withContext(Dispatchers.IO) {
            val body = FormBody.Builder().apply {
                fields.forEach { (k, v) -> add(k, v) }
            }.build()
            val request = Request.Builder()
                .url(BASE + path)
                .post(body)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", "$BASE/fehristNEWOderedGaonList")
                .header("User-Agent", UA)
                .build()
            plainClient.newCall(request).execute().use { response ->
                val text = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    throw IllegalStateException("Server error HTTP ${response.code}")
                }
                JSONObject(text)
            }
        }

    suspend fun sroList(districtCode: String): List<SroOffice> {
        sroCache[districtCode]?.let { return it }
        val obj = postJson("/fehristNEWSroList", mapOf("districtCode" to districtCode))
        val list = obj.keys().asSequence()
            .map { SroOffice(it, obj.optString(it)) }
            .sortedBy { it.name }
            .toList()
        sroCache[districtCode] = list
        return list
    }

    suspend fun villageList(districtCode: String, sroCode: String): List<IgrsVillage> {
        val key = "$districtCode|$sroCode"
        villageCache[key]?.let { return it }
        val obj = postJson(
            "/fehristNEWGaonList",
            mapOf("districtCode" to districtCode, "sroCode" to sroCode)
        )
        val list = obj.keys().asSequence()
            .map { IgrsVillage(it, obj.optString(it)) }
            .sortedBy { it.name }
            .toList()
        villageCache[key] = list
        return list
    }

    /**
     * One captcha-bound search session: holds cookies + Struts token.
     * Create, call [start] to get the captcha image bytes, then [search]
     * or [circleRateDocs] with the text the user typed.
     */
    class Session(private val pagePath: String) {
        private val cookies = mutableListOf<Cookie>()
        private val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .cookieJar(object : CookieJar {
                override fun saveFromResponse(url: HttpUrl, newCookies: List<Cookie>) {
                    cookies.removeAll { old -> newCookies.any { it.name == old.name } }
                    cookies.addAll(newCookies)
                }
                override fun loadForRequest(url: HttpUrl): List<Cookie> = cookies.toList()
            })
            .build()
        private var token: String = ""

        private fun get(path: String): Pair<Int, ByteArray> {
            val request = Request.Builder()
                .url(BASE + path)
                .header("Referer", BASE + pagePath)
                .header("User-Agent", UA)
                .build()
            client.newCall(request).execute().use { response ->
                return response.code to (response.body?.bytes() ?: ByteArray(0))
            }
        }

        private fun post(path: String, fields: Map<String, String>): Pair<Int, String> {
            val body = FormBody.Builder().apply {
                fields.forEach { (k, v) -> add(k, v) }
            }.build()
            val request = Request.Builder()
                .url(BASE + path)
                .post(body)
                .header("Referer", BASE + pagePath)
                .header("User-Agent", UA)
                .build()
            client.newCall(request).execute().use { response ->
                return response.code to (response.body?.string() ?: "")
            }
        }

        /** Loads the form page (token + session cookie) and returns captcha image bytes. */
        suspend fun start(): ByteArray {
            var lastError: Exception? = null
            repeat(3) { attempt ->
                try {
                    return startOnce()
                } catch (e: Exception) {
                    lastError = e
                    if (attempt < 2) delay(600L * (attempt + 1))
                }
            }
            throw lastError ?: IllegalStateException("Captcha nahi mila")
        }

        private suspend fun startOnce(): ByteArray = withContext(Dispatchers.IO) {
            val (code, bytes) = get(pagePath)
            if (code !in 200..299) throw IllegalStateException("Server error HTTP $code")
            val html = String(bytes, Charsets.UTF_8)
            token = Regex("""name="token"\s+value="([^"]+)"""").find(html)?.groupValues?.get(1)
                ?: Regex("""value="([^"]+)"\s+name="token"""").find(html)?.groupValues?.get(1)
                ?: ""
            val (imgCode, img) = get("/CaptchaImageAction")
            if (imgCode !in 200..299 || img.isEmpty()) {
                throw IllegalStateException("Captcha nahi mila (HTTP $imgCode)")
            }
            img
        }

        /** Registry index search. Throws CaptchaWrongException on wrong captcha. */
        suspend fun searchRegistry(
            districtCode: String, sroCode: String, villageCode: String,
            address: String, year: String, captcha: String
        ): List<RegistryRow> = withContext(Dispatchers.IO) {
            val (code, html) = post(
                "/fehristNEWOderedGaonList",
                mapOf(
                    "districtCode" to districtCode,
                    "propNEWAddress" to address,
                    "tehsilCode3" to sroCode,
                    "gaonCode1" to villageCode,
                    "yearCode" to year,
                    "enteredCaptcha" to captcha.trim(),
                    "struts.token.name" to "token",
                    "token" to token,
                    "action:getPropNEWAddDetail" to "विवरण देखें"
                )
            )
            if (code !in 200..299) throw IllegalStateException("Server error HTTP $code")
            if (html.contains("Sorry for inconvenience") || html.contains("कैप्चा पुनः")) {
                throw CaptchaWrongException()
            }
            parseTableRows(html)
        }

        /** Circle-rate document list. Throws CaptchaWrongException on wrong captcha. */
        suspend fun circleRateDocs(
            districtCode: String, sroCode: String, captcha: String
        ): List<RateDoc> = withContext(Dispatchers.IO) {
            val (code, html) = post(
                "/getUploadedRateList",
                mapOf(
                    "districtCode" to districtCode,
                    "sroOfficeCode" to sroCode,
                    "enteredCaptcha" to captcha.trim(),
                    "struts.token.name" to "token",
                    "token" to token,
                    "action:getUploadRateListDocForUser" to "मूल्यांकन सूची देखें"
                )
            )
            if (code !in 200..299) throw IllegalStateException("Server error HTTP $code")
            if (html.contains("कैप्चा पुनः") || html.contains("Sorry for inconvenience")) {
                throw CaptchaWrongException()
            }
            parsePdfLinks(html)
        }
    }

    fun registrySession(): Session = Session("/fehristNEWOderedGaonList")
    fun circleRateSession(): Session = Session("/getUploadedRateList")

    // ---- tiny HTML parsing (no extra dependency) ----

    private fun cleanCell(raw: String): String =
        raw.replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * Extracts data rows from the result table: rows with at least 6 cells
     * that are not the header row. Cell order matches the portal table
     * (क्र., वर्ष, पंजी सं., पक्षकार, पता, सम्पत्ति, गाटा, तिथि, लेखपत्र...).
     */
    fun parseTableRows(html: String): List<RegistryRow> {
        val rows = mutableListOf<RegistryRow>()
        val rowRegex = Regex("(?is)<tr[^>]*>(.*?)</tr>")
        val cellRegex = Regex("(?is)<t[dh][^>]*>(.*?)</t[dh]>")
        for (rowMatch in rowRegex.findAll(html)) {
            val cells = cellRegex.findAll(rowMatch.groupValues[1])
                .map { cleanCell(it.groupValues[1]) }
                .toList()
            if (cells.size < 6) continue
            val joined = cells.joinToString(" ")
            if (joined.contains("पक्षकार का नाम") && joined.contains("पंजीकरण तिथि")) continue
            if (cells.all { it.isBlank() }) continue
            rows.add(RegistryRow(cells))
        }
        return rows
    }

    fun parsePdfLinks(html: String): List<RateDoc> {
        val docs = mutableListOf<RateDoc>()
        val linkRegex = Regex("""(?is)<a[^>]+href="([^"]+)"[^>]*>(.*?)</a>""")
        for (match in linkRegex.findAll(html)) {
            val href = match.groupValues[1].trim()
            val label = cleanCell(match.groupValues[2])
            val lower = href.lowercase()
            if (!lower.contains(".pdf") && !lower.contains("download") &&
                !lower.contains("getupload") && !lower.contains("rate")
            ) continue
            if (href.startsWith("#") || href.startsWith("javascript")) continue
            val url = when {
                href.startsWith("http") -> href
                href.startsWith("/") -> "https://igrsup.gov.in$href"
                else -> "$BASE/$href"
            }
            docs.add(RateDoc(label.ifBlank { "मूल्यांकन सूची PDF" }, url))
        }
        return docs.distinctBy { it.url }
    }
}
