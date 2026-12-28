package com.upbhulekh.app.data

import android.content.Context
import org.json.JSONArray

/**
 * Quick-access pinned home service IDs (max 6) persisted in SharedPreferences
 * and optionally included in BackupManager JSON exports (`schemaVersion = 1`).
 */
object PinnedServices {
    private const val PREFS = "up_info_hub_pins"
    private const val KEY_IDS = "pinned_service_ids"
    const val MAX_PINS = 6

    fun encodeIds(ids: List<String>, maxPins: Int = MAX_PINS): String {
        val cleaned = normalize(ids, maxPins)
        val arr = JSONArray()
        cleaned.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeIds(raw: String?, maxPins: Int = MAX_PINS): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id.isNotEmpty()) add(id)
                }
            }
            normalize(list, maxPins)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun toggleId(current: List<String>, id: String, maxPins: Int = MAX_PINS): List<String> {
        val cleanId = id.trim()
        val normalized = normalize(current, maxPins)
        if (cleanId.isEmpty()) return normalized
        return if (cleanId in normalized) {
            normalized.filterNot { it == cleanId }
        } else {
            (normalized + cleanId).take(maxPins)
        }
    }

    fun normalize(ids: List<String>, maxPins: Int = MAX_PINS): List<String> =
        ids.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxPins)

    fun load(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_IDS, null)
        return decodeIds(raw)
    }

    fun save(context: Context, ids: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_IDS, encodeIds(ids)).apply()
    }

    fun toggle(context: Context, id: String): List<String> {
        val next = toggleId(load(context), id)
        save(context, next)
        return next
    }
}
