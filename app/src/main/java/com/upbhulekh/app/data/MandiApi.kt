package com.upbhulekh.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class MandiState(val hindi: String, val english: String)

data class MandiRecord(
    val state: String,
    val district: String,
    val market: String,
    val commodity: String,
    val variety: String,
    val grade: String,
    val arrivalDate: String,
    val minPrice: Int,
    val maxPrice: Int,
    val modalPrice: Int
)

data class MandiResult(
    val records: List<MandiRecord>,
    val total: Int,
    val updatedDate: String,
    val isSampleKey: Boolean,
    val fetchedAtMillis: Long,
    val fromCache: Boolean = false
)

object MandiApi {
    private const val PREFS_NAME = "mandi_rate"
    private const val KEY_API_KEY = "api_key"
    private const val KEY_CACHE_PREFIX = "cache_"
    private const val KEY_STATE = "selected_state"

    // Official data.gov.in Agmarknet daily mandi price resource ID.
    private const val RESOURCE_URL =
        "https://api.data.gov.in/resource/9ef84268-d588-465a-a308-a864a43d0070"

    // Public sample key documented by data.gov.in (limited to 10 records per query).
    // Users can paste their own free data.gov.in API key in-app for up to 100+ records.
    private const val PUBLIC_SAMPLE_KEY =
        "579b464db66ec23bdd000001cdd3946e44ce4aad7209ff7b23ac571b"

    private val client = SharedHttp.client(
        connectTimeoutSec = 15,
        readTimeoutSec = 25,
        retryOnConnectionFailure = true
    )

    val states: List<MandiState> = listOf(
        MandiState("उत्तर प्रदेश", "Uttar Pradesh"),
        MandiState("बिहार", "Bihar"),
        MandiState("मध्य प्रदेश", "Madhya Pradesh"),
        MandiState("राजस्थान", "Rajasthan"),
        MandiState("हरियाणा", "Haryana"),
        MandiState("पंजाब", "Punjab"),
        MandiState("दिल्ली", "NCT of Delhi"),
        MandiState("उत्तराखंड", "Uttarakhand"),
        MandiState("झारखंड", "Jharkhand"),
        MandiState("छत्तीसगढ़", "Chhattisgarh"),
        MandiState("महाराष्ट्र", "Maharashtra"),
        MandiState("गुजरात", "Gujarat"),
        MandiState("पश्चिम बंगाल", "West Bengal"),
        MandiState("ओडिशा", "Odisha"),
        MandiState("असम", "Assam"),
        MandiState("हिमाचल प्रदेश", "Himachal Pradesh"),
        MandiState("जम्मू और कश्मीर", "Jammu and Kashmir"),
        MandiState("आंध्र प्रदेश", "Andhra Pradesh"),
        MandiState("तेलंगाना", "Telangana"),
        MandiState("कर्नाटक", "Karnataka"),
        MandiState("केरल", "Kerala"),
        MandiState("तमिलनाडु", "Tamil Nadu"),
        MandiState("गोवा", "Goa"),
        MandiState("चंडीगढ़", "Chandigarh"),
        MandiState("त्रिपुरा", "Tripura"),
        MandiState("मेघालय", "Meghalaya"),
        MandiState("मणिपुर", "Manipur"),
        MandiState("नागालैंड", "Nagaland")
    )

