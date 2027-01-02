package com.upbhulekh.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.Request
import org.json.JSONObject

data class EcourtsCaseResult(
    val pairs: List<Pair<String, String>>,
    val fullText: String,
    val notFound: Boolean = false
)

class EcourtsCaptchaException(message: String) : Exception(message)

/**
 * Hybrid client for eCourts District Courts (services.ecourts.gov.in/ecourtindia_v6/).
 *
 * Verified live 2026-12-27 (reusing existing @raw/isrg_root_yr TLS anchor):
 *  1. GET  /?p=home/index -> seeds SERVICES_SESSID + JSESSION cookies & initial app_token.
 *  2. POST /?p=casestatus/getCaptcha with headers:
 *       X-Requested-With: XMLHttpRequest
 *       Origin: https://services.ecourts.gov.in
 *       Referer: https://services.ecourts.gov.in/ecourtindia_v6/
 *       delimeter: hd4rfsf4
 *       P7df4rf: hd4rfsf4
 *     -> returns JSON { div_captcha, app_token } (must rotate app_token on EVERY response!).
 *  3. GET  /vendor/securimage/securimage_show.php?<hash> pinned to the same cookie jar.
 *  4. POST /?p=cnr_status/searchByCNR/ with cino, fcaptcha_code, ajax_req=true, rotated app_token
 *     -> returns JSON { status, casetype_list | historytable, div_captcha, errormsg, app_token }.
 */
object EcourtsApi {
    const val BASE_URL = "https://services.ecourts.gov.in/ecourtindia_v6/"
    private const val ORIGIN = "https://services.ecourts.gov.in"
    private const val DELIMETER = "hd4rfsf4"
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    fun normalizeCnr(input: String): String =
        input.uppercase().replace(Regex("[^A-Z0-9]"), "")

    class Session {
        private val cookies = mutableListOf<Cookie>()
        @Volatile private var appToken: String = ""

        private val client = SharedHttp.client(
            connectTimeoutSec = 15,
            readTimeoutSec = 25,
            writeTimeoutSec = 15,
            retryOnConnectionFailure = true,
            cookieJar = object : CookieJar {
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                    synchronized(this@Session.cookies) {
                        for (c in cookies) {
                            this@Session.cookies.removeAll { it.name == c.name && it.domain == c.domain }
                            this@Session.cookies.add(c)
                        }
                    }
                }
                override fun loadForRequest(url: HttpUrl): List<Cookie> =
                    synchronized(this@Session.cookies) { this@Session.cookies.filter { it.matches(url) } }
            }
        )

        private fun rotateToken(json: JSONObject) {
            if (json.isNull("app_token")) return
            val next = json.optString("app_token").trim()
            if (next.isNotEmpty() && next != "null") {
                appToken = next
            }
        }

