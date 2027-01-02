package com.upbhulekh.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

private val sharedCitizenClient = SharedHttp.client(
    connectTimeoutSec = 12,
    readTimeoutSec = 20,
    retryOnConnectionFailure = true
)

// ---- 1. Kisan Weather (Open-Meteo, zero key, zero captcha) ----

data class WeatherDistrict(
    val hindi: String,
    val english: String,
    val lat: Double,
    val lon: Double
)

data class WeatherDay(
    val date: String,
    val code: Int,
    val maxTemp: Double,
    val minTemp: Double,
    val rainProb: Int
)

data class WeatherResult(
    val district: WeatherDistrict,
    val observedTime: String,
    val temp: Double,
    val feelsLike: Double,
    val humidity: Int,
    val precipitation: Double,
    val windKmh: Double,
    val code: Int,
    val days: List<WeatherDay>,
    val fromCache: Boolean = false,
    val savedAtMs: Long = 0L
)

object WeatherApi {
    // Major coordinates for all 75 Uttar Pradesh districts.
    val districts: List<WeatherDistrict> = listOf(
        WeatherDistrict("आगरा", "Agra", 27.1767, 78.0081),
        WeatherDistrict("अलीगढ़", "Aligarh", 27.8974, 78.0880),
        WeatherDistrict("अम्बेडकरनगर", "Ambedkar Nagar", 26.4397, 82.5480),
        WeatherDistrict("अमेठी", "Amethi", 26.1542, 81.8142),
        WeatherDistrict("अमरोहा", "Amroha", 28.9044, 78.4673),
        WeatherDistrict("औरैया", "Auraiya", 26.4648, 79.5122),
        WeatherDistrict("अयोध्या", "Ayodhya", 26.7922, 82.1998),
        WeatherDistrict("आजमगढ़", "Azamgarh", 26.0739, 83.1859),
        WeatherDistrict("बागपत", "Baghpat", 28.9447, 77.2189),
        WeatherDistrict("बहराइच", "Bahraich", 27.5706, 81.5977),
        WeatherDistrict("बलिया", "Ballia", 25.7582, 84.1489),
        WeatherDistrict("बलरामपुर", "Balrampur", 27.4290, 82.1806),
        WeatherDistrict("बाँदा", "Banda", 25.4763, 80.3397),
        WeatherDistrict("बाराबंकी", "Barabanki", 26.9268, 81.1834),
        WeatherDistrict("बरेली", "Bareilly", 28.3670, 79.4304),
        WeatherDistrict("बस्ती", "Basti", 26.8140, 82.7630),
        WeatherDistrict("भदोही", "Bhadohi", 25.3939, 82.5706),
        WeatherDistrict("बिजनौर", "Bijnor", 29.3724, 78.1358),
        WeatherDistrict("बदायूँ", "Budaun", 28.0362, 79.1260),
        WeatherDistrict("बुलन्दशहर", "Bulandshahr", 28.4070, 77.8498),
        WeatherDistrict("चन्दौली", "Chandauli", 25.2582, 83.2683),
        WeatherDistrict("चित्रकूट", "Chitrakoot", 25.2028, 80.9163),
        WeatherDistrict("देवरिया", "Deoria", 26.5024, 83.7791),
        WeatherDistrict("एटा", "Etah", 27.5588, 78.6657),
        WeatherDistrict("इटावा", "Etawah", 26.7855, 79.0149),
        WeatherDistrict("फर्रूखाबाद", "Farrukhabad", 27.3906, 79.5801),
        WeatherDistrict("फतेहपुर", "Fatehpur", 25.9283, 80.8139),
        WeatherDistrict("फिरोजाबाद", "Firozabad", 27.1591, 78.3957),
        WeatherDistrict("गौतम बुद्ध नगर", "Gautam Buddha Nagar", 28.5355, 77.3910),
        WeatherDistrict("गाजियाबाद", "Ghaziabad", 28.6692, 77.4538),
        WeatherDistrict("गाजीपुर", "Ghazipur", 25.5878, 83.5783),
        WeatherDistrict("गोण्डा", "Gonda", 27.1340, 81.9619),
        WeatherDistrict("गोरखपुर", "Gorakhpur", 26.7606, 83.3732),
        WeatherDistrict("हमीरपुर", "Hamirpur", 25.9564, 80.1510),
        WeatherDistrict("हापुड़", "Hapur", 28.7306, 77.7759),
        WeatherDistrict("हरदोई", "Hardoi", 27.3942, 80.1310),
        WeatherDistrict("हाथरस", "Hathras", 27.5955, 78.0510),
        WeatherDistrict("जालौन", "Jalaun", 26.1430, 79.3360),
        WeatherDistrict("जौनपुर", "Jaunpur", 25.7464, 82.6837),
        WeatherDistrict("झांसी", "Jhansi", 25.4484, 78.5685),
        WeatherDistrict("कन्नौज", "Kannauj", 27.0514, 79.9136),
        WeatherDistrict("कानपुर देहात", "Kanpur Dehat", 26.3510, 79.9540),
        WeatherDistrict("कानपुर नगर", "Kanpur Nagar", 26.4499, 80.3319),
        WeatherDistrict("कासगंज", "Kasganj", 27.8087, 78.6458),
        WeatherDistrict("कौशाम्बी", "Kaushambi", 25.5316, 81.3752),
        WeatherDistrict("लखीमपुर खीरी", "Lakhimpur Kheri", 27.9462, 80.7787),
        WeatherDistrict("कुशीनगर", "Kushinagar", 26.7399, 83.8889),
        WeatherDistrict("ललितपुर", "Lalitpur", 24.6912, 78.4138),
        WeatherDistrict("लखनऊ", "Lucknow", 26.8467, 80.9462),
        WeatherDistrict("महराजगंज", "Maharajganj", 27.1449, 83.5620),
        WeatherDistrict("महोबा", "Mahoba", 25.2921, 79.8726),
        WeatherDistrict("मैनपुरी", "Mainpuri", 27.2286, 79.0258),
        WeatherDistrict("मथुरा", "Mathura", 27.4924, 77.6737),
        WeatherDistrict("मऊ", "Mau", 25.9417, 83.5611),
        WeatherDistrict("मेरठ", "Meerut", 28.9845, 77.7064),
        WeatherDistrict("मिर्जापुर", "Mirzapur", 25.1337, 82.5644),
        WeatherDistrict("मुरादाबाद", "Moradabad", 28.8386, 78.7733),
        WeatherDistrict("मुजफ्फरनगर", "Muzaffarnagar", 29.4727, 77.7085),
        WeatherDistrict("पीलीभीत", "Pilibhit", 28.6312, 79.8044),
        WeatherDistrict("प्रतापगढ़", "Pratapgarh", 25.8972, 81.9453),
        WeatherDistrict("प्रयागराज", "Prayagraj", 25.4358, 81.8463),
        WeatherDistrict("रायबरेली", "Raebareli", 26.2345, 81.2409),
        WeatherDistrict("रामपुर", "Rampur", 28.7983, 79.0220),
        WeatherDistrict("सहारनपुर", "Saharanpur", 29.9680, 77.5510),
        WeatherDistrict("संभल", "Sambhal", 28.5847, 78.5718),
        WeatherDistrict("सन्त कबीर नगर", "Sant Kabir Nagar", 26.7820, 83.0736),
        WeatherDistrict("शाहजहाँपुर", "Shahjahanpur", 27.8837, 79.9122),
        WeatherDistrict("शामली", "Shamli", 29.4500, 77.3100),
        WeatherDistrict("श्रावस्ती", "Shravasti", 27.5060, 82.0550),
        WeatherDistrict("सिद्धार्थनगर", "Siddharthnagar", 27.2720, 82.8210),
        WeatherDistrict("सीतापुर", "Sitapur", 27.5706, 80.6820),
        WeatherDistrict("सोनभद्र", "Sonbhadra", 24.6889, 83.0616),
        WeatherDistrict("सुल्तानपुर", "Sultanpur", 26.2648, 82.0727),
        WeatherDistrict("उन्नाव", "Unnao", 26.5393, 80.4878),
        WeatherDistrict("वाराणसी", "Varanasi", 25.3176, 82.9739)
    )

