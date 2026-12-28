package com.upbhulekh.app.data

import android.content.Context
import com.upbhulekh.app.ui.Preset
import com.upbhulekh.app.ui.loadRecent
import com.upbhulekh.app.ui.saveRecent
import com.upbhulekh.app.ui.theme.AppThemePreset
import com.upbhulekh.app.ui.theme.loadSavedTheme
import com.upbhulekh.app.ui.theme.saveTheme
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val schemaVersion: Int,
    val app: String,
    val exportedAtMs: Long,
    val themeId: String?,
    val mandiState: String?,
    val recent: Preset?,
    val favVillages: List<FavoriteVillage>,
    val favOwners: List<FavoriteOwner>,
    val monitored: List<MonitoredKhata>,
    val pinnedServiceIds: List<String> = emptyList()
)

data class BackupRestoreSummary(
    val favVillagesCount: Int,
    val favOwnersCount: Int,
    val monitoredCount: Int,
    val themeRestored: Boolean,
    val recentRestored: Boolean,
    val pinnedServicesCount: Int = 0
)

/**
 * Versioned local JSON backup & restore (`schemaVersion = 1`).
 * Never exports JWT/session tokens or custom API keys.
 * Pure encode/decode helpers are kept Android-free for JVM unit testing.
 */
object BackupManager {
    const val SCHEMA_VERSION = 1
    const val APP_ID = "up-info-hub"

    private fun districtToJson(d: District) = JSONObject()
        .put("code", d.code).put("hindi", d.hindi).put("english", d.english)

    private fun districtFromJson(o: JSONObject?): District? {
        o ?: return null
        val code = o.optString("code")
        if (code.isBlank()) return null
        return District(code, o.optString("hindi"), o.optString("english"))
    }

    private fun tehsilToJson(t: Tehsil) = JSONObject()
        .put("code", t.code).put("hindi", t.hindi).put("english", t.english)

    private fun tehsilFromJson(o: JSONObject?): Tehsil? {
        o ?: return null
        val code = o.optString("code")
        if (code.isBlank()) return null
        return Tehsil(code, o.optString("hindi"), o.optString("english"))
    }

    private fun villageToJson(v: Village) = JSONObject()
        .put("code", v.code).put("hindi", v.hindi).put("english", v.english).put("pargana", v.pargana)

    private fun villageFromJson(o: JSONObject?): Village? {
        o ?: return null
        val code = o.optString("code")
        if (code.isBlank()) return null
        return Village(code, o.optString("hindi"), o.optString("english"), o.optString("pargana"))
    }

