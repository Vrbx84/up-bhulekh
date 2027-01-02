package com.upbhulekh.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject

data class SroOffice(val code: String, val name: String)
data class IgrsVillage(val code: String, val name: String)

/** One row of the registry index table, as plain cell texts. */
data class RegistryRow(val cells: List<String>)

/**
 * One uploaded circle-rate list (मूल्यांकन सूची) for an SRO office.
 * The portal result page has no PDF links: each "प्रति देखें" is a
 * javascript link submitting a hidden form (districtCode,
 * sroOfficeCode, uploadRateListDate) to getUploadRateListDocAction,
 * which streams the PDF. [url] is only set for the rare direct-link
 * fallback.
 */
data class RateDoc(
    val label: String,
    val districtCode: String = "",
    val sroCode: String = "",
    val fromDate: String = "",
    val toDate: String = "",
    val url: String = ""
)

class CaptchaWrongException : Exception("captcha")

/** Portal returned its generic error page — NOT proof the captcha was wrong. */
class PortalServerException : Exception("portal-server")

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
 *    Success lists uploaded rate lists (अवधि table); each row's
 *    "प्रति देखें" submits a hidden form to
 *    /igrsup/getUploadRateListDocAction (districtCode, sroOfficeCode,
 *    uploadRateListDate) which streams the PDF — verified live
 *    2026-12-20 (Pratapgarh/Patti: 17 lists, latest 01-09-2024,
 *    3.5 MB PDF). That download POST needs no session or captcha.
 *
 * The logged-in सम्पत्ति खोजें wizard (propertySearchLinks) needs a user
 * account; the public fehrist index above needs none and is what the
 * app uses.
 */
object IgrsApi {
    private const val BASE = "https://igrsup.gov.in/igrsup"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"

    private val plainClient = SharedHttp.client(
        connectTimeoutSec = 10,
        readTimeoutSec = 30
    )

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
     * One captcha-bound search session.
     *
     * Portal behaviour verified live 2026-12-20 (why captcha kept
     * "failing" even when typed correctly): igrsup runs on several
     * server nodes with NO sticky session and NO session replication.
     * The captcha text is stored in the session on whichever node
     * served the captcha image; the next request usually lands on a
     * different node, which does not know that session, creates a new
     * one (new JSESSIONID in Set-Cookie) and reports the captcha as
     * wrong / returns the generic "Sorry for inconvenience" page.
     * Measured: checkCaptchaJson with a correctly read captcha
     * returned true only when the response kept the same JSESSIONID
     * (same node), roughly 1 in 3-6 tries.
     *
     * Fix used here: pin the JSESSIONID, ignore later Set-Cookie
     * changes, and automatically retry each step until the response
     * keeps the pinned id (i.e. it reached the node that holds our
     * session). The user types the captcha once; the app does the
     * node lottery itself.
     *
     * Also: on the registry page the Struts token hidden inputs sit
     * OUTSIDE the <form>, so a browser never sends token fields for
     * the gaon search. Sending them (as the app did) can only hurt,
     * so registry submit now sends exactly the browser's fields.
     * (Circle-rate page has its token inside the form; kept there.)
     */
    class Session(private val pagePath: String) {
        private val client = SharedHttp.client(
            connectTimeoutSec = 10,
            readTimeoutSec = 30,
            followRedirects = false
        )
        private var token: String = ""
        private var pinnedSid: String? = null

        private data class Resp(
            val code: Int, val body: ByteArray, val responseSid: String?
        ) {
            val text: String get() = String(body, Charsets.UTF_8)
            val sameNode: Boolean get() = responseSid != null
        }

        private fun request(
            path: String, fields: Map<String, String>? = null, ajax: Boolean = false
        ): Resp {
            val builder = Request.Builder()
                .url(BASE + path)
                .header("Referer", BASE + pagePath)
                .header("User-Agent", UA)
            pinnedSid?.let { builder.header("Cookie", "JSESSIONID=$it") }
            if (ajax) builder.header("X-Requested-With", "XMLHttpRequest")
            if (fields != null) {
                builder.post(FormBody.Builder().apply {
                    fields.forEach { (k, v) -> add(k, v) }
                }.build())
            }
            client.newCall(builder.build()).execute().use { response ->
                val sid = response.headers("Set-Cookie")
                    .firstNotNullOfOrNull { header ->
                        Regex("JSESSIONID=([A-Za-z0-9._-]+)").find(header)?.groupValues?.get(1)
                    }
                return Resp(response.code, response.body?.bytes() ?: ByteArray(0), sid)
            }
        }

