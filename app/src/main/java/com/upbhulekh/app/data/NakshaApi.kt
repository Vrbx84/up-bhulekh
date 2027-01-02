package com.upbhulekh.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** One level entry (district / tehsil / village) from Bhu-Naksha. */
data class NakshaPlace(val code: String, val name: String, val nameEn: String)

/**
 * upbhunaksha.gov.in public API client (no login, no captcha).
 *
 * Flow (proven live): GET the homepage first for the session cookie,
 * then POST form fields level/codes to /masterdata/levelvalue —
 * level 1 = districts, 2 = tehsils of codes=<district>,
 * 3 = villages of codes=<district>,<tehsil>. Entries carry
 * extraParams.hasData; only hasData=true places have a map.
 * gisCode = district+tehsil+village codes concatenated.
 * Plot info is plain text from POST /MapInfo/getPlotInfo (JSON body);
 * the plot map image is base64 PNG from GET /api/plots.
 *
 * The server sometimes replies empty, so every call retries.
 */
object NakshaApi {
    private const val HOME = "https://upbhunaksha.gov.in/"
    private const val BASE = "https://upbhunaksha.gov.in/bhunakshaserver"
    private val JSON_MEDIA = "application/json".toMediaType()

    class Session {
        private val cookies = mutableListOf<Cookie>()
        private val client = SharedHttp.client(
            connectTimeoutSec = 15,
            readTimeoutSec = 30,
            writeTimeoutSec = 15,
            cookieJar = object : CookieJar {
                override fun saveFromResponse(url: HttpUrl, newCookies: List<Cookie>) {
                    synchronized(cookies) {
                        for (c in newCookies) {
                            cookies.removeAll { it.name == c.name && it.domain == c.domain }
                            cookies.add(c)
                        }
                    }
                }
                override fun loadForRequest(url: HttpUrl): List<Cookie> =
                    synchronized(cookies) { cookies.filter { it.matches(url) } }
            }
        )

        @Volatile private var primed = false

        /** Homepage first, for the session cookie. */
        private suspend fun prime() {
            if (primed) return
            try {
                execute(Request.Builder().url(HOME).build(), acceptEmpty = true)
                primed = true
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // Retry priming on the next request.
            }
        }

        private suspend fun execute(request: Request, acceptEmpty: Boolean = false): String =
            withContext(Dispatchers.IO) {
                var lastError: Exception? = null
                repeat(6) { attempt ->
                    try {
                        // RequestBody of FormBody/String is reusable.
                        client.newCall(request).execute().use { resp ->
                            val text = resp.body?.string().orEmpty()
                            if (resp.isSuccessful && (acceptEmpty || text.isNotBlank())) {
                                return@withContext text
                            }
                            lastError = IllegalStateException("HTTP ${resp.code}")
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                    }
                    if (attempt < 5) delay(700)
                }
                throw lastError ?: IllegalStateException("bhunaksha empty reply")
            }

        private fun builder(url: String): Request.Builder = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
            )
            .header("Referer", HOME)

        /** level 1: codes="" ; 2: codes=district ; 3: codes=district,tehsil */
        suspend fun levelValues(level: Int, codes: String): List<NakshaPlace> {
            prime()
            val body = FormBody.Builder()
                .add("level", level.toString())
                .add("codes", codes)
                .build()
            val text = execute(
                builder("$BASE/masterdata/levelvalue").post(body).build()
            )
            return parsePlaces(text)
        }

        /** Plain-text plot info (khata, area, owner, ...). */
        suspend fun plotInfo(gisCode: String, plotNo: String): String {
            val cleanPlot = plotNo.trim()
            val cacheKey = "naksha_info:${gisCode}:$cleanPlot"
            return try {
                prime()
                val json = JSONObject()
                    .put("gisCode", gisCode)
                    .put("plotNo", cleanPlot)
                val text = execute(
                    builder("$BASE/MapInfo/getPlotInfo")
                        .post(json.toString().toRequestBody(JSON_MEDIA))
                        .build()
                ).trim()
                if (text.isNotBlank()) {
                    OnDemandCache.put("naksha", cacheKey, text)
                }
                text
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                OnDemandCache.get(cacheKey)?.payload ?: throw e
            }
        }

        /** Base64 PNG of the plot map, or null if the portal has none. */
        suspend fun plotImageBase64(gisCode: String, plotNo: String): String? {
            val cleanPlot = plotNo.trim()
            val cacheKey = "naksha_img:${gisCode}:$cleanPlot"
            return try {
                prime()
                val url = HttpUrl.Builder()
                    .scheme("https").host("upbhunaksha.gov.in")
                    .addPathSegments("bhunakshaserver/api/plots")
                    .addQueryParameter("gisCode", gisCode)
                    .addQueryParameter("plotNo", cleanPlot)
                    .addQueryParameter("type", "plot")
                    .build()
                val text = execute(builder(url.toString()).build())
                val obj = runCatching { JSONObject(text) }.getOrNull()
                    ?: return OnDemandCache.get(cacheKey)?.payload
                val raw = if (obj.isNull("imageBase64")) "" else obj.optString("imageBase64").trim()
                val b64 = raw.substringAfter("base64,", raw).takeIf { it.isNotBlank() && it != "null" }
                if (b64 != null) {
                    OnDemandCache.put("naksha", cacheKey, b64)
                }
                b64
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                OnDemandCache.get(cacheKey)?.payload ?: throw e
            }
        }
    }

    fun parsePlaces(text: String): List<NakshaPlace> {
        val array: JSONArray = when {
            text.trimStart().startsWith("[") -> JSONArray(text)
            else -> {
                // Some deployments wrap the list in an object.
                val obj = JSONObject(text)
                var found: JSONArray? = null
                val keys = obj.keys()
                while (keys.hasNext() && found == null) {
                    found = obj.optJSONArray(keys.next())
                }
                found ?: JSONArray()
            }
        }
        val places = mutableListOf<NakshaPlace>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val extra = item.optJSONObject("extraParams")
            // Only places that actually have map data.
            if (extra != null && extra.has("hasData") && !extra.optBoolean("hasData")) continue
            val code = item.optString("code").trim()
            val name = item.optString("value").trim()
            if (code.isBlank() || name.isBlank()) continue
            places.add(NakshaPlace(code, name, extra?.optString("nameEn").orEmpty().trim()))
        }
        return places
    }
}
