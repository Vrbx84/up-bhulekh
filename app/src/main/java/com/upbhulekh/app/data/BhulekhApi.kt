package com.upbhulekh.app.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random

data class District(val code: String, val hindi: String, val english: String)
data class Tehsil(val code: String, val hindi: String, val english: String)
data class Village(val code: String, val hindi: String, val english: String, val pargana: String)
data class Owner(val name: String, val father: String)
data class RecordRow(
    val name: String?, val father: String?, val khata: String,
    val khasra: String, val area: String, val uniqueCode: String
)
data class RorOwner(val name: String, val father: String, val address: String, val share: String, val hissa: String)
data class RorDetail(
    val khata: String, val uniqueCode: String,
    val khasras: List<Pair<String, String>>, // khasra no -> area hectare
    val owners: List<RorOwner>,
    val landTypes: List<String>,
    val remarks: List<String>,
    val revenuePayable: String
)

/**
 * UP Bhulekh portal (upbhulekh.gov.in) public API client.
 *
 * The portal is an Angular SPA. Its public API lives under
 * https://upbhulekh.gov.in/PublicBhuApi/api and works like this:
 *  1. POST /edata with an AES-256-CBC encrypted guest-login payload -> JWT.
 *  2. Every other call sends header "Authorization: Bearer <jwt>" and a JSON
 *     body {"edata": "..."} where edata is AES-256-CBC encrypted JSON.
 *     Inside that JSON, each field value is separately AES-128-CBC encrypted
 *     with a key derived from SHA-256(jwt).
 *  3. Responses are {"edata": "..."} and decrypt to JSON.
 *
 * There is NO server captcha for Real Time Khatauni (the website captcha is
 * generated and checked only in the browser), so the app needs none.
 *
 * Note: the portal server is flaky and frequently returns HTTP 500 for a
 * perfectly valid request; retrying the same request succeeds. All calls
 * here retry automatically.
 *
 * All data returned is an uncertified extract (अप्रमाणित प्रति) - for
 * information only, not valid for court/bank/government use.
 */
object BhulekhApi {
    private const val BASE = "https://upbhulekh.gov.in/PublicBhuApi/api"
    private val JSON_MEDIA = "application/json".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    @Volatile private var jwt: String? = null
    @Volatile private var hashed: String = ""

    // ---- crypto (matches portal JS: encryptText1 / encryptText) ----
    private fun aesEncrypt(key: ByteArray, iv: ByteArray, plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(plain)
    }

    private fun aesDecrypt(key: ByteArray, iv: ByteArray, data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(data)
    }

    private val key1 = "12345678901234567890123456789012".toByteArray(Charsets.US_ASCII)
    private val iv1 = "1234567890123456".toByteArray(Charsets.US_ASCII)

