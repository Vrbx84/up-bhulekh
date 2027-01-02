package com.upbhulekh.app.ui

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.upbhulekh.app.data.AppStore
import com.upbhulekh.app.data.AreaConverter
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.Owner
import com.upbhulekh.app.data.RecordRow
import com.upbhulekh.app.data.RorDetail
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.Village
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Excel-friendly UTF-8 BOM CSV exporter saving directly to Downloads.
 */
object CsvExport {

    internal fun esc(value: String?): String {
        val cleaned = (value ?: "")
            .replace("\r\n", " ")
            .replace("\n", " ")
            .replace("\r", " ")
            .trim()
        val safe = if (cleaned.isNotEmpty() && cleaned[0] in charArrayOf('=', '+', '-', '@', '\t')) {
            "'$cleaned"
        } else {
            cleaned
        }
        return if (safe.contains(',') || safe.contains('"')) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else safe
    }

    private fun safeName(s: String): String =
        s.replace(Regex("[<>:\"/\\\\|?*\\s]+"), "_").trim('_').ifBlank { "export" }.take(40)

    private fun saveCsvToDownloads(context: Context, fileName: String, content: String): Uri {
        val bytes = content.toByteArray(Charsets.UTF_8)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/csv")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Downloads में फ़ाइल नहीं बन सकी।")
            try {
                val out = resolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Downloads आउटपुट स्ट्रीम नहीं खुल सकी।")
                out.use { it.write(bytes) }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return uri
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        }
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "Download")
        dir.mkdirs()
        val file = File(dir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun saveVillageOwnersCsv(
        context: Context,
        district: District,
        tehsil: Tehsil,
        village: Village,
        owners: List<Owner>
    ): Uri {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("क्र.,जिला,तहसील,ग्राम,ग्राम कोड,खातेदार का नाम,पिता/पति का नाम")
        owners.forEachIndexed { idx, o ->
            sb.appendLine(
                listOf(
                    (idx + 1).toString(),
                    esc(district.hindi),
                    esc(tehsil.hindi),
                    esc(village.hindi),
                    esc(village.code),
                    esc(o.name),
                    esc(o.father)
                ).joinToString(",")
            )
        }
        val vPart = safeName(village.english.ifBlank { village.hindi })
        return saveCsvToDownloads(context, "Bhulekh-Owners-$vPart.csv", sb.toString())
    }

    fun saveOwnerDetailsCsv(
        context: Context,
        district: District,
        tehsil: Tehsil,
        village: Village,
        fasli: String,
        ownerName: String,
        records: List<RecordRow>,
        details: Map<String, RorDetail>
    ): Uri {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("जिला,तहसील,ग्राम,फसली वर्ष,खातेदार,पिता/पति,खाता संख्या,गाटा/खसरा,यूनीक कोड,क्षेत्रफल (हे.),बीघा (लगभग),भूमि श्रेणी,भू-राजस्व,बंधक/भार,विचाराधीन वाद,टिप्पणी/आदेश")
        for (r in records) {
            val d = details["${r.khata}|${r.uniqueCode}"]
            val areaHa = r.area.trim().toDoubleOrNull() ?: d?.let { AppStore.totalAreaOf(it) } ?: 0.0
            sb.appendLine(
                listOf(
                    esc(district.hindi),
                    esc(tehsil.hindi),
                    esc(village.hindi),
                    esc(fasli),
                    esc(r.name ?: ownerName),
                    esc(r.father ?: ""),
                    esc(r.khata),
                    esc(r.khasra),
                    esc(r.uniqueCode),
                    String.format(Locale.US, "%.6f", areaHa),
                    String.format(Locale.US, "%.3f", areaHa * AreaConverter.BIGHA_PRECISE_PER_HECTARE),
                    esc(d?.landTypes?.joinToString(" | ")),
                    esc(d?.revenuePayable),
                    esc(d?.chargeTexts?.joinToString(" | ")),
                    esc(d?.pendingCaseTexts?.joinToString(" | ")),
                    esc(d?.remarks?.joinToString(" | "))
                ).joinToString(",")
            )
        }
        val vPart = safeName(village.english.ifBlank { village.hindi })
        val oPart = safeName(ownerName)
        return saveCsvToDownloads(context, "Bhulekh-$vPart-$oPart.csv", sb.toString())
    }
}
