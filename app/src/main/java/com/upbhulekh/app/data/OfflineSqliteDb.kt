package com.upbhulekh.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream

/**
 * Pure helper utilities for offline SQLite + FTS5 queries and TSV/CSV row parsing.
 * Exposed as top-level object methods so JUnit tests can run without Robolectric.
 */
object OfflineDbHelpers {
    const val FLAG_UPI = 1
    const val FLAG_IMPS = 2
    const val FLAG_NEFT = 4
    const val FLAG_RTGS = 8

    private val ftsUnsafeRegex = Regex("[^\\p{L}\\p{M}\\p{N}\\s]")
    private val spaceRegex = Regex("\\s+")
    private val reservedFtsWords = setOf("AND", "OR", "NOT", "NEAR")

    /**
     * Converts arbitrary user text into a safe FTS5 prefix MATCH expression,
     * e.g. "SBI Pratapgarh-230" -> "SBI* Pratapgarh* 230*".
     */
    fun buildFtsPrefixQuery(raw: String): String {
        val cleaned = raw.replace(ftsUnsafeRegex, " ").replace(spaceRegex, " ").trim()
        if (cleaned.isEmpty()) return ""
        val tokens = cleaned.split(' ')
            .filter { it.isNotEmpty() && it.uppercase() !in reservedFtsWords }
            .take(6)
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" ") { "\"$it\"*" }
    }

    /** Encodes UPI/IMPS/NEFT/RTGS "1111" string into a 4-bit integer mask. */
    fun encodeIfscFlags(flagString: String): Int {
        val f = flagString.trim()
        var mask = 0
        if (f.length > 0 && f[0] == '1') mask = mask or FLAG_UPI
        if (f.length > 1 && f[1] == '1') mask = mask or FLAG_IMPS
        if (f.length > 2 && f[2] == '1') mask = mask or FLAG_NEFT
        if (f.length > 3 && f[3] == '1') mask = mask or FLAG_RTGS
        return mask
    }

    /** Decodes bitmask integer back into payment capability flags. */
    fun decodeIfscFlags(mask: Int): List<Boolean> = listOf(
        (mask and FLAG_UPI) != 0,
        (mask and FLAG_IMPS) != 0,
        (mask and FLAG_NEFT) != 0,
        (mask and FLAG_RTGS) != 0
    )

    /** Parses one TSV row from the India Post pincode directory schema. */
    fun parsePincodeTsvRow(line: String): PostOfficeItem? {
        if (line.isBlank()) return null
        val p = line.trimEnd('\r', '\n').split('\t')
        if (p.size < 5) return null
        val pin = p[0].trim()
        if (pin.length != 6 || !pin.all { it.isDigit() }) return null
        val blockRaw = p.getOrElse(2) { "" }.trim()
        return PostOfficeItem(
            pincode = pin,
            name = p[1].trim(),
            branchType = "Post Office (Offline DB)",
            deliveryStatus = p.getOrElse(6) { "" }.trim().ifBlank { "Offline" },
            block = if (blockRaw.equals("NA", ignoreCase = true)) "" else blockRaw,
            district = p[3].trim(),
            division = p.getOrElse(5) { "" }.trim(),
            state = p[4].trim()
        )
    }

    /** Parses one TSV row from the razorpay/ifsc directory schema. */
    fun parseIfscTsvRow(line: String): IfscInfo? {
        if (line.isBlank()) return null
        val p = line.trimEnd('\r', '\n').split('\t')
        if (p.size < 7) return null
        val ifsc = p[0].trim().uppercase()
        if (ifsc.length != 11) return null
        val flags = decodeIfscFlags(encodeIfscFlags(p.getOrElse(9) { "0000" }))
        return IfscInfo(
            ifsc = ifsc,
            bank = p[1].trim().ifBlank { ifsc.take(4) },
            branch = p[2].trim(),
            address = p[3].trim(),
            city = p[4].trim(),
            district = p[5].trim(),
            state = p[6].trim(),
            micr = p.getOrElse(7) { "" }.trim(),
            contact = p.getOrElse(8) { "" }.trim(),
            upi = flags[0],
            imps = flags[1],
            neft = flags[2],
            rtgs = flags[3]
        )
    }
}

/**
 * Lazily unpacks pre-compressed SQLite+FTS5 databases from `assets/offline_db/`
 * on [Dispatchers.IO] into `noBackupFilesDir/offline_db/` (never blocks main thread,
 * never enters Android cloud backup). Falls back gracefully to base-table LIKE queries
 * if an older OEM SQLite build lacks FTS5 support.
 */