    private fun encryptText1(plain: String): String =
        Base64.encodeToString(aesEncrypt(key1, iv1, plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)

    private fun decryptText1(encoded: String): String =
        String(aesDecrypt(key1, iv1, Base64.decode(encoded, Base64.DEFAULT)), Charsets.UTF_8)

    /** Per-session field encryption; key = first 16 bytes of hashedValue, zero padded. */
    private fun encryptText(value: String): String {
        val key = ByteArray(16)
        val hashedBytes = hashed.toByteArray(Charsets.US_ASCII)
        System.arraycopy(hashedBytes, 0, key, 0, minOf(hashedBytes.size, 16))
        val encrypted = aesEncrypt(key, key, value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
            .replace('+', '-').replace('/', '_').trimEnd('=')
    }

    private fun genCustomString(secret: String): String {
        val date = SimpleDateFormat("dd/MM/yy", Locale.US).format(Date())
        return "${Random.nextInt(1000000)}:$secret:$date"
    }

    private fun rawPost(path: String, bodyJson: String, withAuth: Boolean): Pair<Int, String> {
        val builder = Request.Builder()
            .url(BASE + path)
            .post(bodyJson.toRequestBody(JSON_MEDIA))
            .header("Origin", "https://upbhulekh.gov.in")
            .header("Referer", "https://upbhulekh.gov.in/")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
        if (withAuth) jwt?.let { builder.header("Authorization", "Bearer $it") }
        client.newCall(builder.build()).execute().use { response ->
            return response.code to (response.body?.string() ?: "")
        }
    }

    private fun login() {
        val payload = JSONObject()
            .put("userName", genCustomString("fgfgsdfiutrgkdfgdhgkdfkgkjgdh"))
            .put("passWord", genCustomString("fghkjfghuyrtigvxcvbjgfghdgsdgdfg"))
            .put("userTypeId", "")
            .toString()
        val body = JSONObject().put("edata", encryptText1(payload)).toString()
        val (code, text) = rawPost("/edata", body, withAuth = false)
        if (code != 200) throw IllegalStateException("Login failed (HTTP $code)")
        val token = JSONObject(decryptText1(JSONObject(text).getString("edata"))).getString("jwt")
        jwt = token
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        hashed = digest.joinToString("") { "%02x".format(it) }.substring(2, 9)
    }

    /**
     * POST an edata call. [fields] values are field-encrypted automatically.
     * Retries on HTTP 500 (portal flakiness) and re-logs-in once on HTTP 401.
     * Returns the decrypted response text (JSON array or object).
     */
    private suspend fun call(path: String, fields: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            var lastError: Exception? = null
            repeat(10) { attempt ->
                try {
                    if (jwt == null) login()
                    val inner = JSONObject()
                    for ((k, v) in fields) inner.put(k, encryptText(v))
                    val body = JSONObject().put("edata", encryptText1(inner.toString())).toString()
                    val (code, text) = rawPost(path, body, withAuth = true)
                    when {
                        code == 200 -> return@withContext decryptText1(JSONObject(text).getString("edata"))
                        code == 401 -> { jwt = null; login() }
                        else -> lastError = IllegalStateException("Server error HTTP $code")
                    }
                } catch (e: Exception) {
                    lastError = e
                }
                delay(400L * (attempt + 1))
            }
            throw lastError ?: IllegalStateException("Request failed")
        }

    // ---- public API ----

    /** Districts are hardcoded in the portal bundle; no endpoint needed. */
    val districts: List<District> = listOf(
    District("137", "अमरोहा", "Amroha"),
    District("203", "अमेठी", "Amethi"),
    District("178", "अम्बेडकरनगर", "Ambedkar Nagar"),
    District("177", "अयोध्या", "Ayodhya"),
    District("143", "अलीगढ़", "Aligarh"),
    District("146", "आगरा", "Agra"),
    District("191", "आजमगढ", "Azamgarh"),
    District("161", "इटावा", "Etawah"),
    District("156", "उन्नाव", "Unnao"),
    District("201", "एटा", "Etah"),
    District("162", "औरैया", "Auraiya"),
    District("160", "कन्नौज", "Kannauj"),
    District("163", "कानपुर देहात", "Kanpur Dehat"),
    District("164", "कानपुर नगर", "Kanpur Nagar"),
    District("202", "कासगंज", "Kasganj"),
    District("189", "कुशीनगर", "Kushinagar"),
    District("174", "कौशाम्बी", "Kaushambi"),
    District("153", "खीरी", "Kheri"),
    District("140", "गाजियाबाद", "Ghaziabad"),
    District("195", "गाजीपुर", "Ghazipur"),
    District("183", "गोंडा", "Gonda"),
    District("188", "गोरखपुर", "Gorakhpur"),
    District("141", "गौतम बुद्ध नगर", "Gautam Buddha Nagar"),
    District("196", "चन्दौली", "Chandauli"),
    District("171", "चित्रकूट", "Chitrakoot"),
    District("165", "जालौन", "Jalaun"),
    District("194", "जौनपुर", "Jaunpur"),
    District("166", "झांसी", "Jhansi"),
    District("190", "देवरिया", "Deoria"),
    District("151", "पीलीभीत", "Pilibhit"),
    District("173", "प्रतापगढ", "Pratapgarh"),
    District("175", "प्रयागराज", "Prayagraj"),
    District("172", "फतेहपुर", "Fatehpur"),
    District("159", "फर्रूखाबाद", "Farrukhabad"),
    District("147", "फिरोजाबाद", "Firozabad"),
    District("149", "बदायूँ", "Budaun"),
    District("150", "बरेली", "Bareilly"),
    District("182", "बलरामपुर", "Balrampur"),
    District("193", "बलिया", "Ballia"),
    District("185", "बस्ती", "Basti"),
    District("180", "बहराइच", "Bahraich"),
    District("139", "बागपत", "Baghpat"),
    District("170", "बाँदा", "Banda"),
    District("176", "बाराबंकी", "Bara Banki"),
    District("134", "बिजनौर", "Bijnor"),
    District("142", "बुलन्द शहर", "Bulandshahr"),
    District("198", "भदोही", "Bhadohi"),
    District("192", "मऊ", "Mau"),
    District("145", "मथुरा", "Mathura"),
    District("187", "महाराजगंज", "Mahrajganj"),
    District("169", "महोबा", "Mahoba"),
    District("199", "मिर्जापुर", "Mirzapur"),
    District("133", "मुजफफर नगर", "Muzaffarnagar"),
    District("135", "मुरादाबाद", "Moradabad"),
    District("138", "मेरठ", "Meerut"),
    District("148", "मैनपुरी", "Mainpuri"),
    District("136", "रामपुर", "Rampur"),
    District("158", "रायबरेली", "Rae Bareli"),
    District("157", "लखनऊ", "Lucknow"),
    District("167", "ललितपुर", "Lalitpur"),
    District("197", "वाराणसी", "Varanasi"),
    District("206", "शामली", "Shamli"),
    District("152", "शाहजहांपुर", "Shahjahanpur"),
    District("181", "श्रावस्ती", "Shrawasti"),
    District("186", "सन्तकबीर नगर", "Sant Kabir Nagar"),
    District("205", "सम्भल", "Sambhal"),
    District("132", "सहारनपुर", "Saharanpur"),
    District("184", "सिद्धार्थनगर", "Siddharthnagar"),
    District("154", "सीतापुर", "Sitapur"),
    District("179", "सुल्तानपुर", "Sultanpur"),
    District("200", "सोनभद्र", "Sonbhadra"),
    District("168", "हमीरपुर", "Hamirpur"),
    District("155", "हरदोई", "Hardoi"),
    District("144", "हाथरस", "Hathras"),
    District("204", "हापुड़", "Hapur")
    )

    suspend fun tehsils(districtCode: String): List<Tehsil> {
        val arr = JSONArray(call("/tehsils", mapOf("districtCode" to districtCode)))
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Tehsil(o.optString("tehsil_code_census"), o.optString("tname"), o.optString("tname_eng"))
        }.sortedBy { it.hindi }
    }

    suspend fun villages(districtCode: String, tehsilCode: String): List<Village> {
        val arr = JSONArray(
            call("/villagesRtk", mapOf("districtCode" to districtCode, "tehsilCode" to tehsilCode))
        )
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Village(
                o.optString("village_code_census"), o.optString("vname"),
                o.optString("vname_eng"), o.optString("pname")
            )
        }.sortedBy { it.hindi }
    }

