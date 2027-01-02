package com.upbhulekh.app.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Locale

data class CachedEntry(
    val key: String,
    val category: String,
    val savedAtMs: Long,
    val payload: String
)

data class CacheStats(
    val itemCount: Int,
    val totalBytes: Long
)

/**
 * Pure Android-free persistent LRU cache stored inside [cacheDir] as SHA-256
 * hashed JSON files with atomic `.tmp` rename writes and a strict byte cap.
 */
class OnDemandCacheCore(
    val cacheDir: File,
    val maxBytes: Long = DEFAULT_MAX_BYTES,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val lock = Any()

    companion object {
        const val DEFAULT_MAX_BYTES: Long = 50L * 1024L * 1024L // 50 MB hard cap
        const val SUBDIR_NAME = "api_cache"

        fun sha256Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                sb.append(String.format(Locale.US, "%02x", b))
            }
            return sb.toString()
        }

        fun formatSizeHi(bytes: Long): String {
            val safe = bytes.coerceAtLeast(0L)
            return when {
                safe < 1024L -> "$safe B"
                safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
                else -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            }
        }

        fun formatTimeAgoHi(savedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
            if (savedAtMs <= 0L) return "पहले सेव"
            val diffSec = ((nowMs - savedAtMs) / 1000L).coerceAtLeast(0L)
            return when {
                diffSec < 60L -> "अभी"
                diffSec < 3600L -> "${diffSec / 60L} मिनट पहले"
                diffSec < 86_400L -> "${diffSec / 3600L} घंटे पहले"
                else -> "${diffSec / 86_400L} दिन पहले"
            }
        }

        fun offlinePillLabel(savedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String =
            "ऑफलाइन सेव डेटा • ${formatTimeAgoHi(savedAtMs, nowMs)}"
    }

    private fun entryFile(key: String): File = File(cacheDir, "${sha256Hex(key)}.json")

    fun put(category: String, key: String, payload: String): Boolean {
        val cleanKey = key.trim()
        val cleanCategory = category.trim().ifEmpty { "general" }
        // Never cache blank, error-marker, or malformed empty payloads
        if (cleanKey.isEmpty() || payload.isBlank()) return false
        if (cleanCategory.equals("captcha", ignoreCase = true)) return false

        synchronized(lock) {
            if (!cacheDir.exists() && !cacheDir.mkdirs()) return false
            val now = clock()
            val wrapper = JSONObject()
                .put("savedAtMs", now)
                .put("key", cleanKey)
                .put("category", cleanCategory)
                .put("payload", payload)
            val target = entryFile(cleanKey)
            val tmp = File(cacheDir, "${target.name}.${now}.tmp")
            return try {
                tmp.writeText(wrapper.toString(), Charsets.UTF_8)
                if (tmp.length() > maxBytes) {
                    tmp.delete()
                    return false
                }
                val renamed = tmp.renameTo(target)
                if (!renamed) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                target.setLastModified(now)
                evictIfOverLimitLocked()
                true
            } catch (_: Exception) {
                runCatching { tmp.delete() }
                false
            }
        }
    }

    fun get(key: String): CachedEntry? {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) return null
        synchronized(lock) {
            val file = entryFile(cleanKey)
            if (!file.exists() || !file.isFile) return null
            return try {
                val originalModified = file.lastModified()
                val obj = JSONObject(file.readText(Charsets.UTF_8))
                val payload = obj.optString("payload")
                if (payload.isBlank()) {
                    file.delete()
                    return null
                }
                file.setLastModified(clock())
                CachedEntry(
                    key = obj.optString("key", cleanKey),
                    category = obj.optString("category", "general"),
                    savedAtMs = obj.optLong("savedAtMs", originalModified),
                    payload = payload
                )
            } catch (_: Exception) {
                runCatching { file.delete() }
                null
            }
        }
    }

    fun remove(key: String): Boolean = synchronized(lock) {
        val file = entryFile(key.trim())
        if (file.exists()) file.delete() else false
    }

    fun stats(): CacheStats = synchronized(lock) {
        if (!cacheDir.exists() || !cacheDir.isDirectory) return@synchronized CacheStats(0, 0L)
        val files = cacheDir.listFiles()?.filter { it.isFile && it.name.endsWith(".json") }.orEmpty()
        CacheStats(
            itemCount = files.size,
            totalBytes = files.sumOf { it.length() }
        )
    }

    /** Deletes ONLY cache files inside [cacheDir]; never touches sibling folders. */
    fun clear(): Int = synchronized(lock) {
        if (!cacheDir.exists() || !cacheDir.isDirectory) return@synchronized 0
        var removed = 0
        cacheDir.listFiles()?.forEach { f ->
            if (f.isFile && (f.name.endsWith(".json") || f.name.endsWith(".tmp"))) {
                if (f.delete()) removed++
            }
        }
        removed
    }

    private fun evictIfOverLimitLocked() {
        val files = cacheDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.sortedBy { it.lastModified() }
            ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        for (file in files) {
            if (total <= maxBytes) break
            val len = file.length()
            if (file.delete()) {
                total -= len
            }
        }
    }
}

/**
 * Process-wide smart on-demand cache stored under `context.cacheDir/api_cache/`.
 * Safe to call even before [init] (no-op / returns null in JVM tests).
 */
object OnDemandCache {
    @Volatile private var core: OnDemandCacheCore? = null

    fun init(context: Context) {
        if (core != null) return
        synchronized(this) {
            if (core == null) {
                val dir = File(context.applicationContext.cacheDir, OnDemandCacheCore.SUBDIR_NAME)
                core = OnDemandCacheCore(dir)
            }
        }
    }

    private fun ensureCore(context: Context?): OnDemandCacheCore? {
        core?.let { return it }
        if (context != null) init(context)
        return core
    }

    fun put(category: String, key: String, payload: String, context: Context? = null): Boolean =
        ensureCore(context)?.put(category, key, payload) ?: false

    fun get(key: String, context: Context? = null): CachedEntry? =
        ensureCore(context)?.get(key)

    fun remove(key: String, context: Context? = null): Boolean =
        ensureCore(context)?.remove(key) ?: false

    fun stats(context: Context? = null): CacheStats =
        ensureCore(context)?.stats() ?: CacheStats(0, 0L)

    fun clear(context: Context? = null): Int =
        ensureCore(context)?.clear() ?: 0
}
