package com.upbhulekh.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.Request

/** One option of a portal <select> (value sent back + Hindi label shown). */
data class VaadOption(val value: String, val label: String, val selected: Boolean = false)

/** One result-grid row: cell texts + optional case-detail link. */
data class VaadRow(val cells: List<String>, val detailUrl: String?)

/**
 * Parsed search result. [headers] labels the cells when the grid has a
 * header row; [totalText] is the portal's "कुल प्रविष्टियाँ : N" line;
 * [message] is a portal message (e.g. वाद संख्या मौजूद नहीं है) or, when no
 * grid was found, the cleaned page text as a fallback.
 */
data class VaadResult(
    val headers: List<String>,
    val rows: List<VaadRow>,
    val totalText: String?,
    val message: String?
)

/** Cleaned case-detail page: label/value pairs plus full plain text. */
data class VaadDetail(
    val pairs: List<Pair<String, String>>,
    val text: String
)

/**
 * vaad.up.gov.in (RCCMS revenue court) native client.
 *
 * The portal is ASP.NET WebForms with NO captcha. Every search is a
 * form postback: echo back all hidden fields (__VIEWSTATE,
 * __EVENTVALIDATION, __PREVIOUSPAGE, ...) plus the visible fields.
 * Cascading dropdowns post back with __EVENTTARGET set to the changed
 * control's UniqueID (ctl00$...$ddl_district) and the current value of
 * EVERY select on the form.
 *
 * Transport quirk (proven live): responses are often truncated or
 * empty, so each request is retried identically up to 10 times and
 * only a reply containing </html> is accepted. One cookie jar per
 * session; a fresh session per screen/search flow.
 */
object VaadApi {
    private const val BASE = "https://vaad.up.gov.in/"
    private const val P = "ctl00\$ContentPlaceHolder_revcourt\$"
    private const val Q = P + "loc_Details_ltrl\$"

    const val MODE_CASE = 0
    const val MODE_GATA = 1
    const val MODE_PARTY = 2

    // Party-wise search levels shown in the UI: value -> Hindi label.
    // (Portal also has 4..7 for higher courts; tehsil-level is enough.)
    val PARTY_LEVELS = listOf(
        VaadOption("1", "मण्डल स्तर"),
        VaadOption("2", "जनपद स्तर"),
        VaadOption("3", "तहसील स्तर")
    )
    // Radio DOM order on the page; postback target index comes from this.
    private val RADIO_DOM_ORDER = listOf("4", "5", "6", "7", "1", "2", "3")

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

        /** Last full page received; hidden fields are read from it. */
        private var page: String = ""
        private var pageUrl: String = BASE

        /**
         * Placeholder ("चुनें") value of each select as last rendered.
         * These differ per level and change after a cascade (gata
         * pargana/village start at "-1", party court starts at ""
         * then becomes "0"). Resetting a deeper level to an invented
         * value ("0") makes the portal throw its "Something Bad
         * Happened" page — verified live 2026-12-20 — so resets must
         * echo the rendered placeholder exactly, like a browser.
         */
        private val placeholders = mutableMapOf<String, String>()

        private fun notePlaceholders(html: String, names: Collection<String>) {
            for (name in names) {
                selectOptions(html, name).firstOrNull()?.let {
                    placeholders[name] = it.value
                }
            }
        }

        private fun placeholder(name: String, fallback: String): String =
            placeholders[name] ?: fallback

        // Current selections, echoed on every postback exactly as the
        // browser would send them (including "" for an unpopulated
        // court dropdown — substituting "0" breaks the portal).
        private val gataSel = linkedMapOf(
            P + "ddl_district" to "0",
            P + "ddl_tehsil" to "0",
            P + "ddl_pargana" to "0",
            P + "ddl_village" to "0"
        )
        private var partyLevel = "3"
        private val partySel = linkedMapOf(
            Q + "dropdown_mandal" to "0",
            Q + "dropdown_dist" to "0",
            Q + "DropDown_Tehsil" to "0",
            Q + "Dropdown_Court" to ""
        )

