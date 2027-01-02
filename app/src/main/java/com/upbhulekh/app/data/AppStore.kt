package com.upbhulekh.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class FavoriteVillage(val district: District, val tehsil: Tehsil, val village: Village) {
    val id: String get() = "${district.code}|${tehsil.code}|${village.code}"
}

data class FavoriteOwner(
    val district: District,
    val tehsil: Tehsil,
    val village: Village,
    val name: String,
    val father: String
) {
    val id: String get() = "${village.code}|$name|$father"
}

data class MonitoredKhata(
    val district: District,
    val tehsil: Tehsil,
    val village: Village,
    val khata: String,
    val uniqueCode: String,
    val ownerLabel: String,
    val totalArea: Double,
    val ownerCount: Int,
    val khasraCount: Int,
    val chargeCount: Int,
    val pendingCaseCount: Int,
    val remarkCount: Int,
    val snapshotSignature: String,
    val checkedAtMs: Long,
    val lastChanges: List<String> = emptyList()
) {
    val id: String get() = "${village.code}|$khata|$uniqueCode"
}

data class UpdateInfo(
    val buildNumber: Int,
    val tagName: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?
)

/**
 * Local persistence for Pinned Villages, Pinned Owners, Khatauni Change Monitor,
 * and GitHub Release in-app update checking.
 */
object AppStore {
    private const val PREFS = "bhulekh_store"
    private const val KEY_FAV_VILLAGES = "fav_villages_v1"
    private const val KEY_FAV_OWNERS = "fav_owners_v1"
    private const val KEY_MONITOR = "monitor_khatas_v1"

    private val httpClient = SharedHttp.client(
        connectTimeoutSec = 8,
        readTimeoutSec = 10
    )

    private fun districtToJson(d: District) = JSONObject()
        .put("code", d.code).put("hindi", d.hindi).put("english", d.english)

    private fun districtFromJson(o: JSONObject) =
        District(o.optString("code"), o.optString("hindi"), o.optString("english"))

    private fun tehsilToJson(t: Tehsil) = JSONObject()
        .put("code", t.code).put("hindi", t.hindi).put("english", t.english)

    private fun tehsilFromJson(o: JSONObject) =
        Tehsil(o.optString("code"), o.optString("hindi"), o.optString("english"))

    private fun villageToJson(v: Village) = JSONObject()
        .put("code", v.code).put("hindi", v.hindi).put("english", v.english).put("pargana", v.pargana)

    private fun villageFromJson(o: JSONObject) =
        Village(o.optString("code"), o.optString("hindi"), o.optString("english"), o.optString("pargana"))

    fun totalAreaOf(detail: RorDetail): Double =
        detail.khasras.sumOf { it.second.trim().toDoubleOrNull() ?: 0.0 }

    fun signatureOf(detail: RorDetail): String {
        val owners = detail.owners.joinToString(";") { "${it.name}|${it.father}|${it.hissa}" }
        val remarks = detail.remarks.joinToString(";")
        val charges = detail.chargeTexts.joinToString(";")
        val pending = detail.pendingCaseTexts.joinToString(";")
        return String.format(java.util.Locale.US, "%.6f#%s#%s#%s#%s", totalAreaOf(detail), owners, charges, pending, remarks)
    }

    fun diffMonitored(prev: MonitoredKhata, live: RorDetail): List<String> {
        val diffs = mutableListOf<String>()
        val liveArea = totalAreaOf(live)
        if (kotlin.math.abs(liveArea - prev.totalArea) > 0.000001) {
            diffs.add(String.format(java.util.Locale.US, "क्षेत्रफल बदला: %.6f → %.6f हे.", prev.totalArea, liveArea))
        }
        if (live.owners.size != prev.ownerCount) {
            diffs.add("खातेदार संख्या बदली: ${prev.ownerCount} → ${live.owners.size}")
        }
        if (live.khasraDetails.size != prev.khasraCount) {
            diffs.add("गाटा संख्या बदली: ${prev.khasraCount} → ${live.khasraDetails.size}")
        }
        if (live.chargeTexts.size != prev.chargeCount) {
            diffs.add("बंधक/भार (18.1) बदले: ${prev.chargeCount} → ${live.chargeTexts.size}")
        }
        if (live.pendingCaseTexts.size != prev.pendingCaseCount) {
            diffs.add("विचाराधीन वाद (17) बदले: ${prev.pendingCaseCount} → ${live.pendingCaseTexts.size}")
        }
        if (live.remarks.size != prev.remarkCount) {
            diffs.add("टिप्पणी/आदेश बदले: ${prev.remarkCount} → ${live.remarks.size}")
        }
        if (diffs.isEmpty() && signatureOf(live) != prev.snapshotSignature) {
            diffs.add("रिकॉर्ड के विवरण/हिस्से/आदेश टेक्स्ट में बदलाव मिला।")
        }
        return diffs
    }

