package com.upbhulekh.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

data class JansunwaiResult(
    val pairs: List<Pair<String, String>>,
    val fullText: String
)

/**
 * Native Jansunwai / IGRS UP (jansunwai.up.nic.in) Complaint Tracker client.
 * Exact Kotlin port of Windows jansunwai_api.dart (preserves exact portal params
 * `capthca` and `complanitcode`). Strict TLS via network_security_config.xml
 * (`@raw/sectigo_r46`).
 */
object JansunwaiApi {
    const val BASE_URL = "https://jansunwai.up.nic.in"
    const val TRACKER_URL = "$BASE_URL/ComplaintTracker"
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120 Safari/537.36"

    class Session {
        private val cookies = mutableMapOf<String, String>()
        @Volatile private var randomKey: String = ""

        private val client = SharedHttp.client(
            connectTimeoutSec = 15,
            readTimeoutSec = 30,
            retryOnConnectionFailure = true
        )

        private fun saveCookies(headers: List<String>) {
            synchronized(cookies) {
                for (h in headers) {
                    val part = h.substringBefore(';').trim()
                    val eq = part.indexOf('=')
                    if (eq > 0) {
                        val k = part.substring(0, eq).trim()
                        val v = part.substring(eq + 1).trim()
                        val deleted = v.isEmpty() ||
                            Regex("max-age\\s*=\\s*0\\b", RegexOption.IGNORE_CASE).containsMatchIn(h)
                        if (deleted) cookies.remove(k) else cookies[k] = v
                    }
                }
            }
        }

        private fun cookieHeader(): String =
            synchronized(cookies) { cookies.entries.joinToString("; ") { "${it.key}=${it.value}" } }

        private suspend fun getBytes(
            url: String,
            referer: String = TRACKER_URL,
            accept: String = "*/*"
        ): ByteArray = withContext(Dispatchers.IO) {
            var lastErr: Exception? = null
            repeat(3) { attempt ->
                try {
                    val reqBuilder = Request.Builder()
                        .url(url)
                        .header("User-Agent", UA)
                        .header("Accept", accept)
                        .header("Referer", referer)
                    val ch = cookieHeader()
                    if (ch.isNotEmpty()) {
                        reqBuilder.header("Cookie", ch)
                    }
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        saveCookies(resp.headers("Set-Cookie"))
                        if (resp.code in 400..499) {
                            throw IllegalStateException("HTTP ${resp.code}")
                        }
                        if (!resp.isSuccessful) {
                            lastErr = IllegalStateException("HTTP ${resp.code}")
                            return@use
                        }
                        return@withContext resp.body?.bytes()
                            ?: throw IllegalStateException("Empty response")
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: IllegalStateException) {
                    if (e.message?.startsWith("HTTP 4") == true) throw e
                    lastErr = e
                } catch (e: Exception) {
                    lastErr = e
                }
                if (attempt < 2) delay(450)
            }
            throw lastErr ?: IllegalStateException("Request failed")
        }

        private suspend fun getText(url: String, referer: String = TRACKER_URL): String =
            String(getBytes(url, referer), Charsets.UTF_8)

