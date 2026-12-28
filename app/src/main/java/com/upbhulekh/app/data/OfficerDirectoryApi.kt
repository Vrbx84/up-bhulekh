package com.upbhulekh.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class OfficerContact(
    val name: String,
    val designation: String,
    val address: String,
    val phones: List<String>,
    val email: String
)

data class OfficerDirectoryResult(
    val districtSlug: String,
    val sourceUrl: String,
    val officers: List<OfficerContact>,
    val fetchedAtMs: Long,
    val fromCache: Boolean = false
)

/**
 * Native client for UP S3WaaS WordPress district contact directories (`*.nic.in`).
 *
 * Verified live 2026-12-27:
 *  - pratapgarh.nic.in/contact-directory/   -> 200 (Sl No | DESIGNATION | OFFICE ADDRESS | CONTACT NO)
 *  - prayagraj.nic.in/contact-directory/    -> 200 (S.No. | Officer | C.U.G. Mobile No. | Email Id.)
 *  - varanasi.nic.in/about-district/whos-who/ -> 200 (Name | Designation | Email | Address | Phone | Fax)
 *  - agra.nic.in/about-district/whos-who/   -> 200 (Name | Designation | Address | Phone)
 *
 * Because different UP districts publish their table under slightly different
 * S3WaaS slugs, [fetchDirectory] probes the candidate URLs in order and parses
 * the first valid officer table dynamically using header keywords.
 */
object OfficerDirectoryApi {
    private const val PREFS = "officer_dir_cache"
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36"

    private val client = SharedHttp.client(
        connectTimeoutSec = 10,
        readTimeoutSec = 18,
        retryOnConnectionFailure = true
    )

    fun districtSlug(district: District): String = when (district.english) {
        "Mahrajganj" -> "maharajganj"
        "Gautam Buddha Nagar" -> "gbnagar"
        else -> district.english.lowercase().filter { it in 'a'..'z' }
    }

    fun candidateUrls(slug: String): List<String> = listOf(
        "https://$slug.nic.in/contact-directory/",
        "https://$slug.nic.in/about-district/whos-who/",
        "https://$slug.nic.in/directory/",
        "https://$slug.nic.in/contact-us/"
    )

    suspend fun fetchDirectory(district: District): OfficerDirectoryResult =
        withContext(Dispatchers.IO) {
            val slug = districtSlug(district)
            val urls = candidateUrls(slug)
            var lastUrl = urls.first()
            for (url in urls) {
                lastUrl = url
                val html = tryFetch(url) ?: continue
                val officers = parseDirectoryHtml(html)
                if (officers.isNotEmpty()) {
                    return@withContext OfficerDirectoryResult(
                        districtSlug = slug,
                        sourceUrl = url,
                        officers = officers,
                        fetchedAtMs = System.currentTimeMillis(),
                        fromCache = false
                    )
                }
            }
            OfficerDirectoryResult(
                districtSlug = slug,
                sourceUrl = lastUrl,
                officers = emptyList(),
                fetchedAtMs = System.currentTimeMillis(),
                fromCache = false
            )
        }