object OfflineSqliteDb {
    private const val DB_VERSION_TAG = "v1"
    private const val IFSC_ASSET = "offline_db/ifsc_in.db.gz"
    private const val PIN_ASSET = "offline_db/pin_in.db.gz"
    private const val IFSC_FILE = "ifsc_in_$DB_VERSION_TAG.db"
    private const val PIN_FILE = "pin_in_$DB_VERSION_TAG.db"

    private val ifscMutex = Mutex()
    private val pinMutex = Mutex()

    @Volatile private var ifscDb: SQLiteDatabase? = null
    @Volatile private var pinDb: SQLiteDatabase? = null

    private fun targetDir(context: Context): File =
        File(context.noBackupFilesDir, "offline_db").apply { mkdirs() }

    private fun unpackAssetIfNeeded(context: Context, assetPath: String, fileName: String): File {
        val dir = targetDir(context)
        val outFile = File(dir, fileName)
        if (outFile.exists() && outFile.length() > 100_000L) return outFile
        // Clean older versions of same database prefix
        val prefix = fileName.substringBefore("_$DB_VERSION_TAG")
        dir.listFiles()?.forEach { f ->
            if (f.name.startsWith(prefix) && f.name != fileName) f.delete()
        }
        val tmp = File(dir, "$fileName.tmp")
        try {
            context.assets.open(assetPath).use { raw ->
                GZIPInputStream(raw, 32 * 1024).use { gz ->
                    FileOutputStream(tmp).use { out ->
                        gz.copyTo(out, bufferSize = 32 * 1024)
                    }
                }
            }
            if (!tmp.renameTo(outFile)) {
                tmp.copyTo(outFile, overwrite = true)
                tmp.delete()
            }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
        return outFile
    }

    private suspend fun openIfscDb(context: Context): SQLiteDatabase = withContext(Dispatchers.IO) {
        ifscDb?.takeIf { it.isOpen }?.let { return@withContext it }
        ifscMutex.withLock {
            ifscDb?.takeIf { it.isOpen }?.let { return@withLock it }
            val file = unpackAssetIfNeeded(context.applicationContext, IFSC_ASSET, IFSC_FILE)
            val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
            ifscDb = db
            db
        }
    }

    private suspend fun openPinDb(context: Context): SQLiteDatabase = withContext(Dispatchers.IO) {
        pinDb?.takeIf { it.isOpen }?.let { return@withContext it }
        pinMutex.withLock {
            pinDb?.takeIf { it.isOpen }?.let { return@withLock it }
            val file = unpackAssetIfNeeded(context.applicationContext, PIN_ASSET, PIN_FILE)
            val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
            pinDb = db
            db
        }
    }

    private fun readIfscCursor(db: SQLiteDatabase, sql: String, args: Array<String>): List<IfscInfo> {
        val out = mutableListOf<IfscInfo>()
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                val flags = OfflineDbHelpers.decodeIfscFlags(c.getInt(9))
                out.add(
                    IfscInfo(
                        ifsc = c.getString(0),
                        bank = c.getString(1),
                        branch = c.getString(2),
                        address = c.getString(3),
                        city = c.getString(4),
                        district = c.getString(5),
                        state = c.getString(6),
                        micr = c.getString(7),
                        contact = c.getString(8),
                        upi = flags[0],
                        imps = flags[1],
                        neft = flags[2],
                        rtgs = flags[3]
                    )
                )
            }
        }
        return out
    }

    private fun readPinCursor(db: SQLiteDatabase, sql: String, args: Array<String>): List<PostOfficeItem> {
        val out = mutableListOf<PostOfficeItem>()
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                out.add(
                    PostOfficeItem(
                        pincode = c.getString(0),
                        name = c.getString(1),
                        block = c.getString(2),
                        district = c.getString(3),
                        state = c.getString(4),
                        division = c.getString(5),
                        deliveryStatus = c.getString(6).ifBlank { "Offline" },
                        branchType = "Post Office (Offline DB)"
                    )
                )
            }
        }
        return out
    }

    suspend fun lookupIfsc(context: Context, code: String): IfscInfo? = withContext(Dispatchers.IO) {
        val clean = code.trim().uppercase()
        if (clean.length != 11) return@withContext null
        val db = openIfscDb(context)
        readIfscCursor(
            db,
            "SELECT ifsc, bank, branch, address, city, district, state, micr, contact, flags " +
                "FROM ifsc_branches WHERE ifsc = ? LIMIT 1",
            arrayOf(clean)
        ).firstOrNull()
    }

    suspend fun searchIfsc(
        context: Context,
        query: String,
        upOnly: Boolean = false,
        limit: Int = 60
    ): List<IfscInfo> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val db = openIfscDb(context)
        if (clean.length == 11 && clean.none { it.isWhitespace() }) {
            val exact = lookupIfsc(context, clean)
            if (exact != null) return@withContext listOf(exact)
        }
        val stateFilter = if (upOnly) " AND upper(b.state) = 'UTTAR PRADESH' " else ""
        val ftsQuery = OfflineDbHelpers.buildFtsPrefixQuery(clean)
        if (ftsQuery.isNotEmpty()) {
            try {
                return@withContext readIfscCursor(
                    db,
                    "SELECT b.ifsc, b.bank, b.branch, b.address, b.city, b.district, b.state, b.micr, b.contact, b.flags " +
                        "FROM ifsc_fts JOIN ifsc_branches b ON b.id = ifsc_fts.rowid " +
                        "WHERE ifsc_fts MATCH ?$stateFilter " +
                        "ORDER BY CASE WHEN upper(b.state) = 'UTTAR PRADESH' THEN 0 ELSE 1 END, b.bank, b.branch " +
                        "LIMIT ?",
                    arrayOf(ftsQuery, limit.toString())
                )
            } catch (_: SQLiteException) {
                // Fall back to LIKE below on legacy OEM SQLite builds without FTS5
            }
        }
        val like = "%${clean.uppercase()}%"
        val stateCond = if (upOnly) " AND upper(state) = 'UTTAR PRADESH' " else ""
        readIfscCursor(
            db,
            "SELECT ifsc, bank, branch, address, city, district, state, micr, contact, flags " +
                "FROM ifsc_branches WHERE (upper(ifsc) LIKE ? OR upper(bank) LIKE ? OR upper(branch) LIKE ? OR upper(city) LIKE ? OR upper(district) LIKE ?)$stateCond " +
                "ORDER BY CASE WHEN upper(state) = 'UTTAR PRADESH' THEN 0 ELSE 1 END, bank, branch LIMIT ?",
            arrayOf(like, like, like, like, like, limit.toString())
        )
    }

    suspend fun searchPincode(
        context: Context,
        query: String,
        upOnly: Boolean = false,
        limit: Int = 80
    ): List<PostOfficeItem> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val db = openPinDb(context)
        val isExactPin = clean.length == 6 && clean.all { it.isDigit() }
        if (isExactPin) {
            return@withContext readPinCursor(
                db,
                "SELECT pincode, name, block, district, state, division, delivery " +
                    "FROM post_offices WHERE pincode = ? " +
                    "ORDER BY CASE WHEN upper(state) = 'UTTAR PRADESH' THEN 0 ELSE 1 END, name LIMIT ?",
                arrayOf(clean, limit.toString())
            )
        }
        val stateFilter = if (upOnly) " AND upper(po.state) = 'UTTAR PRADESH' " else ""
        val ftsQuery = OfflineDbHelpers.buildFtsPrefixQuery(clean)
        if (ftsQuery.isNotEmpty()) {
            try {
                return@withContext readPinCursor(
                    db,
                    "SELECT po.pincode, po.name, po.block, po.district, po.state, po.division, po.delivery " +
                        "FROM pin_fts JOIN post_offices po ON po.id = pin_fts.rowid " +
                        "WHERE pin_fts MATCH ?$stateFilter " +
                        "ORDER BY CASE WHEN upper(po.state) = 'UTTAR PRADESH' THEN 0 ELSE 1 END, po.name " +
                        "LIMIT ?",
                    arrayOf(ftsQuery, limit.toString())
                )
            } catch (_: SQLiteException) {
                // Fall back to LIKE below on legacy OEM SQLite builds without FTS5
            }
        }
        val like = "%${clean.uppercase()}%"
        val stateCond = if (upOnly) " AND upper(state) = 'UTTAR PRADESH' " else ""
        readPinCursor(
            db,
            "SELECT pincode, name, block, district, state, division, delivery " +
                "FROM post_offices WHERE (pincode LIKE ? OR upper(name) LIKE ? OR upper(block) LIKE ? OR upper(district) LIKE ? OR upper(division) LIKE ?)$stateCond " +
                "ORDER BY CASE WHEN upper(state) = 'UTTAR PRADESH' THEN 0 ELSE 1 END, name LIMIT ?",
            arrayOf(like, like, like, like, like, limit.toString())
        )
    }

    fun isIfscUnpacked(context: Context): Boolean =
        File(targetDir(context), IFSC_FILE).let { it.exists() && it.length() > 100_000L }

    fun isPinUnpacked(context: Context): Boolean =
        File(targetDir(context), PIN_FILE).let { it.exists() && it.length() > 100_000L }
}

