package com.upbhulekh.app.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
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
data class RorOwner(
    val name: String, val father: String, val address: String,
    val share: String, val hissa: String,
    // Extra columns of the official print format; blank when portal has none.
    val caste: String = "", val aadhar: String = "",
    val pan: String = "", val dob: String = ""
)

/** One gata of a khata, with the co-tenancy start year (official column 4). */
data class RorKhasra(val khasra: String, val area: String, val year: String)

/** खातेदारी प्रारम्भ होने का विवरण (official column 3). */
data class RorCommencement(
    val designation: String, val orderNo: String,
    val orderDate: String, val transferDesc: String
)

/** One side of a mutation entry: खारिज किया गया (11-13) / दर्ज किया गया (14-16). */
data class RorMutationSide(
    val name: String, val father: String, val address: String,
    val hissa: String, val orderNo: String
)

data class RorDetail(
    val khata: String, val uniqueCode: String,
    val khasras: List<Pair<String, String>>, // khasra no -> area hectare
    val owners: List<RorOwner>,
    val landTypes: List<String>,
    val remarks: List<String>,
    val revenuePayable: String,
    // Extra fields for the original (official portal) format PDF.
    val khasraDetails: List<RorKhasra> = emptyList(),
    val commencement: List<RorCommencement> = emptyList(),
    val mutationRemoved: List<RorMutationSide> = emptyList(),
    val mutationAdded: List<RorMutationSide> = emptyList(),
    val chargeTexts: List<String> = emptyList(),   // बंधक (18.1)
    val dechargeTexts: List<String> = emptyList(), // बंधक-मुक्त (18.2)
    val abhyukti: List<String> = emptyList(),      // अभ्युक्ति (19)
    val oldOrders: List<String> = emptyList(),     // पूर्व आदेशों का विवरण
    val pendingCaseTexts: List<String> = emptyList() // विचाराधीन वाद (17)
)

/**
 * UP Bhulekh portal (upbhulekh.gov.in) public API client.
 *
 * The portal is an Angular SPA. Its public API lives under
 * https://upbhulekh.gov.in/PublicBhuApi/api and works like this:
 *  1. POST /edata with an AES-256-CBC encrypted guest-login payload -> JWT
 *     (valid 1 hour; cached in memory + SharedPreferences and reused).
 *  2. Every other call sends header "Authorization: Bearer <jwt>" and a JSON
 *     body {"edata": "..."} where edata is AES-256-CBC encrypted JSON.
 *     Inside that JSON, each field value is separately AES-128-CBC encrypted
 *     with a key derived from SHA-256(jwt).
 *  3. Responses are {"edata": "..."} and decrypt to JSON.
 *
 * There is NO server captcha for Real Time Khatauni (the website captcha is
 * generated and checked only in the browser), so the app needs none.
 *
 * Speed notes (measured 2026-12-20): every portal request takes ~1.5-3.5s
 * server-side, and heavy calls (whole-village owner list) can return
 * HTTP 500 many times in a row before succeeding (9 of 10 tries failed in
 * one test). So: retries pause only briefly (the server latency is the
 * wait), identical in-flight requests are de-duplicated, slow-changing
 * lists (tehsils, villages, fasli, village owners) are cached on disk and
 * served instantly with background refresh when stale, and the UI
 * prefetches the next screen's data as soon as a selection is made.
 *
 * All data returned is an uncertified extract (अप्रमाणित प्रति) - for
 * information only, not valid for court/bank/government use.
 */
object BhulekhApi {
    private const val BASE = "https://upbhulekh.gov.in/PublicBhuApi/api"
    private val JSON_MEDIA = "application/json".toMediaType()

    private val client = SharedHttp.client(
        connectTimeoutSec = 10,
        readTimeoutSec = 30,
        writeTimeoutSec = 10,
        retryOnConnectionFailure = true
    )