        suspend fun startAndLoadCaptcha(): ByteArray {
            val html = getText(TRACKER_URL, BASE_URL)
            val m1 = Regex("""name\s*=\s*["']randomkey["'][^>]*value\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)
            val m2 = Regex("""id\s*=\s*["']randomkey["'][^>]*value\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)
            val m3 = Regex("""value\s*=\s*["']([^"']+)["'][^>]*(?:name|id)\s*=\s*["']randomkey["']""", RegexOption.IGNORE_CASE)
                .find(html)
            randomKey = m1?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
                ?: m2?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
                ?: m3?.groupValues?.get(1).orEmpty()
            if (randomKey.isBlank()) {
                throw IllegalStateException("पोर्टल से सेशन टोकन नहीं मिला — कृपया वेबसाइट पर खोलें।")
            }
            return refreshCaptcha()
        }

        suspend fun refreshCaptcha(): ByteArray {
            val bytes = getBytes(
                "$BASE_URL/getCaptcha?t=${System.currentTimeMillis()}",
                accept = "image/jpeg,image/png,image/gif,*/*;q=0.8"
            )
            val isJpeg = bytes.size >= 4 && (bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xFF) == 0xD8
            val isPng = bytes.size >= 8 && (bytes[0].toInt() and 0xFF) == 0x89 && bytes[1].toInt() == 0x50
            val isGif = bytes.size >= 6 && bytes[0].toInt() == 0x47 && bytes[1].toInt() == 0x49
            if (!isJpeg && !isPng && !isGif) {
                throw IllegalStateException("कैप्चा इमेज लोड नहीं हुई।")
            }
            return bytes
        }

        suspend fun trackComplaint(
            complaintCode: String,
            mobile: String,
            captcha: String,
            email: String = ""
        ): JansunwaiResult {
            val cleanCode = complaintCode.trim()
            val cleanMob = mobile.trim()
            val cleanCap = captcha.trim()
            if (cleanCode.isEmpty() || !cleanCode.all { it.isDigit() }) {
                throw IllegalStateException("सही शिकायत संख्या (केवल अंक) डालें।")
            }
            if (cleanMob.length != 10 || !cleanMob.all { it.isDigit() }) {
                throw IllegalStateException("10 अंकों का मोबाइल नंबर डालें।")
            }
            if (cleanCap.length != 6) {
                throw IllegalStateException("6 अंकों का कैप्चा कोड डालें।")
            }
            if (randomKey.isBlank()) {
                throw IllegalStateException("सेशन समाप्त हो गया — नया कैप्चा लोड करें।")
            }

            val verifyUrl = "$BASE_URL/varifyCaptchawithRandomkey".toHttpUrl().newBuilder()
                .addQueryParameter("capthca", cleanCap)
                .addQueryParameter("randomkey", randomKey)
                .build().toString()
            val verifyRes = getText(verifyUrl).trim()
            if (verifyRes != "OK") {
                throw IllegalStateException(
                    verifyRes.ifBlank { "कैप्चा गलत है। कृपया फिर से डालें।" }
                )
            }

            val detailUrl = "$BASE_URL/fullCompDetailsOfUser".toHttpUrl().newBuilder()
                .addQueryParameter("complanitcode", cleanCode)
                .addQueryParameter("iemail", email.trim())
                .addQueryParameter("mob", cleanMob)
                .addQueryParameter("randomkey", randomKey)
                .addQueryParameter("captcha", cleanCap)
                .addQueryParameter("comtype", "0")
                .build().toString()
            val html = getText(detailUrl)
            val parsed = parseComplaintHtml(html)
            val looksError = parsed.fullText.contains("No Record Found", ignoreCase = true) ||
                parsed.fullText.contains("Invalid", ignoreCase = true)
            if (!looksError && (parsed.pairs.isNotEmpty() || parsed.fullText.isNotBlank())) {
                complaintCacheKey(cleanCode, cleanMob)?.let {
                    OnDemandCache.put("jansunwai", it, html)
                }
            }
            return parsed
        }
    }

    internal fun complaintCacheKey(complaintCode: String, mobile: String): String? {
        val cleanCode = complaintCode.trim()
        val cleanMob = mobile.trim()
        if (cleanCode.isEmpty() || !cleanCode.all { it.isDigit() }) return null
        if (cleanMob.length != 10 || !cleanMob.all { it.isDigit() }) return null
        return "jansunwai:$cleanCode:$cleanMob"
    }

    fun loadCachedComplaint(complaintCode: String, mobile: String): Pair<JansunwaiResult, Long>? {
        val key = complaintCacheKey(complaintCode, mobile) ?: return null
        val entry = OnDemandCache.get(key) ?: return null
        val parsed = parseComplaintHtml(entry.payload)
        return if (parsed.pairs.isEmpty() && parsed.fullText.isBlank()) null else (parsed to entry.savedAtMs)
    }

    fun parseComplaintHtml(html: String): JansunwaiResult {
        val scriptStyle = Regex("<(script|style)\\b[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE)
        val tagRe = Regex("<[^>]+>")
        val wsRe = Regex("\\s+")
        fun decode(s: String): String = s
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(wsRe, " ")
            .trim()
        fun clean(frag: String): String = decode(frag.replace(scriptStyle, " ").replace(tagRe, " "))

        val pairs = mutableListOf<Pair<String, String>>()
        val rowRe = Regex("<tr\\b[^>]*>([\\s\\S]*?)</tr>", RegexOption.IGNORE_CASE)
        val cellRe = Regex("<t[dh]\\b[^>]*>([\\s\\S]*?)</t[dh]>", RegexOption.IGNORE_CASE)
        for (rm in rowRe.findAll(html)) {
            val cells = cellRe.findAll(rm.groupValues[1])
                .map { clean(it.groupValues[1]) }
                .filter { it.isNotEmpty() }
                .toList()
            if (cells.size == 2) {
                val k = cells[0].trimEnd(':').trim()
                if (k.length in 2..100 && cells[1].isNotEmpty()) {
                    pairs.add(k to cells[1])
                }
            } else if (cells.size == 4) {
                val k1 = cells[0].trimEnd(':').trim()
                val k2 = cells[2].trimEnd(':').trim()
                if (k1.isNotEmpty() && cells[1].isNotEmpty()) pairs.add(k1 to cells[1])
                if (k2.isNotEmpty() && cells[3].isNotEmpty()) pairs.add(k2 to cells[3])
            }
        }

        val lines = html
            .replace(scriptStyle, " ")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</(tr|p|div|li|h[1-6]|table)>", RegexOption.IGNORE_CASE), "\n")
            .replace(tagRe, "")
            .split("\n")
            .map { decode(it) }
            .filter { it.length > 2 }
            .joinToString("\n")

        return JansunwaiResult(pairs = pairs, fullText = lines)
    }
}