/**
 * Writable SQLite geography cache for UP districts (pre-seeded with all 75),
 * fetched tehsils, and fetched villages — powers instant offline bilingual
 * HindiMatcher lookups across Khatauni, Naksha, Vaad, and Registry.
 */
class GeoCacheOpenHelper(context: Context) : SQLiteOpenHelper(context, "up_geo_cache.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS geo_entries (
                kind TEXT NOT NULL,
                parent_code TEXT NOT NULL,
                code TEXT NOT NULL,
                hindi TEXT NOT NULL,
                english TEXT NOT NULL,
                pargana TEXT NOT NULL DEFAULT '',
                updated_ms INTEGER NOT NULL,
                PRIMARY KEY (kind, parent_code, code)
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_geo_parent ON geo_entries(kind, parent_code)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
}

object GeoCacheDb {
    @Volatile private var helper: GeoCacheOpenHelper? = null

    private fun db(context: Context): GeoCacheOpenHelper =
        helper ?: synchronized(this) {
            helper ?: GeoCacheOpenHelper(context.applicationContext).also { helper = it }
        }

    fun seedDistricts(context: Context, districts: List<District>) {
        runCatching {
            val writable = db(context).writableDatabase
            val now = System.currentTimeMillis()
            writable.beginTransaction()
            try {
                for (d in districts) {
                    val cv = ContentValues().apply {
                        put("kind", "district")
                        put("parent_code", "UP")
                        put("code", d.code)
                        put("hindi", d.hindi)
                        put("english", d.english)
                        put("pargana", "")
                        put("updated_ms", now)
                    }
                    writable.insertWithOnConflict("geo_entries", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
                writable.setTransactionSuccessful()
            } finally {
                writable.endTransaction()
            }
        }
    }

    fun saveTehsils(context: Context, districtCode: String, list: List<Tehsil>) {
        runCatching {
            val writable = db(context).writableDatabase
            val now = System.currentTimeMillis()
            writable.beginTransaction()
            try {
                for (t in list) {
                    val cv = ContentValues().apply {
                        put("kind", "tehsil")
                        put("parent_code", districtCode)
                        put("code", t.code)
                        put("hindi", t.hindi)
                        put("english", t.english)
                        put("pargana", "")
                        put("updated_ms", now)
                    }
                    writable.insertWithOnConflict("geo_entries", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
                writable.setTransactionSuccessful()
            } finally {
                writable.endTransaction()
            }
        }
    }

    fun saveVillages(context: Context, tehsilCode: String, list: List<Village>) {
        runCatching {
            val writable = db(context).writableDatabase
            val now = System.currentTimeMillis()
            writable.beginTransaction()
            try {
                for (v in list) {
                    val cv = ContentValues().apply {
                        put("kind", "village")
                        put("parent_code", tehsilCode)
                        put("code", v.code)
                        put("hindi", v.hindi)
                        put("english", v.english)
                        put("pargana", v.pargana)
                        put("updated_ms", now)
                    }
                    writable.insertWithOnConflict("geo_entries", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
                writable.setTransactionSuccessful()
            } finally {
                writable.endTransaction()
            }
        }
    }

    fun loadTehsils(context: Context, districtCode: String): List<Tehsil> = runCatching {
        val out = mutableListOf<Tehsil>()
        db(context).readableDatabase.rawQuery(
            "SELECT code, hindi, english FROM geo_entries WHERE kind='tehsil' AND parent_code=? ORDER BY hindi",
            arrayOf(districtCode)
        ).use { c ->
            while (c.moveToNext()) out.add(Tehsil(c.getString(0), c.getString(1), c.getString(2)))
        }
        out
    }.getOrDefault(emptyList())

    fun loadVillages(context: Context, tehsilCode: String): List<Village> = runCatching {
        val out = mutableListOf<Village>()
        db(context).readableDatabase.rawQuery(
            "SELECT code, hindi, english, pargana FROM geo_entries WHERE kind='village' AND parent_code=? ORDER BY hindi",
            arrayOf(tehsilCode)
        ).use { c ->
            while (c.moveToNext()) out.add(Village(c.getString(0), c.getString(1), c.getString(2), c.getString(3)))
        }
        out
    }.getOrDefault(emptyList())

    fun searchOffline(context: Context, query: String, limit: Int = 30): List<Pair<String, String>> = runCatching {
        val q = query.trim()
        if (q.isEmpty()) return@runCatching emptyList()
        val matches = mutableListOf<Triple<Int, String, String>>()
        db(context).readableDatabase.rawQuery(
            "SELECT kind, hindi, english FROM geo_entries",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val kind = c.getString(0)
                val hi = c.getString(1)
                val en = c.getString(2)
                val score = HindiMatcher.matchScore(q, hi, en)
                if (score > 0) matches.add(Triple(score, kind, "$hi ($en)"))
            }
        }
        matches.sortedByDescending { it.first }.take(limit).map { it.second to it.third }
    }.getOrDefault(emptyList())
}
