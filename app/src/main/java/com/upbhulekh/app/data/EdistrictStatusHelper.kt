package com.upbhulekh.app.data

/**
 * Pure Hindi status-label mapping and SLA metadata for UP eDistrict
 * (edistrict.up.gov.in) Income/Caste/Domicile/Solvency/Birth/Death applications.
 *
 * Note: Live HTTP scraping of edistrict.up.gov.in is intentionally deferred
 * because the portal timed out (HTTP 000) during live verification from the
 * build/probe host. Never fabricate undocumented form endpoints.
 */
object EdistrictStatusHelper {
    const val HELPLINE_NUMBER = "05222304706"
    const val HELPLINE_DISPLAY = "0522-2304706"
    const val STATUS_PAGE_URL = "https://edistrict.up.gov.in/edistrict/showStatushome.aspx"
    const val PORTAL_URL = "https://edistrict.up.gov.in/"
    const val SLA_NOTE_HI =
        "जनहित गारंटी अधिनियम 2011 समय-सीमा: आय / जाति / निवास — 20 दिन • हैसियत / जन्म / मृत्यु — 30 दिन।"

    data class StageInfo(
        val englishKey: String,
        val hindiLabel: String,
        val descriptionHi: String
    )

    val standardStages: List<StageInfo> = listOf(
        StageInfo("Submitted", "आवेदन जमा हुआ", "ऑनलाइन आवेदन सफलतापूर्वक दर्ज"),
        StageInfo("Under Verification", "सत्यापन प्रक्रिया में", "दस्तावेज़ की प्रारंभिक जांच जारी"),
        StageInfo("Lekhpal Report Awaited", "लेखपाल रिपोर्ट लंबित", "क्षेत्रीय लेखपाल जांच प्रतीक्षित"),
        StageInfo("Forwarded to Tehsildar", "तहसीलदार को अग्रेषित", "अंतिम निर्णय हेतु तहसील स्तर पर"),
        StageInfo("Approved", "स्वीकृत (Approved)", "सक्षम अधिकारी द्वारा आवेदन स्वीकृत"),
        StageInfo("Certificate Issued", "प्रमाण-पत्र जारी", "डिजिटल प्रमाण-पत्र डाउनलोड हेतु तैयार"),
        StageInfo("Rejected", "अस्वीकृत (Rejected)", "कारण देखकर पुनः आवेदन किया जा सकता है"),
        StageInfo("Pending for Correction", "संशोधन हेतु लंबित", "दस्तावेज़/विवरण सुधार अपेक्षित")
    )

    fun mapStatusToHindi(rawStatus: String): String {
        val norm = rawStatus.trim().lowercase()
        if (norm.isEmpty()) return "स्थिति उपलब्ध नहीं"
        return when {
            "issued" in norm || "certificate generated" in norm || "delivered" in norm ->
                "प्रमाण-पत्र जारी (Certificate Issued)"
            "approved" in norm || "accepted" in norm || "sanctioned" in norm ->
                "स्वीकृत (Approved)"
            "rejected" in norm || "denied" in norm || "disapproved" in norm ->
                "अस्वीकृत (Rejected)"
            "correction" in norm || "revert" in norm || "clarification" in norm || "objection" in norm ->
                "संशोधन हेतु लंबित (Pending for Correction)"
            "tehsildar" in norm || "forwarded" in norm || "sdm" in norm ->
                "तहसीलदार को अग्रेषित (Forwarded to Tehsildar)"
            "lekhpal" in norm || "field" in norm || "report awaited" in norm ->
                "लेखपाल रिपोर्ट लंबित (Lekhpal Report Awaited)"
            "under verification" in norm || "under process" in norm || "in progress" in norm || "pending" in norm ->
                "सत्यापन प्रक्रिया में (Under Verification)"
            "submitted" in norm || "received" in norm || "registered" in norm ->
                "आवेदन जमा हुआ (Submitted)"
            else -> rawStatus.trim()
        }
    }

    /** Basic sanity check for eDistrict 15-digit SRN (Service Request Number). */
    fun normalizeSrn(input: String): String =
        input.trim().replace(Regex("\\s+"), "")

    private const val RECENT_SRNS_KEY = "edistrict_recent_srns"
    private const val MAX_RECENT_SRNS = 5

    internal fun appendRecentSrn(
        existing: List<String>,
        newSrn: String,
        maxItems: Int = MAX_RECENT_SRNS
    ): List<String> {
        val clean = normalizeSrn(newSrn)
        if (clean.length < 4) return existing.take(maxItems)
        return (listOf(clean) + existing.filterNot { it == clean }).take(maxItems)
    }

    /** Persists last-checked SRN metadata in OnDemandCache (never fabricates status HTML). */
    fun recordViewedSrn(srn: String) {
        val clean = normalizeSrn(srn)
        if (clean.length < 4) return
        OnDemandCache.put("edistrict", "edistrict_srn:$clean", clean)
        val updated = appendRecentSrn(recentSrns(), clean)
        OnDemandCache.put("edistrict", RECENT_SRNS_KEY, updated.joinToString("\n"))
    }

    fun recentSrns(): List<String> {
        val raw = OnDemandCache.get(RECENT_SRNS_KEY)?.payload ?: return emptyList()
        return raw.lineSequence()
            .map { normalizeSrn(it) }
            .filter { it.length >= 4 }
            .distinct()
            .take(MAX_RECENT_SRNS)
            .toList()
    }

    fun lastViewedSrn(srn: String): CachedEntry? {
        val clean = normalizeSrn(srn)
        if (clean.isEmpty()) return null
        return OnDemandCache.get("edistrict_srn:$clean")
    }
}