    /** Background scope for prefetch / cache refresh; survives screen changes. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var appContext: Context? = null
    @Volatile private var jwt: String? = null
    @Volatile private var jwtExpMs: Long = 0L
    @Volatile private var hashed: String = ""
    private val loginMutex = Mutex()

    /** key -> (savedAtMs, decrypted response text) */
    private val memCache = ConcurrentHashMap<String, Pair<Long, String>>()
    /** key -> in-flight request, so duplicate taps/prefetches share one call */
    private val inFlight = ConcurrentHashMap<String, Deferred<String>>()

    private const val HOUR = 60L * 60 * 1000
    private const val DAY = 24 * HOUR

    /** Call once from the Activity. Restores the cached JWT if still valid. */
    fun init(context: Context) {
        appContext = context.applicationContext
        OnDemandCache.init(context.applicationContext)
        val prefs = context.getSharedPreferences("bhulekh_api", Context.MODE_PRIVATE)
        val savedJwt = prefs.getString("jwt", null)
        val savedExp = prefs.getLong("jwt_exp", 0L)
        if (!savedJwt.isNullOrBlank() && savedExp > System.currentTimeMillis() + 5 * 60 * 1000) {
            jwt = savedJwt
            jwtExpMs = savedExp
            hashed = hashOf(savedJwt)
        }
    }

    /** Log in in the background so the first real call skips the ~2s login. */
    fun warmUp() {
        scope.launch { runCatching { ensureLogin() } }
    }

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

    private fun hashOf(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.substring(2, 9)
    }