    fun weatherLabelHi(code: Int): String = when (code) {
        0 -> "साफ़ आसमान ☀️"
        1, 2 -> "हल्के बादल 🌤️"
        3 -> "घने बादल ☁️"
        45, 48 -> "कोहरा / धुंध 🌫️"
        51, 53, 55, 56, 57 -> "हल्की बूंदाबांदी 🌦️"
        61, 63, 65, 66, 67 -> "बारिश 🌧️"
        71, 73, 75, 77 -> "बर्फबारी ❄️"
        80, 81, 82 -> "तेज़ बौछारें 🌧️"
        95, 96, 99 -> "आंधी / गरज के साथ बारिश ⛈️"
        else -> "सामान्य मौसम"
    }

    private fun weatherCacheKey(district: WeatherDistrict) = "weather:${district.english.lowercase()}"

    private fun parseWeatherJson(district: WeatherDistrict, raw: String, fromCache: Boolean, savedAtMs: Long): WeatherResult {
        val json = JSONObject(raw)
        val cur = json.getJSONObject("current")
        val daily = json.getJSONObject("daily")
        val times = daily.getJSONArray("time")
        val codes = daily.getJSONArray("weather_code")
        val maxArr = daily.getJSONArray("temperature_2m_max")
        val minArr = daily.getJSONArray("temperature_2m_min")
        val rainArr = daily.getJSONArray("precipitation_probability_max")
        val days = buildList {
            for (i in 0 until times.length()) {
                add(
                    WeatherDay(
                        date = times.optString(i),
                        code = codes.optInt(i, 0),
                        maxTemp = maxArr.optDouble(i, 0.0),
                        minTemp = minArr.optDouble(i, 0.0),
                        rainProb = rainArr.optInt(i, 0)
                    )
                )
            }
        }
        return WeatherResult(
            district = district,
            observedTime = cur.optString("time"),
            temp = cur.optDouble("temperature_2m", 0.0),
            feelsLike = cur.optDouble("apparent_temperature", 0.0),
            humidity = cur.optInt("relative_humidity_2m", 0),
            precipitation = cur.optDouble("precipitation", 0.0),
            windKmh = cur.optDouble("wind_speed_10m", 0.0),
            code = cur.optInt("weather_code", 0),
            days = days,
            fromCache = fromCache,
            savedAtMs = savedAtMs
        )
    }