        private fun postAjax(path: String, fields: Map<String, String>): JSONObject {
            val body = FormBody.Builder().apply {
                fields.forEach { (k, v) -> add(k, v) }
                add("ajax_req", "true")
                add("app_token", appToken)
            }.build()
            val req = Request.Builder()
                .url("${BASE_URL}?p=$path")
                .post(body)
                .header("User-Agent", UA)
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Origin", ORIGIN)
                .header("Referer", BASE_URL)
                .header("delimeter", DELIMETER)
                .header("P7df4rf", DELIMETER)
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                val json = JSONObject(raw)
                rotateToken(json)
                return json
            }
        }

        private fun isLikelyImage(bytes: ByteArray): Boolean {
            if (bytes.size < 16) return false
            val isPng = (bytes[0].toInt() and 0xFF) == 0x89 && bytes[1].toInt() == 0x50
            val isJpeg = (bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xFF) == 0xD8
            val isGif = bytes[0].toInt() == 0x47 && bytes[1].toInt() == 0x49
            val isWebp = bytes[0].toInt() == 0x52 && bytes[1].toInt() == 0x49 && bytes[2].toInt() == 0x46 && bytes[3].toInt() == 0x46
            return isPng || isJpeg || isGif || isWebp
        }

        private fun downloadCaptchaFromDiv(divCaptcha: String): ByteArray {
            val match = extractCaptchaPath(divCaptcha)
                ?: "securimage_show.php?${System.currentTimeMillis()}"
            val url = "${BASE_URL}vendor/securimage/$match"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", UA)
                .header("Accept", "image/png,image/webp,image/*,*/*;q=0.8")
                .header("Referer", BASE_URL)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("कैप्चा लोड नहीं हुआ (HTTP ${resp.code})")
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                if (!isLikelyImage(bytes)) throw IllegalStateException("कैप्चा इमेज अमान्य मिली।")
                return bytes
            }
        }

        /** Opens home/index for SERVICES_SESSID + initial token, then fetches captcha. */
        suspend fun startAndLoadCaptcha(): ByteArray = withContext(Dispatchers.IO) {
            synchronized(cookies) { cookies.clear() }
            appToken = ""
            val req = Request.Builder()
                .url("${BASE_URL}?p=home/index")
                .header("User-Agent", UA)
                .header("Accept", "text/html,application/xhtml+xml")
                .build()
            val html = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            appToken = extractAppToken(html)
            if (appToken.isEmpty()) {
                throw IllegalStateException("पोर्टल से सेशन टोकन नहीं मिला। वेबसाइट खोलें।")
            }
            refreshCaptcha()
        }

        suspend fun refreshCaptcha(): ByteArray = withContext(Dispatchers.IO) {
            val json = postAjax("casestatus/getCaptcha", emptyMap())
            val err = if (json.isNull("errormsg")) "" else json.optString("errormsg").trim()
            if (err.isNotEmpty() && err != "null") {
                throw IllegalStateException(stripHtml(err))
            }
            downloadCaptchaFromDiv(if (json.isNull("div_captcha")) "" else json.optString("div_captcha"))
        }

        /** Searches a 16-char CNR number and returns parsed details + optional fresh captcha bytes. */
        suspend fun searchByCnr(
            rawCnr: String,
            captcha: String
        ): Pair<EcourtsCaseResult, ByteArray?> = withContext(Dispatchers.IO) {
            val cnr = normalizeCnr(rawCnr)
            if (cnr.length != 16) {
                throw IllegalStateException("सही 16 अंकों/अक्षरों का CNR नंबर दर्ज करें।")
            }
            val cleanCap = captcha.trim()
            if (cleanCap.isEmpty()) {
                throw IllegalStateException("कृपया कैप्चा कोड दर्ज करें।")
            }
            val json = postAjax(
                "cnr_status/searchByCNR/",
                mapOf("cino" to cnr, "fcaptcha_code" to cleanCap)
            )
            val freshCap = runCatching {
                val div = if (json.isNull("div_captcha")) "" else json.optString("div_captcha")
                if (div.isNotBlank()) downloadCaptchaFromDiv(div) else null
            }.getOrNull()

            val err = if (json.isNull("errormsg")) "" else json.optString("errormsg").trim()
            if (err.isNotEmpty() && err != "null") {
                val cleanErr = stripHtml(err)
                if (cleanErr.contains("captcha", ignoreCase = true)) {
                    throw EcourtsCaptchaException("कैप्चा गलत है। नया कैप्चा दर्ज करें।")
                }
                throw IllegalStateException(cleanErr)
            }

            val html = (if (json.isNull("casetype_list")) "" else json.optString("casetype_list"))
                .ifBlank { if (json.isNull("historytable")) "" else json.optString("historytable") }
            val result = parseCaseHtml(html)
            if (!result.notFound && result.fullText.isNotBlank()) {
                cnrCacheKey(cnr)?.let { OnDemandCache.put("ecourts", it, html) }
            }
            result to freshCap
        }
    }

    internal fun cnrCacheKey(rawCnr: String): String? {
        val cnr = normalizeCnr(rawCnr)
        return if (cnr.length == 16) "ecourts_cnr:$cnr" else null
    }

    fun loadCachedByCnr(rawCnr: String): Pair<EcourtsCaseResult, Long>? {
        val key = cnrCacheKey(rawCnr) ?: return null
        val entry = OnDemandCache.get(key) ?: return null
        val parsed = parseCaseHtml(entry.payload)
        return if (parsed.notFound || parsed.fullText.isBlank()) null else (parsed to entry.savedAtMs)
    }

    internal fun extractAppToken(html: String): String =
        Regex("""(?:id|name)\s*=\s*['"]app_token['"][^>]*value\s*=\s*['"]([^'"]*)['"]""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.trim()
            ?: Regex("""value\s*=\s*['"]([^'"]*)['"][^>]*(?:id|name)\s*=\s*['"]app_token['"]""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1)?.trim().orEmpty()

    internal fun extractCaptchaPath(divCaptcha: String): String? =
        Regex("""securimage_show\.php\?[A-Za-z0-9_=&.\-]+""")
            .find(divCaptcha)?.value

    fun parseCaseHtml(html: String): EcourtsCaseResult {
        if (html.isBlank()) {
            return EcourtsCaseResult(emptyList(), "कोई विवरण नहीं मिला।", notFound = true)
        }
        val plain = stripHtml(html)
        if (plain.contains("does not exist", ignoreCase = true) ||
            plain.contains("No Record Found", ignoreCase = true)
        ) {
            return EcourtsCaseResult(emptyList(), plain, notFound = true)
        }

        val pairs = mutableListOf<Pair<String, String>>()
        val rowRe = Regex("(?is)<tr\\b[^>]*>(.*?)</tr>")
        val cellRe = Regex("(?is)<t[dh]\\b[^>]*>(.*?)</t[dh]>")
        for (rm in rowRe.findAll(html)) {
            val cells = cellRe.findAll(rm.groupValues[1])
                .map { stripHtml(it.groupValues[1]) }
                .filter { it.isNotBlank() }
                .toList()
            when {
                cells.size == 2 -> {
                    val k = cells[0].trimEnd(':').trim()
                    if (k.length in 2..100 && cells[1].isNotEmpty()) {
                        pairs.add(k to cells[1])
                    }
                }
                cells.size == 4 -> {
                    val k1 = cells[0].trimEnd(':').trim()
                    val k2 = cells[2].trimEnd(':').trim()
                    if (k1.isNotEmpty() && cells[1].isNotEmpty()) pairs.add(k1 to cells[1])
                    if (k2.isNotEmpty() && cells[3].isNotEmpty()) pairs.add(k2 to cells[3])
                }
            }
        }

        val lines = html
            .replace(Regex("(?is)<(script|style)\\b.*?</\\1>"), " ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(tr|p|div|li|h[1-6]|table)>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .split("\n")
            .map { decodeEntities(it).replace(Regex("\\s+"), " ").trim() }
            .filter { it.length > 1 }
            .joinToString("\n")

        return EcourtsCaseResult(pairs = pairs, fullText = lines, notFound = false)
    }

    private fun stripHtml(raw: String): String =
        decodeEntities(
            raw.replace(Regex("(?is)<(script|style)\\b.*?</\\1>"), " ")
                .replace(Regex("<[^>]+>"), " ")
        ).replace(Regex("\\s+"), " ").trim()

    private fun decodeEntities(s: String): String = s
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
}