    /** Per-session field encryption; key = first 16 bytes of hashedValue, zero padded. */
    private fun encryptText(value: String, hashedSnapshot: String): String {
        val key = ByteArray(16)
        val hashedBytes = hashedSnapshot.toByteArray(Charsets.US_ASCII)
        System.arraycopy(hashedBytes, 0, key, 0, minOf(hashedBytes.size, 16))
        val encrypted = aesEncrypt(key, key, value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
            .replace('+', '-').replace('/', '_').trimEnd('=')
    }

    private fun genCustomString(secret: String): String {
        val date = SimpleDateFormat("dd/MM/yy", Locale.US).format(Date())
        return "${Random.nextInt(1000000)}:$secret:$date"
    }

    private fun rawPost(path: String, bodyJson: String, token: String?): Pair<Int, String> {
        val builder = Request.Builder()
            .url(BASE + path)
            .post(bodyJson.toRequestBody(JSON_MEDIA))
            .header("Origin", "https://upbhulekh.gov.in")
            .header("Referer", "https://upbhulekh.gov.in/")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
        if (token != null) builder.header("Authorization", "Bearer $token")
        client.newCall(builder.build()).execute().use { response ->
            return response.code to (response.body?.string() ?: "")
        }
    }

    private fun jwtExpiryMs(token: String): Long = try {
        val payload = token.split(".")[1]
        val json = JSONObject(String(Base64.decode(payload, Base64.URL_SAFE), Charsets.UTF_8))
        json.optLong("exp") * 1000
    } catch (e: Exception) {
        System.currentTimeMillis() + 50 * 60 * 1000
    }

    /** Blocking login with its own short retries. Call only on IO dispatcher. */
    private suspend fun loginLocked() {
        var lastError: Exception? = null
        repeat(6) { attempt ->
            try {
                val payload = JSONObject()
                    .put("userName", genCustomString("fgfgsdfiutrgkdfgdhgkdfkgkjgdh"))
                    .put("passWord", genCustomString("fghkjfghuyrtigvxcvbjgfghdgsdgdfg"))
                    .put("userTypeId", "")
                    .toString()
                val body = JSONObject().put("edata", encryptText1(payload)).toString()
                val (code, text) = rawPost("/edata", body, token = null)
                if (code == 200) {
                    val token = JSONObject(decryptText1(JSONObject(text).getString("edata"))).getString("jwt")
                    jwt = token
                    jwtExpMs = jwtExpiryMs(token)
                    hashed = hashOf(token)
                    appContext?.getSharedPreferences("bhulekh_api", Context.MODE_PRIVATE)
                        ?.edit()?.putString("jwt", token)?.putLong("jwt_exp", jwtExpMs)?.apply()
                    return
                }
                lastError = IllegalStateException("Login failed (HTTP $code)")
                if (code in 400..499) throw lastError!!
            } catch (e: IllegalStateException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
            if (attempt < 5) delay(200L + Random.nextLong(200))
        }
        throw lastError ?: IllegalStateException("Login failed")
    }

    private fun jwtValid(): Boolean =
        jwt != null && jwtExpMs > System.currentTimeMillis() + 60 * 1000

    /** Ensure a usable JWT; parallel callers share a single login. */
    private suspend fun ensureLogin(force: Boolean = false, failedToken: String? = null) {
        if (!force && jwtValid()) return
        loginMutex.withLock {
            if (!force && jwtValid()) return
            // If another concurrent request already refreshed the token since our 401/403, reuse it.
            if (force && failedToken != null && jwt != null && jwt != failedToken && jwtValid()) return
            if (force) { jwt = null; jwtExpMs = 0L; hashed = "" }
            loginLocked()
        }
    }

    private class NonRetryable(message: String) : Exception(message)

    private fun requestKey(path: String, fields: Map<String, String>): String =
        path + "|" + fields.entries.sortedBy { it.key }.joinToString("&") { "${it.key}=${it.value}" }

    /** Run [block] once per key; concurrent identical requests share the result. */
    private suspend fun deduped(key: String, block: suspend () -> String): String {
        inFlight[key]?.let { return it.await() }
        val deferred = scope.async { block() }
        val existing = inFlight.putIfAbsent(key, deferred)
        if (existing != null) {
            deferred.cancel()
            return existing.await()
        }
        try {
            return deferred.await()
        } finally {
            inFlight.remove(key, deferred)
        }
    }

    /**
     * POST an edata call. [fields] values are field-encrypted automatically.
     * Retries on HTTP 5xx / network errors with only a brief pause (each
     * attempt already takes ~2s server-side, so long backoff just adds
     * waiting), re-logs-in on HTTP 401/403, and gives up fast on other 4xx.
     * Returns the decrypted response text (JSON array or object).
     */
    private suspend fun call(path: String, fields: Map<String, String>): String =
        deduped(requestKey(path, fields)) {
            withContext(Dispatchers.IO) {
                var lastError: Exception? = null
                var relogins = 0
                repeat(12) { attempt ->
                    try {
                        val (token, hashedSnapshot) = loginMutex.withLock {
                            if (!jwtValid()) loginLocked()
                            jwt to hashed
                        }
                        val inner = JSONObject()
                        for ((k, v) in fields) inner.put(k, encryptText(v, hashedSnapshot))
                        val body = JSONObject().put("edata", encryptText1(inner.toString())).toString()
                        val (code, text) = rawPost(path, body, token)
                        when {
                            code == 200 ->
                                return@withContext decryptText1(JSONObject(text).getString("edata"))
                            code == 401 || code == 403 -> {
                                if (relogins >= 2) throw NonRetryable("Server error HTTP $code")
                                relogins++
                                ensureLogin(force = true, failedToken = token)
                            }
                            code in 500..599 ->
                                lastError = IllegalStateException("Server error HTTP $code")
                            else -> throw NonRetryable("Server error HTTP $code")
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: NonRetryable) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                    }
                    if (attempt < 11) delay(200L + Random.nextLong(200))
                }
                throw lastError ?: IllegalStateException("Request failed")
            }
        }

    // ---- response cache (memory + disk) ----

    private fun cacheFile(key: String): File? {
        val ctx = appContext ?: return null
        val dir = File(ctx.filesDir, "apicache")
        val name = MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$name.txt")
    }

    private fun readCache(key: String, disk: Boolean): Pair<Long, String>? {
        memCache[key]?.let { return it }
        if (!disk) return null
        OnDemandCache.get("bhulekh:$key", appContext)?.let { entry ->
            val pair = entry.savedAtMs to entry.payload
            memCache[key] = pair
            return pair
        }
        return try {
            val file = cacheFile(key) ?: return null
            if (!file.exists()) return null
            val text = file.readText(Charsets.UTF_8)
            val nl = text.indexOf('\n')
            if (nl <= 0) return null
            val entry = text.substring(0, nl).toLong() to text.substring(nl + 1)
            memCache[key] = entry
            entry
        } catch (e: Exception) {
            null
        }
    }

    private fun writeCache(key: String, text: String, disk: Boolean) {
        val now = System.currentTimeMillis()
        memCache[key] = now to text
        if (!disk) return
        OnDemandCache.put("bhulekh", "bhulekh:$key", text, appContext)
    }

    /** Clears in-memory cache and legacy `filesDir/apicache/` files; leaves JWT/session untouched. */
    fun clearCache(context: Context): Int {
        memCache.clear()
        var diskRemoved = 0
        val dir = File(context.applicationContext.filesDir, "apicache")
        if (dir.exists() && dir.isDirectory) {
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.delete()) diskRemoved++
            }
        }
        return diskRemoved
    }