    fun loadSavedState(context: Context): MandiState {
        val english = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_STATE, "Uttar Pradesh")
        return states.firstOrNull { it.english.equals(english, ignoreCase = true) } ?: states.first()
    }

    fun saveSelectedState(context: Context, state: MandiState) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_STATE, state.english).apply()
    }

    fun loadApiKey(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_API_KEY, "")?.trim().orEmpty()

    fun saveApiKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_API_KEY, key.trim()).apply()
    }

    suspend fun fetchRates(
        context: Context,
        state: String,
        district: String = "",
        commodity: String = ""
    ): MandiResult = withContext(Dispatchers.IO) {
        val userKey = loadApiKey(context)
        val isSampleKey = userKey.isBlank()
        val apiKey = if (isSampleKey) PUBLIC_SAMPLE_KEY else userKey
        val limit = if (isSampleKey) 10 else 100

        val sb = StringBuilder(RESOURCE_URL)
            .append("?api-key=").append(encode(apiKey))
            .append("&format=json")
            .append("&limit=").append(limit)
        if (state.isNotBlank()) {
            sb.append("&filters%5Bstate.keyword%5D=").append(encode(state.trim()))
        }
        if (district.isNotBlank()) {
            sb.append("&filters%5Bdistrict%5D=").append(encode(district.trim()))
        }
        if (commodity.isNotBlank()) {
            sb.append("&filters%5Bcommodity%5D=").append(encode(commodity.trim()))
        }

        val request = Request.Builder()
            .url(sb.toString())
            .header("Accept", "application/json")
            .header("User-Agent", "UPBhulekhApp/1.0")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: डेटा लोड नहीं हो पाया")
            }
            val json = JSONObject(body)
            val recordsArr = json.optJSONArray("records") ?: JSONArray()
            val records = ArrayList<MandiRecord>(recordsArr.length())
            for (i in 0 until recordsArr.length()) {
                val r = recordsArr.getJSONObject(i)
                records.add(
                    MandiRecord(
                        state = r.optString("state"),
                        district = r.optString("district"),
                        market = r.optString("market"),
                        commodity = r.optString("commodity"),
                        variety = r.optString("variety"),
                        grade = r.optString("grade"),
                        arrivalDate = r.optString("arrival_date"),
                        minPrice = parsePrice(r.opt("min_price")),
                        maxPrice = parsePrice(r.opt("max_price")),
                        modalPrice = parsePrice(r.opt("modal_price"))
                    )
                )
            }
            val result = MandiResult(
                records = records,
                total = json.optInt("total", records.size),
                updatedDate = json.optString("updated_date", ""),
                isSampleKey = isSampleKey,
                fetchedAtMillis = System.currentTimeMillis(),
                fromCache = false
            )
            if (district.isBlank() && commodity.isBlank() && records.isNotEmpty()) {
                saveCache(context, state, result)
            }
            result
        }
    }

    fun loadCache(context: Context, state: String): MandiResult? {
        val cacheKey = "mandi:${state.trim().lowercase()}"
        val raw = OnDemandCache.get(cacheKey, context)?.payload
            ?: context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_CACHE_PREFIX + state.lowercase(), null)
            ?: return null
        return try {
            val json = JSONObject(raw)
            val arr = json.optJSONArray("records") ?: return null
            val records = ArrayList<MandiRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val r = arr.getJSONObject(i)
                records.add(
                    MandiRecord(
                        state = r.optString("state"),
                        district = r.optString("district"),
                        market = r.optString("market"),
                        commodity = r.optString("commodity"),
                        variety = r.optString("variety"),
                        grade = r.optString("grade"),
                        arrivalDate = r.optString("arrival_date"),
                        minPrice = r.optInt("min_price", 0),
                        maxPrice = r.optInt("max_price", 0),
                        modalPrice = r.optInt("modal_price", 0)
                    )
                )
            }
            if (records.isEmpty()) return null
            MandiResult(
                records = records,
                total = json.optInt("total", records.size),
                updatedDate = json.optString("updated_date", ""),
                isSampleKey = json.optBoolean("is_sample_key", true),
                fetchedAtMillis = json.optLong("fetched_at", 0L),
                fromCache = true
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun saveCache(context: Context, state: String, result: MandiResult) {
        try {
            val arr = JSONArray()
            for (r in result.records) {
                arr.put(
                    JSONObject()
                        .put("state", r.state)
                        .put("district", r.district)
                        .put("market", r.market)
                        .put("commodity", r.commodity)
                        .put("variety", r.variety)
                        .put("grade", r.grade)
                        .put("arrival_date", r.arrivalDate)
                        .put("min_price", r.minPrice)
                        .put("max_price", r.maxPrice)
                        .put("modal_price", r.modalPrice)
                )
            }
            val obj = JSONObject()
                .put("total", result.total)
                .put("updated_date", result.updatedDate)
                .put("is_sample_key", result.isSampleKey)
                .put("fetched_at", result.fetchedAtMillis)
                .put("records", arr)
            val serialized = obj.toString()
            OnDemandCache.put("mandi", "mandi:${state.trim().lowercase()}", serialized, context)
        } catch (_: Exception) {
            // Best-effort offline cache.
        }
    }

    internal fun filterCacheKeysToRemove(allKeys: Set<String>): List<String> =
        allKeys.filter { it.startsWith(KEY_CACHE_PREFIX) }

    /** Removes only legacy `cache_*` keys; preserves `api_key` and `selected_state`. */
    fun clearCache(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val toRemove = filterCacheKeysToRemove(prefs.all.keys)
        if (toRemove.isNotEmpty()) {
            val editor = prefs.edit()
            toRemove.forEach { editor.remove(it) }
            editor.apply()
        }
        return toRemove.size
    }

    internal fun parsePrice(value: Any?): Int = when (value) {
        is Number -> value.toInt()
        is String -> value.trim().toDoubleOrNull()?.toInt() ?: 0
        else -> 0
    }

    private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")
}