    /** Current fasli label, e.g. "2026-2027". Empty string if unavailable. */
    suspend fun currentFasli(villageCode: String, districtCode: String): String = try {
        val obj = JSONObject(call("/fasli", mapOf("villageCode" to villageCode, "districtCode" to districtCode)))
        val fasal = obj.optJSONArray("fasal")
        if (fasal != null && fasal.length() > 0) {
            val first = fasal.getJSONObject(0)
            "${first.optString("new_part1")}-${first.optString("new_part2")}"
        } else ""
    } catch (e: Exception) {
        ""
    }

    private fun parseRecords(text: String): List<RecordRow> {
        val arr = JSONArray(text)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            RecordRow(
                name = o.optString("name").ifBlank { null },
                father = o.optString("father").ifBlank { null },
                khata = o.optString("khata_number"),
                khasra = o.optString("khasra_no"),
                area = o.optString("area"),
                uniqueCode = o.optString("unique_code")
            )
        }
    }

    /** Search by gata/khasra number. */
    suspend fun searchByGata(districtCode: String, villageCode: String, gata: String): List<RecordRow> =
        parseRecords(
            call(
                "/uniqueCode",
                mapOf("villageCodeCensus" to villageCode, "khataNumber" to gata.trim(), "eDCC" to districtCode)
            )
        )

    /** Search by khata number (portal pads it to 5 digits). */
    suspend fun searchByKhata(districtCode: String, villageCode: String, khata: String): List<RecordRow> =
        parseRecords(
            call(
                "/uniqueCodek",
                mapOf(
                    "villageCode" to villageCode,
                    "khataNumber" to khata.trim().padStart(5, '0'),
                    "districtCode" to districtCode
                )
            )
        )

    /** Search by owner name (partial Hindi name works). */
    suspend fun searchByName(districtCode: String, villageCode: String, name: String): List<RecordRow> =
        parseRecords(
            call(
                "/uniqueCoden",
                mapOf("villageCode" to villageCode, "name" to name.trim(), "districtCode" to districtCode)
            )
        )

    /** All khatedaars of the village (पूरे ग्राम का विवरण). */
    suspend fun allOwners(districtCode: String, villageCode: String): List<Owner> {
        val arr = JSONArray(
            call("/ownerMasterDetails", mapOf("villageCode" to villageCode, "districtCode" to districtCode))
        )
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Owner(o.optString("name"), o.optString("father"))
        }
    }

    /** All gata records of one owner in the village (bottom-sheet list). */
    suspend fun ownerRecords(districtCode: String, villageCode: String, ownerName: String): List<RecordRow> =
        parseRecords(
            call(
                "/getOwnerDetails",
                mapOf("ownerName" to ownerName, "villageCode" to villageCode, "districtCode" to districtCode)
            )
        )

    /** Full khatauni (ROR) detail for one khata / unique code. */
    suspend fun rorDetail(
        districtCode: String, tehsilCode: String, villageCode: String,
        khata: String, uniqueCode: String
    ): RorDetail {
        val obj = JSONObject(
            call(
                "/ror",
                mapOf(
                    "tehsilCode" to tehsilCode, "villageCode" to villageCode,
                    "khataNumber" to khata, "uniqueCode" to uniqueCode,
                    "districtCode" to districtCode
                )
            )
        )
        val khasras = mutableListOf<Pair<String, String>>()
        obj.optJSONArray("khasra")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                khasras.add(o.optString("khasra_no") to o.optString("area"))
            }
        }
        val owners = mutableListOf<RorOwner>()
        obj.optJSONObject("response1")?.optJSONArray("data")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                owners.add(
                    RorOwner(
                        o.optString("name"), o.optString("father"), o.optString("address"),
                        o.optString("share"), o.optString("hissa")
                    )
                )
            }
        }
        val landTypes = mutableListOf<String>()
        obj.optJSONArray("landDesc")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                landTypes.add("${o.optString("land_type")} ${o.optString("land_type_desc")}".trim())
            }
        }
        val remarks = mutableListOf<String>()
        for (key in listOf("remark", "remark1", "remarkCompliance", "remarksNotRelated", "oldOrder", "oldOrder1", "oldOrder2", "allOldOrder")) {
            obj.optJSONObject(key)?.optJSONArray("data")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val text = arr.getJSONObject(i).optString("remark_desc")
                    if (text.isNotBlank()) remarks.add(text)
                }
            }
        }
        var revenue = ""
        obj.optJSONArray("lr_payblexDTOs")?.let { arr ->
            if (arr.length() > 0) revenue = arr.getJSONObject(0).optString("land_revenue_payable")
        }
        return RorDetail(khata, uniqueCode, khasras, owners, landTypes, remarks, revenue)
    }
}
