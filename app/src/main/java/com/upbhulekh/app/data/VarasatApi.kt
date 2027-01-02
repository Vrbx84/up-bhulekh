package com.upbhulekh.app.data

import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class VarasatApplication(
    val caseNo: String,
    val district: String,
    val tehsil: String,
    val village: String,
    val lekhpalName: String,
    val entryDate: String,
    val applicantName: String,
    val applicantRelationType: String,
    val applicantFatherName: String,
    val applicantMobile: String,
    val applicantAddress: String,
    val statusText: String,
    val statusCode: String,
    val gender: String,
    val khatedarType: String,
    val deceasedName: String,
    val khatedarDateLabel: String,
    val deathDate: String,
    val khatedarFatherLabel: String,
    val deceasedFatherName: String,
    val propertySource: String,
    val deceasedMandal: String,
    val deceasedDistrict: String,
    val deceasedTehsil: String,
    val deceasedAddress: String,
    val lekhpalStatus: String,
    val riStatus: String,
    val disputeReason: String,
    val rejectId: String,
    val rejectDate: String,
    val rejectCaseNo: String,
    val rejectReason: String
)

data class VarasatGata(
    val villageName: String,
    val villageCode: String,
    val khataNo: String,
    val gataNo: String,
    val partyName: String,
    val fatherName: String,
    val gataUniqueNo: String,
    val gataArea: String,
    val gataShare: String,
    val khatauniUrl: String
)

data class VarasatWaris(
    val name: String,
    val guardianType: String,
    val fatherName: String,
    val age: String,
    val address: String,
    val relation: String,
    val status: String,
    val witnessDetail: String
)

data class VarasatFullDetail(
    val application: VarasatApplication,
    val gatas: List<VarasatGata>,
    val waris: List<VarasatWaris>
)

/**
 * RCCMS Varasat (rccms.up.gov.in/Varasat) public JSON client.
 *
 * Verified live 2026-12-25 (no captcha required):
 *  - GET /varasat_api/api/VarasatDraft/getApplicationDetail?caseno=<no>
 *  - GET /varasat_api/api/VarasatDraft/getGataDetails?caseno=<no>
 *  - GET /varasat_api/api/VarasatDraft/getWaisDetails?caseno=<no>
 *
 * TLS note: rccms.up.gov.in serves a Let's Encrypt YR2 certificate chained
 * to ISRG Root YR, which is trusted strictly for rccms.up.gov.in via
 * res/xml/network_security_config.xml + res/raw/isrg_root_yr.pem.
 */
object VarasatApi {
    private const val BASE = "https://rccms.up.gov.in/varasat_api/api"
    const val PORTAL_URL = "https://rccms.up.gov.in/Varasat/searchApplication"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"

    private val client = SharedHttp.client(
        connectTimeoutSec = 12,
        readTimeoutSec = 25
    )

    private fun JSONObject.str(key: String): String =
        if (isNull(key)) "" else optString(key, "").trim()

    private fun cleanHtml(raw: String): String {
        if (raw.isBlank()) return ""
        return Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY)
            .toString()
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private suspend fun getJsonArray(path: String, caseNo: String): JSONArray =
        withContext(Dispatchers.IO) {
            val cleanCase = caseNo.trim()
            val cacheKey = "varasat:${path}:${cleanCase.lowercase()}"
            val encoded = URLEncoder.encode(cleanCase, "UTF-8")
            val request = Request.Builder()
                .url("$BASE/$path?caseno=$encoded")
                .header("User-Agent", UA)
                .header("Accept", "application/json, text/plain, */*")
                .header("Referer", PORTAL_URL)
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()?.trim() ?: ""
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Server error HTTP ${response.code}")
                    }
                    if (body.isEmpty() || body == "null") {
                        JSONArray()
                    } else {
                        val arr = JSONArray(body)
                        if (arr.length() > 0) {
                            OnDemandCache.put("varasat", cacheKey, body)
                        }
                        arr
                    }
                }
            } catch (e: Exception) {
                val cached = OnDemandCache.get(cacheKey)
                if (cached != null) runCatching { JSONArray(cached.payload) }.getOrElse { throw e }
                else throw e
            }
        }

    suspend fun searchApplications(caseNo: String): List<VarasatApplication> {
        val arr = getJsonArray("VarasatDraft/getApplicationDetail", caseNo)
        val out = mutableListOf<VarasatApplication>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                VarasatApplication(
                    caseNo = o.str("case_auto_nogen_result"),
                    district = o.str("district"),
                    tehsil = o.str("tehsil"),
                    village = o.str("village"),
                    lekhpalName = o.str("lekhpal_name"),
                    entryDate = o.str("entry_dt"),
                    applicantName = o.str("applicant_name"),
                    applicantRelationType = o.str("pitapatitype"),
                    applicantFatherName = o.str("applicant_f_name"),
                    applicantMobile = o.str("aavedak_mobile_no"),
                    applicantAddress = o.str("address_a"),
                    statusText = cleanHtml(o.str("status")),
                    statusCode = o.str("status_cd"),
                    gender = o.str("gender"),
                    khatedarType = o.str("khatedaartype"),
                    deceasedName = o.str("applicant_name_u"),
                    khatedarDateLabel = o.str("khatedar_tithi"),
                    deathDate = o.str("death_date_u"),
                    khatedarFatherLabel = o.str("khatedar_f_type"),
                    deceasedFatherName = o.str("applicant_f_name_u"),
                    propertySource = o.str("sampattishrot"),
                    deceasedMandal = o.str("mandal_u"),
                    deceasedDistrict = o.str("district_u"),
                    deceasedTehsil = o.str("tehsil_u"),
                    deceasedAddress = o.str("address_u"),
                    lekhpalStatus = o.str("lk_status"),
                    riStatus = o.str("ri_status"),
                    disputeReason = o.str("vivaditreason_rajsvnirikshak"),
                    rejectId = o.str("reject_id"),
                    rejectDate = o.str("reject_dt"),
                    rejectCaseNo = o.str("reject_caseno"),
                    rejectReason = o.str("reject_reason")
                )
            )
        }
        return out
    }

    suspend fun fetchFullDetail(app: VarasatApplication): VarasatFullDetail = coroutineScope {
        val gataDeferred = async {
            try {
                val arr = getJsonArray("VarasatDraft/getGataDetails", app.caseNo)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            VarasatGata(
                                villageName = o.str("villagename"),
                                villageCode = o.str("villagecd"),
                                khataNo = o.str("khatano"),
                                gataNo = o.str("gatano"),
                                partyName = o.str("partyname"),
                                fatherName = o.str("fname"),
                                gataUniqueNo = o.str("gatauniqueno"),
                                gataArea = o.str("gataarea"),
                                gataShare = o.str("gatahissa"),
                                khatauniUrl = o.str("khatauni_url")
                            )
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }
        val warisDeferred = async {
            try {
                val arr = getJsonArray("VarasatDraft/getWaisDetails", app.caseNo)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            VarasatWaris(
                                name = o.str("warisname"),
                                guardianType = o.str("pita_pati_sanrakshak"),
                                fatherName = o.str("warisfname"),
                                age = o.str("warisage"),
                                address = o.str("warisadd"),
                                relation = o.str("wariskhaatedarsesambandh"),
                                status = cleanHtml(o.str("status")),
                                witnessDetail = o.str("gavaah_detail")
                            )
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }
        VarasatFullDetail(
            application = app,
            gatas = gataDeferred.await(),
            waris = warisDeferred.await()
        )
    }
}
