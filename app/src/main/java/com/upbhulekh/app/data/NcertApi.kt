package com.upbhulekh.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

data class NcertBook(
    val classValue: Int,
    val classLabel: String,
    val subject: String,
    val title: String,
    val bookCode: String,
    val startChapter: Int,
    val endChapter: Int
) {
    val prelimsPdfUrl: String get() = "https://ncert.nic.in/textbook/pdf/${bookCode}ps.pdf"
    val fullBookZipUrl: String get() = "https://ncert.nic.in/textbook/pdf/${bookCode}dd.zip"
    val portalUrl: String get() = "https://ncert.nic.in/textbook.php?$bookCode=$startChapter-$endChapter"

    fun chapterPdfUrl(chapter: Int): String =
        "https://ncert.nic.in/textbook/pdf/${bookCode}${chapter.toString().padStart(2, '0')}.pdf"
}

/**
 * Dynamic NCERT textbook catalog & direct PDF URL builder.
 *
 * Verified live 2026-12-27:
 *  - GET https://ncert.nic.in/textbook.php (621 KB) embeds all Class/Subject/Book
 *    mappings inside JS `change1(sind)`.
 *  - Verified PDF URLs return HTTP 200 (application/pdf):
 *      Prelims:  https://ncert.nic.in/textbook/pdf/{bookCode}ps.pdf
 *      Chapter:  https://ncert.nic.in/textbook/pdf/{bookCode}{01..N}.pdf
 *      Full ZIP: https://ncert.nic.in/textbook/pdf/{bookCode}dd.zip
 *
 * Never bundles or re-hosts NCERT PDFs — opens them directly from ncert.nic.in.
 */
object NcertApi {
    const val PORTAL_URL = "https://ncert.nic.in/textbook.php"
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36"

    private val client = SharedHttp.client(
        connectTimeoutSec = 15,
        readTimeoutSec = 30,
        retryOnConnectionFailure = true
    )

    @Volatile private var cachedCatalog: List<NcertBook>? = null

    private val classLabels = mapOf(
        1 to "Class I", 2 to "Class II", 3 to "Class III", 4 to "Class IV",
        5 to "Class V", 6 to "Class VI", 7 to "Class VII", 8 to "Class VIII",
        9 to "Class IX", 10 to "Class X", 11 to "Class XI", 12 to "Class XII",
        13 to "Class XI & XII Combined", 14 to "Vocational"
    )

    suspend fun fetchCatalog(forceRefresh: Boolean = false): List<NcertBook> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) cachedCatalog?.let { return@withContext it }
            val req = Request.Builder()
                .url(PORTAL_URL)
                .header("User-Agent", UA)
                .header("Accept", "text/html,application/xhtml+xml")
                .build()
            val html = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            val parsed = parseTextbookCatalog(html)
            if (parsed.isNotEmpty()) cachedCatalog = parsed
            parsed
        }

    /** Strips JS line comments (`//...`) and block comments (`/*...*/`) safely. */
    private fun stripJsComments(js: String): String {
        val noBlock = Regex("""/\*[\s\S]*?\*/""").replace(js, "")
        return noBlock.lines().joinToString("\n") { line ->
            val idx = line.indexOf("//")
            if (idx >= 0 && !line.contains("://")) line.substring(0, idx) else line
        }
    }

    /**
     * Parses NCERT `textbook.php` `function change1(sind)` JS block into [NcertBook] items.
     */
    fun parseTextbookCatalog(html: String): List<NcertBook> {
        val startIdx = html.indexOf("function change1(")
        if (startIdx < 0) return emptyList()
        val endIdx = html.indexOf("</script>", startIdx).takeIf { it > startIdx } ?: html.length
        val cleanJs = stripJsComments(html.substring(startIdx, endIdx))

        val condRe = Regex(
            """if\s*\(\s*\(document\.test\.tclass\.value\s*==\s*(\d+)\)\s*&&\s*\(document\.test\.tsubject\.options\[sind\]\.text\s*==\s*"([^"]+)"\)\s*\)"""
        )
        val textRe = Regex("""document\.test\.tbook\.options\[(\d+)\]\.text\s*=\s*"([^"]*)"""")
        val valueRe = Regex("""document\.test\.tbook\.options\[(\d+)\]\.value\s*=\s*"textbook\.php\?([a-zA-Z0-9]+)=(\d+)-(\d+)"""")

        val matches = condRe.findAll(cleanJs).toList()
        val books = mutableListOf<NcertBook>()

        for (i in matches.indices) {
            val m = matches[i]
            val classVal = m.groupValues[1].toIntOrNull() ?: continue
            val subject = m.groupValues[2].trim()
            val blockStart = m.range.last + 1
            val blockEnd = if (i + 1 < matches.size) matches[i + 1].range.first else cleanJs.length
            val block = cleanJs.substring(blockStart, blockEnd)

            val titles = mutableMapOf<Int, String>()
            for (tm in textRe.findAll(block)) {
                val idx = tm.groupValues[1].toIntOrNull() ?: continue
                if (idx == 0) continue
                val t = tm.groupValues[2].trim()
                if (t.isNotEmpty() && !t.startsWith("..")) titles[idx] = t
            }
            for (vm in valueRe.findAll(block)) {
                val idx = vm.groupValues[1].toIntOrNull() ?: continue
                val title = titles[idx] ?: continue
                val code = vm.groupValues[2].trim()
                val startCh = vm.groupValues[3].toIntOrNull() ?: 0
                val endCh = vm.groupValues[4].toIntOrNull() ?: continue
                if (endCh <= 0) continue
                books.add(
                    NcertBook(
                        classValue = classVal,
                        classLabel = classLabels[classVal] ?: "Class $classVal",
                        subject = subject,
                        title = title,
                        bookCode = code,
                        startChapter = startCh,
                        endChapter = endCh
                    )
                )
            }
        }
        return books.distinctBy { "${it.classValue}|${it.subject}|${it.bookCode}" }
    }
}