    fun loadFavoriteVillages(context: Context): List<FavoriteVillage> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_FAV_VILLAGES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                FavoriteVillage(
                    districtFromJson(o.getJSONObject("district")),
                    tehsilFromJson(o.getJSONObject("tehsil")),
                    villageFromJson(o.getJSONObject("village"))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveFavoriteVillages(context: Context, list: List<FavoriteVillage>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("district", districtToJson(it.district))
                    .put("tehsil", tehsilToJson(it.tehsil))
                    .put("village", villageToJson(it.village))
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_FAV_VILLAGES, arr.toString()).apply()
    }

    fun toggleFavoriteVillage(context: Context, item: FavoriteVillage): Boolean {
        val list = loadFavoriteVillages(context).toMutableList()
        val idx = list.indexOfFirst { it.id == item.id }
        val added = if (idx >= 0) {
            list.removeAt(idx); false
        } else {
            list.add(0, item); true
        }
        saveFavoriteVillages(context, list)
        return added
    }

    fun loadFavoriteOwners(context: Context): List<FavoriteOwner> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_FAV_OWNERS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                FavoriteOwner(
                    districtFromJson(o.getJSONObject("district")),
                    tehsilFromJson(o.getJSONObject("tehsil")),
                    villageFromJson(o.getJSONObject("village")),
                    o.optString("name"),
                    o.optString("father")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveFavoriteOwners(context: Context, list: List<FavoriteOwner>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("district", districtToJson(it.district))
                    .put("tehsil", tehsilToJson(it.tehsil))
                    .put("village", villageToJson(it.village))
                    .put("name", it.name)
                    .put("father", it.father)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_FAV_OWNERS, arr.toString()).apply()
    }

    fun toggleFavoriteOwner(context: Context, item: FavoriteOwner): Boolean {
        val list = loadFavoriteOwners(context).toMutableList()
        val idx = list.indexOfFirst { it.id == item.id }
        val added = if (idx >= 0) {
            list.removeAt(idx); false
        } else {
            list.add(0, item); true
        }
        saveFavoriteOwners(context, list)
        return added
    }