        /**
         * One HTTP request with the portal's truncation workaround:
         * retry the identical request up to 10 times, accept only a
         * complete HTML page (contains </html>).
         */
        private suspend fun request(url: String, fields: Map<String, String>?): String =
            withContext(Dispatchers.IO) {
                var lastError: Exception? = null
                repeat(10) { attempt ->
                    try {
                        val builder = Request.Builder()
                            .url(url)
                            .header(
                                "User-Agent",
                                "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 " +
                                    "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
                            )
                            .header("Accept", "text/html,application/xhtml+xml")
                            .header("Accept-Language", "hi-IN,hi;q=0.9,en;q=0.8")
                            .header("Referer", BASE)
                        if (fields != null) {
                            val body = FormBody.Builder()
                            for ((k, v) in fields) body.add(k, v)
                            builder.post(body.build())
                        }
                        client.newCall(builder.build()).execute().use { resp ->
                            val text = resp.body?.string().orEmpty()
                            // The portal's error page is complete HTML
                            // too; accepting it would poison the
                            // viewstate chain and stick the screen.
                            if (resp.isSuccessful &&
                                text.contains("</html>", ignoreCase = true) &&
                                !text.contains("Something Bad Happened")
                            ) {
                                page = text
                                pageUrl = url
                                return@withContext text
                            }
                            if (!resp.isSuccessful) {
                                lastError = IllegalStateException("HTTP ${resp.code}")
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                    }
                    if (attempt < 9) delay(600)
                }
                throw lastError ?: IllegalStateException("vaad portal empty reply")
            }

        /** Hidden fields of the current page + overrides, browser-style. */
        private fun formFields(overrides: Map<String, String>): Map<String, String> {
            val fields = LinkedHashMap(hiddenFields(page))
            // WebForms always posts these even when rendered empty/absent.
            fields.putIfAbsent("__EVENTTARGET", "")
            fields.putIfAbsent("__EVENTARGUMENT", "")
            fields.putAll(overrides)
            return fields
        }

        /** The page's submit button (name to value), if it renders one. */
        private fun submitButton(): Pair<String, String> =
            findSubmitButton(page) ?: (P + "btn_submit" to "प्रदर्शित करें")

        // ---------- 1) case-number search ----------

        suspend fun searchByCaseNo(caseNo: String): VaadResult {
            val cleanCase = caseNo.trim()
            val cacheKey = "vaad_case:${cleanCase.lowercase()}"
            return try {
                request(BASE + "Search_CaseAutoNo.aspx", null)
                val (btnName, btnValue) = submitButton()
                val html = request(
                    BASE + "Search_CaseAutoNo.aspx",
                    formFields(
                        mapOf(
                            "__EVENTTARGET" to "",
                            "__EVENTARGUMENT" to "",
                            P + "txt_autono" to cleanCase,
                            P + "hdn_autono" to "",
                            btnName to btnValue
                        )
                    )
                )
                val parsed = parseResult(html)
                if (parsed.rows.isNotEmpty()) {
                    OnDemandCache.put("vaad", cacheKey, html)
                }
                parsed
            } catch (e: Exception) {
                val cached = OnDemandCache.get(cacheKey)
                if (cached != null) runCatching { parseResult(cached.payload) }.getOrElse { throw e }
                else throw e
            }
        }

        // ---------- 2) gata-wise search ----------

        /** Opens the gata page, returns district options. */
        suspend fun startGata(): List<VaadOption> {
            val html = request(BASE + "Search_Gata_Wise.aspx", null)
            notePlaceholders(html, gataSel.keys)
            for (name in gataSel.keys) {
                gataSel[name] = selectedValue(selectOptions(html, name))
            }
            val districts = realOptions(selectOptions(html, P + "ddl_district"))
            if (districts.isEmpty()) throw IllegalStateException("district list empty")
            return districts
        }

        /**
         * Cascade step: [level] 0=district 1=tehsil 2=pargana 3=village.
         * Posts back with the changed select as __EVENTTARGET and
         * returns the NEXT level's options (empty for village).
         */
        suspend fun gataCascade(level: Int, value: String): List<VaadOption> {
            val names = gataSel.keys.toList()
            gataSel[names[level]] = value
            // Deeper levels reset to their RENDERED placeholder
            // values (pargana/village are "-1", not "0").
            for (i in level + 1 until names.size) {
                gataSel[names[i]] = placeholder(names[i], gataSel[names[i]] ?: "0")
            }
            val overrides = LinkedHashMap<String, String>()
            overrides["__EVENTTARGET"] = names[level]
            overrides["__EVENTARGUMENT"] = ""
            overrides.putAll(gataSel)
            overrides[P + "txt_gata_sankhya"] = ""
            val html = request(BASE + "Search_Gata_Wise.aspx", formFields(overrides))
            notePlaceholders(html, names)
            // Keep exact selected values the portal rendered back.
            for (name in names) {
                val opts = selectOptions(html, name)
                if (opts.isNotEmpty()) gataSel[name] = selectedValue(opts)
            }
            if (level >= 3) return emptyList()
            val next = realOptions(selectOptions(html, names[level + 1]))
            if (next.isEmpty()) throw IllegalStateException("cascade list empty")
            return next
        }

        /** Village choice needs no postback; the search post carries it. */
        fun setGataVillage(value: String) {
            gataSel[P + "ddl_village"] = value
        }

        suspend fun searchByGata(gataNo: String): VaadResult {
            val (btnName, btnValue) = submitButton()
            val overrides = LinkedHashMap<String, String>()
            overrides["__EVENTTARGET"] = ""
            overrides["__EVENTARGUMENT"] = ""
            overrides.putAll(gataSel)
            overrides[P + "txt_gata_sankhya"] = gataNo.trim()
            overrides[btnName] = btnValue
            val html = request(BASE + "Search_Gata_Wise.aspx", formFields(overrides))
            return parseResult(html)
        }

        // ---------- 3) party-wise search ----------

        /**
         * Opens the party page at [level] (1/2/3, default tehsil) and
         * returns mandal options + case-year options.
         */
        suspend fun startParty(level: String = "3"): Pair<List<VaadOption>, List<VaadOption>> {
            request(BASE + "Search_Party_Wise.aspx", null)
            val html = partyPostback(
                target = Q + "Checkbox_Select_Level\$" + RADIO_DOM_ORDER.indexOf(level),
                level = level
            )
            val years = selectOptions(html, P + "dropdown_caseyear")
                .map { if (it.value == "0") VaadOption("0", "सभी वर्ष") else it }
            val mandals = realOptions(selectOptions(html, Q + "dropdown_mandal"))
            if (mandals.isEmpty()) throw IllegalStateException("mandal list empty")
            return mandals to years
        }

        /** Level change postback; returns fresh mandal options. */
        suspend fun partyLevelChange(level: String): List<VaadOption> {
            for (name in partySel.keys) {
                partySel[name] = placeholder(name, partySel[name] ?: "0")
            }
            val html = partyPostback(
                target = Q + "Checkbox_Select_Level\$" + RADIO_DOM_ORDER.indexOf(level),
                level = level
            )
            val mandals = realOptions(selectOptions(html, Q + "dropdown_mandal"))
            if (mandals.isEmpty()) throw IllegalStateException("mandal list empty")
            return mandals
        }

        /**
         * Cascade step: [level] 0=mandal 1=district 2=tehsil 3=court.
         * Returns the NEXT level's options (empty for court).
         */
        suspend fun partyCascade(level: Int, value: String): List<VaadOption> {
            val names = partySel.keys.toList()
            partySel[names[level]] = value
            // Reset deeper levels to their rendered placeholders
            // (court is "" initially, "0" after a cascade — sending
            // the wrong one breaks the portal, verified live).
            for (i in level + 1 until names.size) {
                partySel[names[i]] = placeholder(names[i], partySel[names[i]] ?: "0")
            }
            val html = partyPostback(target = names[level], level = partyLevel)
            for (name in names) {
                val opts = selectOptions(html, name)
                if (opts.isNotEmpty()) partySel[name] = selectedValue(opts)
            }
            if (level >= 3) return emptyList()
            val next = realOptions(selectOptions(html, names[level + 1]))
            if (next.isEmpty()) throw IllegalStateException("cascade list empty")
            return next
        }

        /** Court choice needs no postback; the search post carries it. */
        fun setPartyCourt(value: String) {
            partySel[Q + "Dropdown_Court"] = value
        }

        suspend fun searchByParty(
            petType: String, // "P" = वादी, "R" = प्रतिवादी
            caseYear: String,
            name: String
        ): VaadResult {
            val (btnName, btnValue) = submitButton()
            val overrides = partyFields(partyLevel)
            overrides["__EVENTTARGET"] = ""
            overrides["__EVENTARGUMENT"] = ""
            overrides[P + "pet_type"] = petType
            overrides[P + "dropdown_caseyear"] = caseYear
            overrides[P + "txtname"] = name.trim()
            overrides[btnName] = btnValue
            val html = request(BASE + "Search_Party_Wise.aspx", formFields(overrides))
            return parseResult(html)
        }

        private fun partyFields(level: String): LinkedHashMap<String, String> {
            val fields = LinkedHashMap<String, String>()
            fields[Q + "Checkbox_Select_Level"] = level
            fields.putAll(partySel)
            fields[P + "pet_type"] = "P"
            fields[P + "dropdown_caseyear"] = "0"
            fields[P + "txtname"] = ""
            return fields
        }

        private suspend fun partyPostback(target: String, level: String): String {
            partyLevel = level
            val overrides = partyFields(level)
            overrides["__EVENTTARGET"] = target
            overrides["__EVENTARGUMENT"] = ""
            val html = request(BASE + "Search_Party_Wise.aspx", formFields(overrides))
            notePlaceholders(html, partySel.keys)
            // Keep exact selected values the portal rendered back
            // (notably "" for Dropdown_Court before it is populated).
            for (name in partySel.keys) {
                val opts = selectOptions(html, name)
                if (opts.isNotEmpty()) partySel[name] = selectedValue(opts)
            }
            return html
        }

        // ---------- 4) case detail ----------

        suspend fun caseDetail(detailUrl: String): VaadDetail {
            val url = when {
                detailUrl.startsWith("http", ignoreCase = true) -> detailUrl
                detailUrl.startsWith("/") -> "https://vaad.up.gov.in$detailUrl"
                else -> BASE + detailUrl
            }
            val html = request(url, null)
            return parseDetail(html)
        }
    }

    // ---------- HTML parsing (regex, no extra dependency) ----------

    private val INPUT_TAG = Regex("""<input\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val ATTR = Regex("""(\w[\w-]*)\s*=\s*("[^"]*"|'[^']*'|[^\s>]+)""")
    private val SCRIPT_STYLE = Regex(
        """<(script|style)\b.*?</\1>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val TAG = Regex("""<[^>]+>""")
    private val DETAIL_HREF = Regex(
        """href\s*=\s*["']([^"']*case_all_detail\.aspx[^"']*)["']""",
        RegexOption.IGNORE_CASE
    )
    private val TOTAL = Regex("""कुल\s*प्रविष्टि[याँ]*\s*[:\-]?\s*(\d+)""")

    private fun attrs(tag: String): Map<String, String> =
        ATTR.findAll(tag).associate { m ->
            m.groupValues[1].lowercase() to
                m.groupValues[2].trim('"', '\'')
        }

    /** All hidden inputs of the page, name -> value, in page order. */
    fun hiddenFields(html: String): Map<String, String> {
        val fields = LinkedHashMap<String, String>()
        for (m in INPUT_TAG.findAll(html)) {
            val a = attrs(m.value)
            if (a["type"]?.equals("hidden", ignoreCase = true) == true) {
                val name = a["name"] ?: continue
                fields[name] = decodeEntities(a["value"].orEmpty())
            }
        }
        return fields
    }

    /** First submit button that looks like the search button. */
    fun findSubmitButton(html: String): Pair<String, String>? {
        var fallback: Pair<String, String>? = null
        for (m in INPUT_TAG.findAll(html)) {
            val a = attrs(m.value)
            if (a["type"]?.equals("submit", ignoreCase = true) != true) continue
            val name = a["name"] ?: continue
            val pair = name to decodeEntities(a["value"].orEmpty())
            val lower = name.lowercase()
            if ("btn_submit" in lower || "btn_search" in lower ||
                "btn_show" in lower || "btn_display" in lower
            ) return pair
            if (fallback == null && "btn" in lower) fallback = pair
        }
        return fallback
    }

    /** Options of the <select> with the given UniqueID name. */
    fun selectOptions(html: String, selectName: String): List<VaadOption> {
        val selectRegex = Regex(
            """<select\b[^>]*\bname\s*=\s*["']${Regex.escape(selectName)}["'][^>]*>(.*?)</select>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val body = selectRegex.find(html)?.groupValues?.get(1) ?: return emptyList()
        val optionRegex = Regex(
            """<option\b([^>]*)>(.*?)</option>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        return optionRegex.findAll(body).map { m ->
            val a = attrs("<option" + m.groupValues[1] + ">")
            val label = cleanText(m.groupValues[2])
            VaadOption(
                decodeEntities(a["value"] ?: label), label,
                selected = a.containsKey("selected") ||
                    Regex("""\bselected(?:\s*=\s*(?:"selected"|'selected'|selected))?(?=\s|$|/)""", RegexOption.IGNORE_CASE)
                        .containsMatchIn(m.groupValues[1])
            )
        }.toList()
    }

    /** Value rendered as selected (else the first option, as browsers do). */
    private fun selectedValue(options: List<VaadOption>): String =
        (options.firstOrNull { it.selected } ?: options.firstOrNull())?.value ?: ""

    /** Options minus placeholders (value 0/blank or "चुनें/Select" label). */
    private fun realOptions(options: List<VaadOption>): List<VaadOption> =
        options.filter {
            it.value.isNotBlank() && it.value != "0" &&
                !it.label.contains("चुनें") && !it.label.contains("चुने") &&
                !it.label.contains("Select", ignoreCase = true)
        }

    fun decodeEntities(text: String): String {
        var s = text
            .replace("&nbsp;", " ")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
        s = Regex("""&#(\d+);""").replace(s) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
        }
        s = Regex("""&#x([0-9a-fA-F]+);""").replace(s) { m ->
            m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
        }
        return s.replace("&amp;", "&")
    }

    /** Tag-stripped single-line text. */
    fun cleanText(fragment: String): String =
        decodeEntities(TAG.replace(SCRIPT_STYLE.replace(fragment, " "), " "))
            .replace(Regex("""\s+"""), " ")
            .trim()

    /** Tag-stripped text keeping line structure (br/tr/p/div breaks). */
    fun cleanLines(html: String): String {
        var s = SCRIPT_STYLE.replace(html, " ")
        s = Regex("""(?i)<br\s*/?>""").replace(s, "\n")
        s = Regex("""(?i)</(tr|p|div|li|h[1-6]|table)>""").replace(s, "\n")
        s = Regex("""(?i)</t[dh]>""").replace(s, "  ")
        s = decodeEntities(TAG.replace(s, ""))
        return s.lines()
            .map { it.replace(Regex("""[ \t]+"""), " ").trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    /**
     * Fragment of the table whose opening tag starts at [start],
     * honouring nested tables.
     */
    private fun tableFragment(html: String, start: Int): String {
        val tagRegex = Regex("""<table\b|</table>""", RegexOption.IGNORE_CASE)
        var depth = 0
        for (m in tagRegex.findAll(html, start)) {
            if (m.value.startsWith("</")) {
                depth--
                if (depth == 0) return html.substring(start, m.range.last + 1)
            } else depth++
        }
        return html.substring(start)
    }

    /** The result grid: table with a Grid/DBGrid id, else the table
     *  holding case-detail links, else null. */
    private fun gridFragment(html: String): String? {
        val gridTable = Regex(
            """<table\b[^>]*\bid\s*=\s*["'][^"']*(?:DBGrid|Grid)[^"']*["'][^>]*>""",
            RegexOption.IGNORE_CASE
        ).find(html)
        if (gridTable != null) return tableFragment(html, gridTable.range.first)
        // Fallback: first table that contains a case-detail link.
        val tableStart = Regex("""<table\b[^>]*>""", RegexOption.IGNORE_CASE)
        for (m in tableStart.findAll(html)) {
            val fragment = tableFragment(html, m.range.first)
            if (DETAIL_HREF.containsMatchIn(fragment)) return fragment
        }
        return null
    }

    fun parseResult(html: String): VaadResult {
        val text = cleanLines(html)
        val total = TOTAL.find(text)?.let { "कुल प्रविष्टियाँ : ${it.groupValues[1]}" }
        if (text.contains("वाद संख्या मौजूद नहीं है")) {
            return VaadResult(emptyList(), emptyList(), total, "वाद संख्या मौजूद नहीं है")
        }
        val grid = gridFragment(html)
        if (grid == null) {
            // No grid: show the meaningful page text (drop portal chrome
            // lines) so the user still sees whatever the portal said.
            val body = meaningfulText(text)
            return VaadResult(
                emptyList(), emptyList(), total,
                body.ifBlank { "कोई वाद नहीं मिला।" }
            )
        }
        val rowRegex = Regex(
            """<tr\b[^>]*>(.*?)</tr>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val cellRegex = Regex(
            """<t[dh]\b[^>]*>(.*?)</t[dh]>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        var headers: List<String> = emptyList()
        val rows = mutableListOf<VaadRow>()
        for (rowMatch in rowRegex.findAll(grid)) {
            val rowHtml = rowMatch.groupValues[1]
            val cells = cellRegex.findAll(rowHtml)
                .map { cleanText(it.groupValues[1]) }.toList()
            if (cells.isEmpty() || cells.all { it.isBlank() }) continue
            val detailUrl = DETAIL_HREF.find(rowHtml)?.groupValues?.get(1)
                ?.let { decodeEntities(it) }
            val joined = cells.joinToString(" ")
            if (joined.contains("कुल प्रविष्टि")) continue
            // Pager row: single cell of page numbers / ellipses.
            if (cells.size == 1 && detailUrl == null &&
                cells[0].replace(Regex("""[\d\s.…]+"""), "").isEmpty()
            ) continue
            val isHeaderRow = rowHtml.contains("<th", ignoreCase = true) ||
                (headers.isEmpty() && rows.isEmpty() && detailUrl == null &&
                    cells.size >= 3 && cells.none { it.any(Char::isDigit) })
            if (isHeaderRow && headers.isEmpty()) {
                headers = cells
                continue
            }
            rows.add(VaadRow(cells, detailUrl))
        }
        val message = when {
            rows.isNotEmpty() -> null
            text.contains("कोई") && (text.contains("नहीं") || text.contains("उपलब्ध नहीं")) ->
                meaningfulText(text).lineSequence()
                    .firstOrNull { it.contains("नहीं") } ?: "कोई वाद नहीं मिला।"
            else -> "कोई वाद नहीं मिला।"
        }
        return VaadResult(headers, rows, total, message)
    }

    fun parseDetail(html: String): VaadDetail {
        val rowRegex = Regex(
            """<tr\b[^>]*>(.*?)</tr>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val cellRegex = Regex(
            """<t[dh]\b[^>]*>(.*?)</t[dh]>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val pairs = mutableListOf<Pair<String, String>>()
        for (rowMatch in rowRegex.findAll(html)) {
            val cells = cellRegex.findAll(rowMatch.groupValues[1])
                .map { cleanText(it.groupValues[1]) }
                .filter { it.isNotBlank() }
                .toList()
            if (cells.size == 2) {
                val (label, value) = cells
                if (label.length in 2..80 && value.isNotBlank() &&
                    pairs.lastOrNull() != (label to value)
                ) pairs.add(label.trimEnd(':').trim() to value)
            }
        }
        return VaadDetail(pairs.take(200), meaningfulText(cleanLines(html)))
    }

    /** Drops portal header/footer chrome lines from cleaned text. */
    private fun meaningfulText(text: String): String {
        val chrome = listOf(
            "राजस्व परिषद", "उत्तर प्रदेश", "Revenue Council", "Home", "मुख्य पृष्ठ",
            "Copyright", "सर्वाधिकार", "NIC", "Last Updated", "अंतिम अद्यतन"
        )
        val lines = text.lines().filter { line ->
            line.length > 2 && chrome.none { line == it || line.startsWith("$it ") && line.length < 60 }
        }
        return lines.joinToString("\n").trim()
    }
}