    fun loadCachedForecast(district: WeatherDistrict): WeatherResult? {
        val entry = OnDemandCache.get(weatherCacheKey(district)) ?: return null
        return runCatching {
            parseWeatherJson(district, entry.payload, fromCache = true, savedAtMs = entry.savedAtMs)
        }.getOrNull()
    }

    suspend fun fetchForecast(district: WeatherDistrict): WeatherResult = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${district.lat}&longitude=${district.lon}" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=Asia%2FKolkata&forecast_days=7"
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "UPInfoHub/1.12")
            .build()
        sharedCitizenClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val raw = resp.body?.string().orEmpty()
            val parsed = parseWeatherJson(district, raw, fromCache = false, savedAtMs = System.currentTimeMillis())
            OnDemandCache.put("weather", weatherCacheKey(district), raw)
            parsed
        }
    }
}

// ---- 2. India Post PIN Code & Post Office Lookup ----

data class PostOfficeItem(
    val name: String,
    val branchType: String,
    val deliveryStatus: String,
    val block: String,
    val district: String,
    val division: String,
    val state: String,
    val pincode: String
)

object PostalPinApi {
    private fun pinCacheKey(query: String) = "pin:${query.trim().lowercase()}"

    private fun JSONObject.safeStr(key: String, fallback: String = ""): String =
        if (isNull(key)) fallback else optString(key, fallback).let { if (it == "null") fallback else it }

    private fun parsePinResponse(raw: String): List<PostOfficeItem> {
        val arr = JSONArray(raw)
        val first = arr.optJSONObject(0) ?: return emptyList()
        if (first.optString("Status") != "Success") return emptyList()
        val offices = first.optJSONArray("PostOffice") ?: return emptyList()
        return buildList {
            for (i in 0 until offices.length()) {
                val o = offices.optJSONObject(i) ?: continue
                add(
                    PostOfficeItem(
                        name = o.safeStr("Name"),
                        branchType = o.safeStr("BranchType"),
                        deliveryStatus = o.safeStr("DeliveryStatus"),
                        block = o.safeStr("Block"),
                        district = o.safeStr("District"),
                        division = o.safeStr("Division"),
                        state = o.safeStr("State"),
                        pincode = o.safeStr("Pincode")
                    )
                )
            }
        }
    }