        private fun extractToken(html: String) {
            val found = Regex("""name=["']token["'][^>]*value=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1)
                ?: Regex("""value=["']([^"']+)["'][^>]*name=["']token["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.get(1)
            if (!found.isNullOrBlank()) token = found
        }

        private fun isLikelyImage(bytes: ByteArray): Boolean {
            if (bytes.size < 16) return false
            val isJpeg = (bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xFF) == 0xD8
            val isPng = (bytes[0].toInt() and 0xFF) == 0x89 && bytes[1].toInt() == 0x50
            val isGif = bytes[0].toInt() == 0x47 && bytes[1].toInt() == 0x49
            val isBmp = bytes[0].toInt() == 0x42 && bytes[1].toInt() == 0x4D
            return isJpeg || isPng || isGif || isBmp
        }

        /**
         * Repeats [block] until the response keeps the pinned session
         * id (reached the node holding our session) or [tries] run
         * out; returns the last response either way.
         */
        private suspend fun untilSameNode(
            tries: Int = 12, block: () -> Resp
        ): Resp {
            var last: Resp? = null
            repeat(tries) { attempt ->
                try {
                    val resp = block()
                    last = resp
                    val sameOrUnchanged = resp.responseSid == null || resp.responseSid == pinnedSid
                    if (resp.code in 200..299 && sameOrUnchanged && resp.body.isNotEmpty()) {
                        return resp
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (attempt == tries - 1 && last == null) throw e
                }
                if (attempt < tries - 1) delay(350)
            }
            return last ?: throw IllegalStateException("Server se jawab nahi mila")
        }

        /** Loads the form page, pins the session id, returns captcha. */
        private suspend fun loadPageAndCaptcha(needToken: Boolean): ByteArray =
            withContext(Dispatchers.IO) {
                var page: Resp? = null
                var done = false
                repeat(6) {
                    if (!done) {
                        try {
                            val resp = request(pagePath)
                            if (resp.code in 200..299 && resp.body.isNotEmpty()) {
                                page = resp
                                pinnedSid = resp.responseSid ?: pinnedSid
                                extractToken(resp.text)
                                if (!needToken || token.isNotEmpty()) done = true
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // retry
                        }
                        if (!done) delay(400)
                    }
                }
                if (page == null) throw IllegalStateException("Server se jawab nahi mila")
                fetchCaptchaImage()
            }

        private suspend fun fetchCaptchaImage(): ByteArray {
            val resp = untilSameNode { request("/CaptchaImageAction") }
            if (resp.code !in 200..299 || !isLikelyImage(resp.body)) {
                throw IllegalStateException("Captcha nahi mila (HTTP ${resp.code})")
            }
            // If we never reached the pinned node, the captcha lives
            // under the id this response set — pin that instead, so
            // check/submit retries can still find its node.
            if (resp.responseSid != pinnedSid && resp.responseSid != null) {
                pinnedSid = resp.responseSid
            }
            return resp.body
        }

        /** Generic start (page + captcha). Registry: [startRegistry]. */
        suspend fun start(): ByteArray = loadPageAndCaptcha(needToken = false)

        /**
         * Registry session the way the website builds it (district ->
         * SRO -> gaon priming POSTs), each step retried until it
         * reaches the node holding our pinned session, then captcha
         * from that same node.
         */
        suspend fun startRegistry(
            districtCode: String, sroCode: String, address: String
        ): ByteArray = withContext(Dispatchers.IO) {
            loadPageOnly()
            // Browser district onchange does BOTH: setDistrict AJAX
            // (stores district in session; without it the SRO prime
            // page comes back with an empty tehsilCode3 list) and the
            // SRO priming form submit. Verified live 2026-12-20.
            untilSameNode {
                request(
                    "/setDistrictCodeAction",
                    mapOf("districtCode" to districtCode), ajax = true
                )
            }
            untilSameNode {
                request(
                    "/fehristNEWOderedSroList",
                    mapOf("districtCode" to districtCode)
                )
            }
            val gaon = untilSameNode {
                request(
                    "/fehristNEWOderedGaonList",
                    // After SRO priming the server fills the gaon
                    // form's hidden districtCode with the district, so
                    // a browser sends it filled; sending "" resets
                    // every list server-side (verified live).
                    mapOf(
                        "districtCode" to districtCode,
                        "sroCode" to sroCode,
                        "propNEWAddress" to address
                    )
                )
            }
            extractToken(gaon.text)
            fetchCaptchaImage()
        }

        private suspend fun loadPageOnly() {
            var ok = false
            repeat(6) {
                if (!ok) {
                    try {
                        val resp = request(pagePath)
                        if (resp.code in 200..299 && resp.body.isNotEmpty()) {
                            pinnedSid = resp.responseSid ?: pinnedSid
                            extractToken(resp.text)
                            ok = true
                        }
                    } catch (e: Exception) {
                        // retry below
                    }
                    if (!ok) delay(400)
                }
            }
            if (!ok) throw IllegalStateException("Server se jawab nahi mila")
        }

        /**
         * Circle-rate: page (token is inside this form), district
         * AJAX priming, then captcha — all pinned to one node.
         */
        suspend fun startCircleRate(districtCode: String): ByteArray =
            withContext(Dispatchers.IO) {
                loadPageOnly()
                try {
                    untilSameNode(tries = 6) {
                        request(
                            "/getSroListJson",
                            mapOf("districtCode" to districtCode), ajax = true
                        )
                    }
                } catch (e: Exception) {
                    // Best effort: session priming only.
                }
                fetchCaptchaImage()
            }

        /**
         * Asks the portal whether the typed captcha matches, retrying
         * until the check reaches the node that issued the captcha.
         * True/false only from that node; null if it never answered.
         */
        suspend fun checkCaptcha(captcha: String): Boolean? =
            withContext(Dispatchers.IO) {
                repeat(12) { attempt ->
                    try {
                        val resp = request(
                            "/checkCaptchaJson",
                            mapOf("enteredCaptcha" to captcha.trim()), ajax = true
                        )
                        if (resp.code in 200..299 && resp.responseSid == pinnedSid) {
                            return@withContext resp.text.contains("\"true\"")
                        }
                    } catch (e: Exception) {
                        // keep trying other nodes
                    }
                    if (attempt < 11) delay(350)
                }
                null
            }

        /**
         * Registry index search. The user types the captcha once;
         * submit is retried across portal nodes until it reaches the
         * session's node. Throws CaptchaWrongException only when that
         * node confirms the captcha is wrong; if even that node
         * returns the generic error page repeatedly, throws
         * PortalServerException. Gaon search is broken server-side
         * (re-verified 2026-12-20 with the full browser session
         * flow: setDistrict AJAX + SRO prime + gaon prime with
         * districtCode filled, village list populated server-side,
         * captcha from same node, checkCaptchaJson=true, then
         * submit — always the 617-byte Sorry page on the right
         * node. Also tried: ;jsessionid form-action URL, Struts
         * token fields, browser Accept/Origin/Sec-Fetch headers,
         * address = village name / gata number, years 2025/2026.
         * Party-name submit and getpartyName AJAX also return the
         * Sorry page; reg-no submit 302s to the homepage. List
         * endpoints and circle-rate search on the same portal work,
         * so this is the fehrist search actions themselves, not
         * session/captcha/headers. The website fallback therefore
         * shows the same portal error; it is offered so the user
         * can see it is the portal, and in case the portal
         * recovers — with priming now matching the browser, a
         * recovered portal should work without app changes.
         */
        suspend fun searchRegistry(
            districtCode: String, sroCode: String, villageCode: String,
            address: String, year: String, captcha: String,
            onAttempt: (Int) -> Unit = {}
        ): List<RegistryRow> {
            if (checkCaptcha(captcha) == false) throw CaptchaWrongException()
            return withContext(Dispatchers.IO) {
                // Exactly the fields a browser sends (token inputs are
                // outside the form on this page; partyNameOption has
                // no options, so it is not submitted either).
                // LinkedHashMap: DOM field order, including the
                // empty-name hidden field a browser sends.
                val fields = linkedMapOf(
                    "districtCode" to districtCode,
                    "" to "MaxAutoid",
                    "string" to "",
                    "tehsilCode" to "-1",
                    "regyears" to "",
                    "partyName" to "",
                    "partyFName" to "",
                    "sroCode" to "-1",
                    "registrationNo" to "0",
                    "regyear" to "0",
                    "propNEWAddress" to address,
                    "tehsilCode3" to sroCode,
                    "gaonCode1" to villageCode,
                    "yearCode" to year,
                    "enteredCaptcha" to captcha.trim(),
                    "action:getPropNEWAddDetail" to "विवरण देखें"
                )
                var rightNodeErrors = 0
                repeat(14) { attempt ->
                    onAttempt(attempt + 1)
                    try {
                        val resp = request("/fehristNEWOderedGaonList", fields)
                        val html = resp.text
                        if (resp.code in 200..299 &&
                            !html.contains("Sorry for inconvenience")
                        ) {
                            if (html.contains("कैप्चा पुनः") ||
                                html.contains("कैप्चा अमान्य")
                            ) {
                                throw CaptchaWrongException()
                            }
                            return@withContext parseTableRows(html)
                        }
                        if (resp.responseSid == pinnedSid) {
                            rightNodeErrors++
                            if (rightNodeErrors >= 3) {
                                throw PortalServerException()
                            }
                        }
                    } catch (e: CaptchaWrongException) {
                        throw e
                    } catch (e: PortalServerException) {
                        throw e
                    } catch (e: Exception) {
                        // flaky portal; keep trying
                    }
                    delay(400)
                }
                throw PortalServerException()
            }
        }

        /**
         * Circle-rate document list, same pinned-node retry. Token is
         * inside this form, so it is sent like a browser sends it.
         */
        suspend fun circleRateDocs(
            districtCode: String, sroCode: String, captcha: String,
            onAttempt: (Int) -> Unit = {}
        ): List<RateDoc> {
            if (checkCaptcha(captcha) == false) throw CaptchaWrongException()
            return withContext(Dispatchers.IO) {
                val fields = mapOf(
                    "districtCode" to districtCode,
                    "sroOfficeCode" to sroCode,
                    "enteredCaptcha" to captcha.trim(),
                    "struts.token.name" to "token",
                    "token" to token,
                    "action:getUploadRateListDocForUser" to "मूल्यांकन सूची देखें"
                )
                var rightNodeErrors = 0
                repeat(14) { attempt ->
                    onAttempt(attempt + 1)
                    try {
                        val resp = request("/getUploadedRateList", fields)
                        val html = resp.text
                        if (resp.code in 200..299 &&
                            !html.contains("Sorry for inconvenience")
                        ) {
                            if (html.contains("कैप्चा पुनः") ||
                                html.contains("कैप्चा अमान्य")
                            ) {
                                throw CaptchaWrongException()
                            }
                            return@withContext parseRateDocs(html)
                        }
                        if (resp.responseSid == pinnedSid) {
                            rightNodeErrors++
                            if (rightNodeErrors >= 3) {
                                throw PortalServerException()
                            }
                        }
                    } catch (e: CaptchaWrongException) {
                        throw e
                    } catch (e: PortalServerException) {
                        throw e
                    } catch (e: Exception) {
                        // keep trying
                    }
                    delay(400)
                }
                throw PortalServerException()
            }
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

    /**
     * Parses the circle-rate result table. Each data row carries a
     * hidden form (id getUploadDocN) with districtCode, sroOfficeCode
     * and uploadRateListDate; the अवधि end date is a hidden input in
     * the same row (blank = current list). There are no .pdf hrefs —
     * "प्रति देखें" is href="javascript:{}" submitting that form,
     * which is why the old link parser found nothing.
     */
    fun parseRateDocs(html: String): List<RateDoc> {
        val docs = mutableListOf<RateDoc>()
        val rowRegex = Regex("(?is)<tr[^>]*>(.*?)</tr>")
        fun hidden(row: String, name: String): String =
            Regex("""name="$name"\s+value="([^"]*)"""").find(row)
                ?.groupValues?.get(1)?.trim() ?: ""
        for (rowMatch in rowRegex.findAll(html)) {
            val row = rowMatch.groupValues[1]
            if (!row.contains("getUploadDoc")) continue
            val from = hidden(row, "uploadRateListDate")
            val to = hidden(row, "uploadRateListEndDate")
            val district = hidden(row, "districtCode")
            val sro = hidden(row, "sroOfficeCode")
            if (from.isBlank() || district.isBlank() || sro.isBlank()) continue
            val label = if (to.isBlank()) {
                "अवधि: $from से अब तक (वर्तमान सूची)"
            } else {
                "अवधि: $from से $to"
            }
            docs.add(RateDoc(label, district, sro, from, to))
        }
        if (docs.isNotEmpty()) {
            return docs.distinctBy { "${it.districtCode}|${it.sroCode}|${it.fromDate}" }
        }
        return parsePdfLinks(html)
    }

    /** Fallback for any direct PDF/download links on the page. */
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
            docs.add(
                RateDoc(
                    label = label.ifBlank { "मूल्यांकन सूची PDF" },
                    url = url
                )
            )
        }
        return docs.distinctBy { it.url }
    }

    /**
     * Downloads one rate-list PDF. The portal's प्रति देखें form POST
     * needs no session/captcha (verified live), so this is a plain
     * POST; retries cover the portal's flakiness. Returns the PDF
     * bytes and a file name.
     */
    suspend fun downloadRateDoc(doc: RateDoc): Pair<ByteArray, String> =
        withContext(Dispatchers.IO) {
            val client = SharedHttp.client(
                connectTimeoutSec = 15,
                readTimeoutSec = 120
            )
            var lastError: Exception? = null
            repeat(4) { attempt ->
                try {
                    val request = if (doc.fromDate.isNotBlank()) {
                        Request.Builder()
                            .url("$BASE/getUploadRateListDocAction")
                            .post(
                                FormBody.Builder()
                                    .add("districtCode", doc.districtCode)
                                    .add("sroOfficeCode", doc.sroCode)
                                    .add("uploadRateListDate", doc.fromDate)
                                    .build()
                            )
                            .header("Referer", "$BASE/getUploadedRateList")
                            .header("User-Agent", UA)
                            .build()
                    } else {
                        Request.Builder().url(doc.url)
                            .header("User-Agent", UA).build()
                    }
                    client.newCall(request).execute().use { response ->
                        val bytes = response.body?.bytes() ?: ByteArray(0)
                        val isPdf = bytes.size > 4 &&
                            bytes[0] == '%'.code.toByte() &&
                            bytes[1] == 'P'.code.toByte() &&
                            bytes[2] == 'D'.code.toByte() &&
                            bytes[3] == 'F'.code.toByte()
                        if (!response.isSuccessful || !isPdf) {
                            throw IllegalStateException(
                                "PDF nahi mila (HTTP ${response.code})"
                            )
                        }
                        val disposition = response.header("Content-Disposition") ?: ""
                        val serverName = Regex("""filename="?([^";]+)""")
                            .find(disposition)?.groupValues?.get(1)?.trim()
                        val fileName = (serverName?.takeIf { it.endsWith(".pdf", true) }
                            ?: "RateList_${doc.sroCode}_${doc.fromDate}.pdf")
                            .replace(Regex("[^A-Za-z0-9._-]"), "_")
                        return@withContext bytes to fileName
                    }
                } catch (e: Exception) {
                    lastError = e
                    if (attempt < 3) delay(700L * (attempt + 1))
                }
            }
            throw lastError ?: IllegalStateException("PDF download failed")
        }
}