    fun buildBackupJson(payload: BackupPayload): String {
        val root = JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("app", APP_ID)
            .put("exportedAt", payload.exportedAtMs)
        payload.themeId?.let { root.put("themeId", it) }
        payload.mandiState?.let { root.put("mandiState", it) }
        payload.recent?.let { p ->
            root.put(
                "recent",
                JSONObject()
                    .put("district", districtToJson(p.district))
                    .put("tehsil", tehsilToJson(p.tehsil))
                    .put("village", villageToJson(p.village))
            )
        }
        val fvArr = JSONArray()
        payload.favVillages.forEach {
            fvArr.put(
                JSONObject()
                    .put("district", districtToJson(it.district))
                    .put("tehsil", tehsilToJson(it.tehsil))
                    .put("village", villageToJson(it.village))
            )
        }
        root.put("favVillages", fvArr)

        val foArr = JSONArray()
        payload.favOwners.forEach {
            foArr.put(
                JSONObject()
                    .put("district", districtToJson(it.district))
                    .put("tehsil", tehsilToJson(it.tehsil))
                    .put("village", villageToJson(it.village))
                    .put("name", it.name)
                    .put("father", it.father)
            )
        }
        root.put("favOwners", foArr)

        val mArr = JSONArray()
        payload.monitored.forEach { m ->
            val changesArr = JSONArray()
            m.lastChanges.forEach { changesArr.put(it) }
            mArr.put(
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
        root.put("monitored", mArr)
        if (payload.pinnedServiceIds.isNotEmpty()) {
            val pArr = JSONArray()
            PinnedServices.normalize(payload.pinnedServiceIds).forEach { pArr.put(it) }
            root.put("pinnedServiceIds", pArr)
        }
        return root.toString(2)
    }

    /** Strictly validates schema before allowing any preference writes. */
    fun parseAndValidateBackup(raw: String): BackupPayload {
        if (raw.isBlank()) throw IllegalArgumentException("बैकअप फ़ाइल खाली है।")
        val root = try {
            JSONObject(raw)
        } catch (_: Exception) {
            throw IllegalArgumentException("अमान्य JSON फ़ाइल।")
        }
        if (root.optString("app") != APP_ID) {
            throw IllegalArgumentException("यह UP Info Hub की बैकअप फ़ाइल नहीं है।")
        }
        val ver = root.optInt("schemaVersion", -1)
        if (ver != SCHEMA_VERSION) {
            throw IllegalArgumentException("असमर्थित बैकअप वर्ज़न ($ver)।")
        }

        val recentObj = root.optJSONObject("recent")
        val recent = if (recentObj != null) {
            val d = districtFromJson(recentObj.optJSONObject("district"))
            val t = tehsilFromJson(recentObj.optJSONObject("tehsil"))
            val v = villageFromJson(recentObj.optJSONObject("village"))
            if (d != null && t != null && v != null) Preset(d, t, v) else null
        } else null

        val fvArr = root.optJSONArray("favVillages") ?: JSONArray()
        val favVillages = buildList {
            for (i in 0 until fvArr.length()) {
                val o = fvArr.optJSONObject(i) ?: continue
                val d = districtFromJson(o.optJSONObject("district")) ?: continue
                val t = tehsilFromJson(o.optJSONObject("tehsil")) ?: continue
                val v = villageFromJson(o.optJSONObject("village")) ?: continue
                add(FavoriteVillage(d, t, v))
            }
        }

        val foArr = root.optJSONArray("favOwners") ?: JSONArray()
        val favOwners = buildList {
            for (i in 0 until foArr.length()) {
                val o = foArr.optJSONObject(i) ?: continue
                val d = districtFromJson(o.optJSONObject("district")) ?: continue
                val t = tehsilFromJson(o.optJSONObject("tehsil")) ?: continue
                val v = villageFromJson(o.optJSONObject("village")) ?: continue
                val name = o.optString("name")
                if (name.isBlank()) continue
                add(FavoriteOwner(d, t, v, name, o.optString("father")))
            }
        }

        val mArr = root.optJSONArray("monitored") ?: JSONArray()
        val monitored = buildList {
            for (i in 0 until mArr.length()) {
                val o = mArr.optJSONObject(i) ?: continue
                val d = districtFromJson(o.optJSONObject("district")) ?: continue
                val t = tehsilFromJson(o.optJSONObject("tehsil")) ?: continue
                val v = villageFromJson(o.optJSONObject("village")) ?: continue
                val khata = o.optString("khata")
                if (khata.isBlank()) continue
                val cArr = o.optJSONArray("lastChanges")
                val changes = if (cArr != null) List(cArr.length()) { j -> cArr.optString(j) } else emptyList()
                add(
                    MonitoredKhata(
                        district = d,
                        tehsil = t,
                        village = v,
                        khata = khata,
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
                )
            }
        }

        val pArr = root.optJSONArray("pinnedServiceIds")
        val pinnedIds = if (pArr != null) {
            PinnedServices.normalize(List(pArr.length()) { i -> pArr.optString(i) })
        } else emptyList()

        return BackupPayload(
            schemaVersion = ver,
            app = APP_ID,
            exportedAtMs = root.optLong("exportedAt", 0L),
            themeId = root.optString("themeId").takeIf { it.isNotBlank() },
            mandiState = root.optString("mandiState").takeIf { it.isNotBlank() },
            recent = recent,
            favVillages = favVillages,
            favOwners = favOwners,
            monitored = monitored,
            pinnedServiceIds = pinnedIds
        )
    }

    /** Deduplicated merge preserving existing entries not present in the backup. */
    fun mergeFavVillages(existing: List<FavoriteVillage>, incoming: List<FavoriteVillage>): List<FavoriteVillage> {
        val map = LinkedHashMap<String, FavoriteVillage>()
        existing.forEach { map[it.id] = it }
        incoming.forEach { map.putIfAbsent(it.id, it) }
        return map.values.toList()
    }

    fun mergeFavOwners(existing: List<FavoriteOwner>, incoming: List<FavoriteOwner>): List<FavoriteOwner> {
        val map = LinkedHashMap<String, FavoriteOwner>()
        existing.forEach { map[it.id] = it }
        incoming.forEach { map.putIfAbsent(it.id, it) }
        return map.values.toList()
    }

    fun mergeMonitored(existing: List<MonitoredKhata>, incoming: List<MonitoredKhata>): List<MonitoredKhata> {
        val map = LinkedHashMap<String, MonitoredKhata>()
        existing.forEach { map[it.id] = it }
        incoming.forEach { m ->
            val prev = map[m.id]
            if (prev == null || m.checkedAtMs > prev.checkedAtMs) {
                map[m.id] = m
            }
        }
        return map.values.toList()
    }

    fun exportFromDevice(context: Context): String {
        val payload = BackupPayload(
            schemaVersion = SCHEMA_VERSION,
            app = APP_ID,
            exportedAtMs = System.currentTimeMillis(),
            themeId = loadSavedTheme(context).id,
            mandiState = MandiApi.loadSavedState(context).english,
            recent = loadRecent(context),
            favVillages = AppStore.loadFavoriteVillages(context),
            favOwners = AppStore.loadFavoriteOwners(context),
            monitored = AppStore.loadMonitored(context),
            pinnedServiceIds = PinnedServices.load(context)
        )
        return buildBackupJson(payload)
    }

    fun importToDevice(context: Context, rawJson: String): BackupRestoreSummary {
        val parsed = parseAndValidateBackup(rawJson)

        val existingFv = AppStore.loadFavoriteVillages(context)
        val mergedFv = mergeFavVillages(existingFv, parsed.favVillages)
        AppStore.saveFavoriteVillages(context, mergedFv)

        val existingFo = AppStore.loadFavoriteOwners(context)
        val mergedFo = mergeFavOwners(existingFo, parsed.favOwners)
        AppStore.saveFavoriteOwners(context, mergedFo)

        val existingM = AppStore.loadMonitored(context)
        val mergedM = mergeMonitored(existingM, parsed.monitored)
        AppStore.saveMonitored(context, mergedM)

        var themeRestored = false
        parsed.themeId?.let { tid ->
            val preset = AppThemePreset.entries.firstOrNull { it.id == tid }
            if (preset != null) {
                saveTheme(context, preset)
                themeRestored = true
            }
        }

        parsed.mandiState?.let { ms ->
            MandiApi.states.firstOrNull { it.english.equals(ms, ignoreCase = true) }?.let {
                MandiApi.saveSelectedState(context, it)
            }
        }

        var recentRestored = false
        parsed.recent?.let {
            saveRecent(context, it)
            recentRestored = true
        }

        if (parsed.pinnedServiceIds.isNotEmpty()) {
            val mergedPins = PinnedServices.normalize(
                PinnedServices.load(context) + parsed.pinnedServiceIds
            )
            PinnedServices.save(context, mergedPins)
        }

        return BackupRestoreSummary(
            favVillagesCount = parsed.favVillages.size,
            favOwnersCount = parsed.favOwners.size,
            monitoredCount = parsed.monitored.size,
            themeRestored = themeRestored,
            recentRestored = recentRestored,
            pinnedServicesCount = parsed.pinnedServiceIds.size
        )
    }
}