    suspend fun search(query: String): List<PostOfficeItem> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        val isPin = clean.length == 6 && clean.all { it.isDigit() }
        val encoded = URLEncoder.encode(clean, "UTF-8").replace("+", "%20")
        val url = if (isPin) {
            "https://api.postalpincode.in/pincode/$encoded"
        } else {
            "https://api.postalpincode.in/postoffice/$encoded"
        }
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "UPInfoHub/1.12")
            .build()
        try {
            sharedCitizenClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) throw IllegalStateException("Empty response")
                val items = parsePinResponse(raw)
                if (items.isNotEmpty()) {
                    OnDemandCache.put("pin", pinCacheKey(clean), raw)
                }
                items
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            val cached = OnDemandCache.get(pinCacheKey(clean))
            if (cached != null) {
                runCatching { parsePinResponse(cached.payload) }.getOrElse { throw e }
            } else {
                throw e
            }
        }
    }
}

// ---- 3. Bank IFSC Lookup (Razorpay Public API) ----

data class IfscInfo(
    val ifsc: String,
    val bank: String,
    val branch: String,
    val address: String,
    val city: String,
    val district: String,
    val state: String,
    val micr: String,
    val contact: String,
    val upi: Boolean,
    val imps: Boolean,
    val neft: Boolean,
    val rtgs: Boolean
)

object IfscApi {
    private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")
    private fun ifscCacheKey(code: String) = "ifsc:${code.trim().uppercase(Locale.ROOT)}"
    private fun JSONObject.safeStr(key: String, fallback: String = ""): String =
        if (isNull(key)) fallback else optString(key, fallback).let { if (it == "null") fallback else it }

    private fun parseIfscJson(clean: String, raw: String): IfscInfo {
        val o = JSONObject(raw)
        return IfscInfo(
            ifsc = o.safeStr("IFSC", clean).ifBlank { clean },
            bank = o.safeStr("BANK"),
            branch = o.safeStr("BRANCH"),
            address = o.safeStr("ADDRESS"),
            city = o.safeStr("CITY"),
            district = o.safeStr("DISTRICT"),
            state = o.safeStr("STATE"),
            micr = o.safeStr("MICR"),
            contact = o.safeStr("CONTACT"),
            upi = o.optBoolean("UPI", false),
            imps = o.optBoolean("IMPS", false),
            neft = o.optBoolean("NEFT", false),
            rtgs = o.optBoolean("RTGS", false)
        )
    }

    suspend fun lookup(ifscCode: String): IfscInfo = withContext(Dispatchers.IO) {
        val clean = ifscCode.trim().uppercase(Locale.ROOT)
        if (!IFSC_REGEX.matches(clean)) {
            throw IllegalStateException("सही 11 अंकों का IFSC कोड दर्ज करें (जैसे SBIN0000125)।")
        }
        val req = Request.Builder()
            .url("https://ifsc.razorpay.com/$clean")
            .header("Accept", "application/json")
            .header("User-Agent", "UPInfoHub/1.12")
            .build()
        try {
            sharedCitizenClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    throw IllegalStateException("यह IFSC कोड नहीं मिला। कृपया कोड दोबारा जांचें।")
                }
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) throw IllegalStateException("Empty response")
                val parsed = parseIfscJson(clean, raw)
                OnDemandCache.put("ifsc", ifscCacheKey(clean), raw)
                parsed
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            if (e.message?.contains("नहीं मिला") == true) throw e
            val cached = OnDemandCache.get(ifscCacheKey(clean))
            if (cached != null) runCatching { parseIfscJson(clean, cached.payload) }.getOrElse { throw e }
            else throw e
        } catch (e: Exception) {
            val cached = OnDemandCache.get(ifscCacheKey(clean))
            if (cached != null) runCatching { parseIfscJson(clean, cached.payload) }.getOrElse { throw e }
            else throw e
        }
    }
}