    private fun tryFetch(url: String): String? = try {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept", "text/html,application/xhtml+xml")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string()
        }
    } catch (_: Exception) {
        null
    }

    /** Parses S3WaaS HTML tables into structured [OfficerContact] entries. */
    fun parseDirectoryHtml(html: String): List<OfficerContact> {
        val tableRe = Regex("(?is)<table\\b[^>]*>(.*?)</table>")
        val rowRe = Regex("(?is)<tr\\b[^>]*>(.*?)</tr>")
        val cellRe = Regex("(?is)<t[dh]\\b[^>]*>(.*?)</t[dh]>")

        val allOfficers = mutableListOf<OfficerContact>()

        for (tm in tableRe.findAll(html)) {
            val rows = rowRe.findAll(tm.groupValues[1]).map { rm ->
                cellRe.findAll(rm.groupValues[1])
                    .map { cleanCell(it.groupValues[1]) }
                    .toList()
            }.filter { cells -> cells.any { it.isNotBlank() } }.toList()

            if (rows.size < 2) continue

            val headerIdx = rows.indexOfFirst { row ->
                val joined = row.joinToString(" ").lowercase()
                joined.contains("designation") || joined.contains("officer") ||
                    joined.contains("contact") || joined.contains("phone") ||
                    joined.contains("mobile") || joined.contains("पदनाम") ||
                    joined.contains("अधिकारी")
            }
            if (headerIdx < 0) continue

            val headers = rows[headerIdx].map { it.lowercase() }
            val nameCol = headers.indexOfFirst {
                it.contains("name") || it.contains("officer") || it.contains("नाम") || it.contains("अधिकारी")
            }
            val desigCol = headers.indexOfFirst {
                it.contains("designation") || it.contains("post") || it.contains("पद")
            }
            val addrCol = headers.indexOfFirst {
                it.contains("address") || it.contains("office") || it.contains("पता") || it.contains("कार्यालय")
            }
            val phoneCol = headers.indexOfFirst {
                it.contains("contact") || it.contains("phone") || it.contains("mobile") ||
                    it.contains("c.u.g") || it.contains("cug") || it.contains("दूरभाष") ||
                    it.contains("मोबाइल") || it.contains("फ़ोन") || it.contains("फोन")
            }
            val emailCol = headers.indexOfFirst {
                it.contains("email") || it.contains("e-mail") || it.contains("ईमेल")
            }

            if (phoneCol < 0 && emailCol < 0 && desigCol < 0 && nameCol < 0) continue

            for (r in rows.drop(headerIdx + 1)) {
                val rawName = nameCol.takeIf { it in r.indices }?.let { r[it] }.orEmpty()
                val rawDesig = desigCol.takeIf { it in r.indices }?.let { r[it] }.orEmpty()
                val rawAddr = addrCol.takeIf { it in r.indices }?.let { r[it] }.orEmpty()
                val rawPhone = phoneCol.takeIf { it in r.indices }?.let { r[it] }.orEmpty()
                val rawEmail = emailCol.takeIf { it in r.indices }?.let { r[it] }.orEmpty()

                val name = rawName.ifBlank { rawDesig }
                val desig = if (rawName.isBlank()) "" else rawDesig
                val phones = extractPhones(rawPhone)
                val email = normalizeEmail(rawEmail)

                if (name.isBlank() && phones.isEmpty() && email.isBlank()) continue
                // Skip repeated header rows inside tbody
                if (name.equals("designation", ignoreCase = true) ||
                    name.equals("name", ignoreCase = true)
                ) continue

                allOfficers.add(
                    OfficerContact(
                        name = name,
                        designation = desig,
                        address = rawAddr,
                        phones = phones,
                        email = email
                    )
                )
            }
        }
        return allOfficers.distinctBy { "${it.name}|${it.designation}|${it.phones.joinToString(",")}|${it.email}" }
    }

    internal fun extractPhones(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        // Capture Indian mobile (10 digits) or landline patterns (e.g., 05342-220401, 220423)
        return Regex("""(?:\+91[\s-]?)?0?\d{2,5}[\s-]?\d{5,8}|\b\d{6,11}\b""")
            .findAll(raw)
            .map { m -> m.value.trim().replace(Regex("\\s+"), "") }
            .filter { it.count(Char::isDigit) >= 6 }
            .distinct()
            .toList()
    }

    internal fun normalizeEmail(raw: String): String {
        if (raw.isBlank()) return ""
        val decoded = raw
            .replace(Regex("""\s*\[\s*at\s*\]\s*""", RegexOption.IGNORE_CASE), "@")
            .replace(Regex("""\s*\[\s*dot\s*\]\s*""", RegexOption.IGNORE_CASE), ".")
            .replace(Regex("""\s*\(\s*at\s*\)\s*""", RegexOption.IGNORE_CASE), "@")
            .replace(Regex("""\s*\(\s*dot\s*\)\s*""", RegexOption.IGNORE_CASE), ".")
            .replace(Regex("\\s+"), "")
            .trim()
        return if (decoded.contains("@") && decoded.contains(".")) decoded else ""
    }

    private fun cleanCell(raw: String): String =
        raw.replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?i)<br\\s*/?>"), " / ")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&#160;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun saveCache(context: Context, result: OfficerDirectoryResult) {
        try {
            val arr = JSONArray()
            for (o in result.officers) {
                val pArr = JSONArray()
                o.phones.forEach { pArr.put(it) }
                arr.put(
                    JSONObject()
                        .put("name", o.name)
                        .put("designation", o.designation)
                        .put("address", o.address)
                        .put("phones", pArr)
                        .put("email", o.email)
                )
            }
            val obj = JSONObject()
                .put("slug", result.districtSlug)
                .put("sourceUrl", result.sourceUrl)
                .put("fetchedAtMs", result.fetchedAtMs)
                .put("officers", arr)
            val serialized = obj.toString()
            OnDemandCache.put("officers", "officers:${result.districtSlug.lowercase()}", serialized, context)
        } catch (_: Exception) {
            // Best-effort offline cache
        }
    }

    /** Clears only legacy `officer_dir_cache` SharedPreferences entries. */
    fun clearCache(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val count = prefs.all.size
        if (count > 0) {
            prefs.edit().clear().apply()
        }
        return count
    }

    fun loadCache(context: Context, slug: String): OfficerDirectoryResult? {
        val raw = OnDemandCache.get("officers:${slug.lowercase()}", context)?.payload
            ?: context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(slug, null)
            ?: return null
        return try {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("officers") ?: return null
            val list = List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val pArr = o.optJSONArray("phones")
                val phones = if (pArr != null) {
                    List(pArr.length()) { j -> pArr.optString(j) }
                } else emptyList()
                OfficerContact(
                    name = o.optString("name"),
                    designation = o.optString("designation"),
                    address = o.optString("address"),
                    phones = phones,
                    email = o.optString("email")
                )
            }
            if (list.isEmpty()) null else OfficerDirectoryResult(
                districtSlug = obj.optString("slug", slug),
                sourceUrl = obj.optString("sourceUrl"),
                officers = list,
                fetchedAtMs = obj.optLong("fetchedAtMs", 0L),
                fromCache = true
            )
        } catch (_: Exception) {
            null
        }
    }
}