    /**
     * Cached call: fresh cache returns instantly; stale cache (within
     * [staleMs]) also returns instantly and refreshes in the background;
     * otherwise fetches (de-duplicated) and stores the result.
     */
    private suspend fun cachedCall(
        path: String, fields: Map<String, String>,
        freshMs: Long, staleMs: Long, disk: Boolean = true
    ): String {
        val key = requestKey(path, fields)
        val cached = readCache(key, disk)
        if (cached != null) {
            val age = System.currentTimeMillis() - cached.first
            if (age < freshMs) return cached.second
            if (age < staleMs) {
                scope.launch {
                    runCatching { writeCache(key, call(path, fields), disk) }
                }
                return cached.second
            }
        }
        val text = call(path, fields)
        writeCache(key, text, disk)
        return text
    }

    // ---- prefetch (fire-and-forget; no-op when cache is fresh) ----

    fun prefetchTehsils(districtCode: String) {
        scope.launch { runCatching { tehsils(districtCode) } }
    }

    fun prefetchVillages(districtCode: String, tehsilCode: String) {
        scope.launch { runCatching { villages(districtCode, tehsilCode) } }
    }

    fun prefetchOwners(districtCode: String, villageCode: String) {
        scope.launch { runCatching { allOwners(districtCode, villageCode) } }
    }