    fun loadMonitored(context: Context): List<MonitoredKhata> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MONITOR, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val changesArr = o.optJSONArray("lastChanges")
                val changes = if (changesArr != null) {
                    List(changesArr.length()) { j -> changesArr.optString(j) }
                } else emptyList()
                MonitoredKhata(
                    district = districtFromJson(o.getJSONObject("district")),
                    tehsil = tehsilFromJson(o.getJSONObject("tehsil")),
                    village = villageFromJson(o.getJSONObject("village")),
                    khata = o.optString("khata"),
                    uniqueCode = o.optString("uniqueCode"),
                    ownerLabel = o.optString("ownerLabel"),
                    totalArea = o.optDouble("totalArea", 0.0),
                    ownerCount = o.optInt("ownerCount", 0),
                    khasraCount = o.optInt("khasraCount", 0),
                    chargeCount = o.optInt("chargeCount", 0),
                    pendingCaseCount = o.optInt("pendingCaseCount", 0),
                    remarkCount = o.optInt("remarkCount", 0),
                    snapshotSignature = o.optString("snapshotSignature"),
                    checkedAtMs = o.optLong("checkedAtMs", 0L),
                    lastChanges = changes
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMonitored(context: Context, list: List<MonitoredKhata>) {
        val arr = JSONArray()
        list.forEach { m ->
            val changesArr = JSONArray()
            m.lastChanges.forEach { changesArr.put(it) }
            arr.put(
                JSONObject()
                    .put("district", districtToJson(m.district))
                    .put("tehsil", tehsilToJson(m.tehsil))
                    .put("village", villageToJson(m.village))
                    .put("khata", m.khata)
                    .put("uniqueCode", m.uniqueCode)
                    .put("ownerLabel", m.ownerLabel)
                    .put("totalArea", m.totalArea)
                    .put("ownerCount", m.ownerCount)
                    .put("khasraCount", m.khasraCount)
                    .put("chargeCount", m.chargeCount)
                    .put("pendingCaseCount", m.pendingCaseCount)
                    .put("remarkCount", m.remarkCount)
                    .put("snapshotSignature", m.snapshotSignature)
                    .put("checkedAtMs", m.checkedAtMs)
                    .put("lastChanges", changesArr)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_MONITOR, arr.toString()).apply()
    }

    fun addOrUpdateMonitored(
        context: Context,
        district: District,
        tehsil: Tehsil,
        village: Village,
        khata: String,
        uniqueCode: String,
        ownerLabel: String,
        detail: RorDetail
    ): Boolean {
        val list = loadMonitored(context).toMutableList()
        val id = "${village.code}|$khata|$uniqueCode"
        val entry = MonitoredKhata(
            district = district,
            tehsil = tehsil,
            village = village,
            khata = khata,
            uniqueCode = uniqueCode,
            ownerLabel = ownerLabel,
            totalArea = totalAreaOf(detail),
            ownerCount = detail.owners.size,
            khasraCount = detail.khasraDetails.size,
            chargeCount = detail.chargeTexts.size,
            pendingCaseCount = detail.pendingCaseTexts.size,
            remarkCount = detail.remarks.size,
            snapshotSignature = signatureOf(detail),
            checkedAtMs = System.currentTimeMillis()
        )
        val idx = list.indexOfFirst { it.id == id }
        val added = if (idx >= 0) {
            list[idx] = entry; false
        } else {
            list.add(0, entry); true
        }
        saveMonitored(context, list)
        return added
    }

    fun removeMonitored(context: Context, id: String) {
        val list = loadMonitored(context).filterNot { it.id == id }
        saveMonitored(context, list)
    }

    /** Returns all cached IGRSUP Registry rows stored in SharedPreferences("registry_cache"). */
    fun searchCachedRegistry(context: Context, query: String): List<RegistryRow> {
        val prefs = context.getSharedPreferences("registry_cache", Context.MODE_PRIVATE)
        val hits = mutableListOf<RegistryRow>()
        for ((_, raw) in prefs.all) {
            val s = raw as? String ?: continue
            try {
                val obj = JSONObject(s)
                val rowsJson = obj.optJSONArray("rows") ?: continue
                for (i in 0 until rowsJson.length()) {
                    val cellsArr = rowsJson.optJSONArray(i) ?: continue
                    val cells = List(cellsArr.length()) { j -> cellsArr.optString(j) }
                    if (HindiMatcher.matches(query, cells.joinToString(" "))) {
                        hits.add(RegistryRow(cells))
                    }
                }
            } catch (_: Exception) { }
        }
        return hits
    }

    fun currentVersionCode(context: Context): Int = try {
        val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            pInfo.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            pInfo.versionCode
        }
    } catch (_: Exception) {
        0
    }

    fun currentVersionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.12"
    } catch (_: Exception) {
        "1.12"
    }

    suspend fun checkForAppUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://api.github.com/repos/Vrbx84/up-info-hub/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "UPInfoHubAndroid")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val obj = JSONObject(body)
                val tag = obj.optString("tag_name")
                val num = Regex("(\\d+)").find(tag)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                var apkUrl: String? = null
                val assets = obj.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val name = a.optString("name").lowercase()
                        if (name.endsWith(".apk")) {
                            apkUrl = a.optString("browser_download_url").takeIf { it.isNotBlank() }
                            break
                        }
                    }
                }
                UpdateInfo(
                    buildNumber = num,
                    tagName = tag,
                    releaseUrl = obj.optString("html_url")
                        .ifBlank { "https://github.com/Vrbx84/up-info-hub/releases/latest" },
                    apkDownloadUrl = apkUrl
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}