    fun prefetchFasli(villageCode: String, districtCode: String) {
        scope.launch { runCatching { currentFasli(villageCode, districtCode) } }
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
        val arr = JSONArray(
            cachedCall("/tehsils", mapOf("districtCode" to districtCode), 30 * DAY, 90 * DAY)
        )
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Tehsil(o.optString("tehsil_code_census"), o.optString("tname"), o.optString("tname_eng"))
        }.sortedBy { it.hindi }
    }

    suspend fun villages(districtCode: String, tehsilCode: String): List<Village> {
        val arr = JSONArray(
            cachedCall(
                "/villagesRtk",
                mapOf("districtCode" to districtCode, "tehsilCode" to tehsilCode),
                30 * DAY, 90 * DAY
            )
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
        val obj = JSONObject(
            cachedCall(
                "/fasli",
                mapOf("villageCode" to villageCode, "districtCode" to districtCode),
                12 * HOUR, 7 * DAY
            )
        )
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

    /** Search by gata/khasra number (disk-cached for offline backup). */
    suspend fun searchByGata(districtCode: String, villageCode: String, gata: String): List<RecordRow> =
        parseRecords(
            cachedCall(
                "/uniqueCode",
                mapOf("villageCodeCensus" to villageCode, "khataNumber" to gata.trim(), "eDCC" to districtCode),
                2 * HOUR, 30 * DAY, disk = true
            )
        )

    /** Search by khata number (portal pads it to 5 digits; disk-cached). */
    suspend fun searchByKhata(districtCode: String, villageCode: String, khata: String): List<RecordRow> =
        parseRecords(
            cachedCall(
                "/uniqueCodek",
                mapOf(
                    "villageCode" to villageCode,
                    "khataNumber" to khata.trim().padStart(5, '0'),
                    "districtCode" to districtCode
                ),
                2 * HOUR, 30 * DAY, disk = true
            )
        )

    /** Search by owner name (partial Hindi name works; disk-cached). */
    suspend fun searchByName(districtCode: String, villageCode: String, name: String): List<RecordRow> =
        parseRecords(
            cachedCall(
                "/uniqueCoden",
                mapOf("villageCode" to villageCode, "name" to name.trim(), "districtCode" to districtCode),
                2 * HOUR, 30 * DAY, disk = true
            )
        )

    /** All khatedaars of the village (पूरे ग्राम का विवरण). */
    suspend fun allOwners(districtCode: String, villageCode: String): List<Owner> {
        val arr = JSONArray(
            cachedCall(
                "/ownerMasterDetails",
                mapOf("villageCode" to villageCode, "districtCode" to districtCode),
                6 * HOUR, 7 * DAY
            )
        )
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Owner(o.optString("name"), o.optString("father"))
        }
    }

    /** All gata records of one owner in the village (disk-cached offline backup). */
    suspend fun ownerRecords(districtCode: String, villageCode: String, ownerName: String): List<RecordRow> =
        parseRecords(
            cachedCall(
                "/getOwnerDetails",
                mapOf("ownerName" to ownerName, "villageCode" to villageCode, "districtCode" to districtCode),
                2 * HOUR, 30 * DAY, disk = true
            )
        )

    /** Full khatauni (ROR) detail for one khata / unique code (disk-cached + optional forceRefresh). */
    suspend fun rorDetail(
        districtCode: String, tehsilCode: String, villageCode: String,
        khata: String, uniqueCode: String,
        forceRefresh: Boolean = false
    ): RorDetail {
        val fields = mapOf(
            "tehsilCode" to tehsilCode, "villageCode" to villageCode,
            "khataNumber" to khata, "uniqueCode" to uniqueCode,
            "districtCode" to districtCode
        )
        val raw = if (forceRefresh) {
            val fresh = call("/ror", fields)
            writeCache(requestKey("/ror", fields), fresh, true)
            fresh
        } else {
            cachedCall("/ror", fields, 2 * HOUR, 30 * DAY, disk = true)
        }
        val obj = JSONObject(raw)
        val khasras = mutableListOf<Pair<String, String>>()
        val khasraDetails = mutableListOf<RorKhasra>()
        obj.optJSONArray("khasra")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                khasras.add(o.optString("khasra_no") to o.optString("area"))
                khasraDetails.add(
                    RorKhasra(o.optString("khasra_no"), o.optString("area"), o.optString("yr_co_ten"))
                )
            }
        }
        val owners = mutableListOf<RorOwner>()
        obj.optJSONObject("response1")?.optJSONArray("data")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                owners.add(
                    RorOwner(
                        o.optString("name"), o.optString("father"), o.optString("address"),
                        o.optString("share"), o.optString("hissa"),
                        caste = o.optString("caste"), aadhar = o.optString("aadhar_no"),
                        pan = o.optString("pan_no"), dob = o.optString("dob")
                    )
                )
            }
        }
        // खातेदारी प्रारम्भ होने का विवरण (official column 3)
        val commencement = mutableListOf<RorCommencement>()
        obj.optJSONObject("cnameResponse1")?.optJSONArray("data")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                commencement.add(
                    RorCommencement(
                        o.optString("designation"), o.optString("order_no"),
                        o.optString("order_date"), o.optString("transfer_type_desc")
                    )
                )
            }
        }
        // नामान्तरण: खारिज किया गया (rname) / दर्ज किया गया (aname)
        fun mutationSides(key: String, prefix: String): List<RorMutationSide> {
            val result = mutableListOf<RorMutationSide>()
            obj.optJSONArray(key)?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i).optJSONObject("data") ?: continue
                    result.add(
                        RorMutationSide(
                            o.optString("${prefix}name"), o.optString("${prefix}father"),
                            o.optString("${prefix}_address"), o.optString("${prefix}_hissa"),
                            o.optString("order_no")
                        )
                    )
                }
            }
            return result
        }
        val mutationRemoved = mutationSides("rname", "r")
        val mutationAdded = mutationSides("aname", "a")
        // Sections whose inner field names are not confirmed (बंधक 18,
        // विचाराधीन वाद 17): join the human-readable values of each row,
        // skipping ids/serials. Empty on the portal -> blank in the PDF,
        // exactly like the official print.
        fun genericTexts(container: Any?): List<String> {
            val arr = when (container) {
                is JSONArray -> container
                is JSONObject -> container.optJSONArray("data")
                else -> null
            } ?: return emptyList()
            val skip = listOf("serial", "aadhar", "pan", "device", "id", "flag", "seq")
            val result = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val parts = mutableListOf<String>()
                val keys = o.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val kl = k.lowercase()
                    if (skip.any { kl.contains(it) }) continue
                    if (kl.contains("code") && !kl.contains("bank")) continue
                    val v = o.optString(k).trim()
                    if (v.isNotBlank() && v != "null" && v != "0") parts.add(v)
                }
                if (parts.isNotEmpty()) result.add(parts.joinToString(" / "))
            }
            return result
        }
        val chargeTexts = genericTexts(obj.optJSONObject("charge"))
        val dechargeTexts = genericTexts(obj.optJSONObject("decharge"))
        val pendingCaseTexts = genericTexts(obj.optJSONArray("getR6Deatils")) +
            genericTexts(obj.optJSONArray("specialOrder"))
        fun JSONObject.safeStr(key: String): String =
            if (isNull(key)) "" else optString(key, "").trim()

        val landTypes = mutableListOf<String>()
        obj.optJSONArray("landDesc")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val t = "${o.safeStr("land_type")} ${o.safeStr("land_type_desc")}".trim()
                if (t.isNotBlank()) landTypes.add(t)
            }
        }
        val oldOrderKeys = listOf("allOldOrder", "oldOrder", "oldOrder1", "oldOrder2")
        val remarks = mutableListOf<String>()
        for (key in listOf("remark", "remark1", "remarkCompliance", "remarksNotRelated") + oldOrderKeys) {
            obj.optJSONObject(key)?.optJSONArray("data")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val text = o.safeStr("remark_desc").ifBlank {
                        if (key in oldOrderKeys) o.safeStr("order_desc") else ""
                    }
                    if (text.isNotBlank() && text !in remarks) remarks.add(text)
                }
            }
        }
        // अभ्युक्ति (19) and पूर्व आदेशों का विवरण, kept separate for the
        // original-format PDF (the combined remarks above stay as they were
        // for the easy-format PDF).
        fun descTexts(keys: List<String>, field: String, fallbackField: String? = null): List<String> {
            val result = mutableListOf<String>()
            for (key in keys) {
                obj.optJSONObject(key)?.optJSONArray("data")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val text = o.safeStr(field).ifBlank {
                            if (fallbackField != null) o.safeStr(fallbackField) else ""
                        }
                        if (text.isNotBlank() && text !in result) result.add(text)
                    }
                }
            }
            return result
        }
        val abhyukti = descTexts(
            listOf("remark", "remark1", "remarkCompliance", "remarksNotRelated"), "remark_desc"
        )
        val oldOrders = descTexts(oldOrderKeys, "order_desc", fallbackField = "remark_desc")
        var revenue = ""
        obj.optJSONArray("lr_payblexDTOs")?.let { arr ->
            if (arr.length() > 0) revenue = arr.optJSONObject(0)?.safeStr("land_revenue_payable").orEmpty()
        }
        return RorDetail(
            khata, uniqueCode, khasras, owners, landTypes, remarks, revenue,
            khasraDetails = khasraDetails,
            commencement = commencement,
            mutationRemoved = mutationRemoved,
            mutationAdded = mutationAdded,
            chargeTexts = chargeTexts,
            dechargeTexts = dechargeTexts,
            abhyukti = abhyukti,
            oldOrders = oldOrders,
            pendingCaseTexts = pendingCaseTexts
        )
    }
}
