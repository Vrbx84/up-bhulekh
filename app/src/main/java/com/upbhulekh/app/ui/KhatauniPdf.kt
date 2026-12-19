package com.upbhulekh.app.ui

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.Owner
import com.upbhulekh.app.data.RecordRow
import com.upbhulekh.app.data.RorDetail
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.Village
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds a khatauni PDF for one khatedaar and saves it to Downloads.
 *
 * Hindi rendering: each page is first drawn onto a Bitmap with the normal
 * Android Canvas text stack (which shapes Devanagari correctly with the
 * system font), then the bitmap is placed into a PdfDocument page. Drawing
 * Devanagari text directly into PdfDocument is unreliable (matra shaping /
 * missing glyphs in some viewers), while the bitmap route looks exactly
 * like the on-screen text everywhere. Trade-off: text is not selectable.
 */
object KhatauniPdf {

    private const val PAGE_W_PT = 595 // A4
    private const val PAGE_H_PT = 842
    private const val SCALE = 2f // bitmap pixels per PDF point (~144 dpi)
    private const val MARGIN_PT = 44f
    private const val FOOTER_PT = 34f

    private val BLUE = Color.rgb(21, 101, 192)
    private val DARK = Color.rgb(33, 33, 33)
    private val GREY = Color.rgb(97, 97, 97)
    private val GREEN = Color.rgb(27, 122, 46)

    private enum class Align { LEFT, CENTER }

    private data class Line(
        val text: String,
        val sizePt: Float = 12f,
        val bold: Boolean = false,
        val color: Int = DARK,
        val align: Align = Align.LEFT,
        val spaceBeforePt: Float = 0f,
        val rightText: String? = null
    )

    /** "Khatauni-<village>-<name>.pdf", sanitised for the filesystem. */
    fun fileName(village: Village, owner: Owner): String {
        fun clean(s: String): String = s
            .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "")
            .trim()
            .replace(Regex("\\s+"), "-")
            .take(60)
        val villagePart = clean(village.english.ifBlank { village.hindi })
        val namePart = clean(owner.name).ifBlank { "khatedaar" }
        return "Khatauni-$villagePart-$namePart.pdf"
    }

    /**
     * Renders the PDF and writes it to [out]. [details] maps
     * "khata|uniqueCode" -> full ROR detail; a record without a detail
     * entry is printed from its summary row only.
     */
    fun writePdf(
        out: OutputStream,
        district: District,
        tehsil: Tehsil,
        village: Village,
        fasli: String,
        owner: Owner,
        records: List<RecordRow>,
        details: Map<String, RorDetail>
    ) {
        val lines = buildLines(district, tehsil, village, fasli, owner, records, details)
        val doc = PdfDocument()
        try {
            var pageNumber = 1
            var bitmap = newPageBitmap()
            var canvas = Canvas(bitmap)
            var y = MARGIN_PT

            fun finishPage() {
                drawFooter(canvas, pageNumber)
                val info = PdfDocument.PageInfo.Builder(PAGE_W_PT, PAGE_H_PT, pageNumber).create()
                val page = doc.startPage(info)
                val paint = Paint().apply { isFilterBitmap = true }
                page.canvas.drawBitmap(
                    bitmap, null,
                    RectF(0f, 0f, PAGE_W_PT.toFloat(), PAGE_H_PT.toFloat()), paint
                )
                doc.finishPage(page)
                bitmap.recycle()
                pageNumber++
            }

            for (line in lines) {
                val paint = textPaint(line)
                val wrapped = wrap(line, paint)
                val lineHeight = line.sizePt * 1.4f
                y += line.spaceBeforePt
                for ((index, text) in wrapped.withIndex()) {
                    if (y + lineHeight > PAGE_H_PT - FOOTER_PT) {
                        finishPage()
                        bitmap = newPageBitmap()
                        canvas = Canvas(bitmap)
                        y = MARGIN_PT
                    }
                    val baseline = (y + line.sizePt) * SCALE
                    val textWidthPt = paint.measureText(text) / SCALE
                    val xPt = when (line.align) {
                        Align.LEFT -> MARGIN_PT
                        Align.CENTER -> (PAGE_W_PT - textWidthPt) / 2f
                    }
                    canvas.drawText(text, xPt * SCALE, baseline, paint)
                    if (index == 0 && line.rightText != null) {
                        val rightWidthPt = paint.measureText(line.rightText) / SCALE
                        canvas.drawText(
                            line.rightText,
                            (PAGE_W_PT - MARGIN_PT - rightWidthPt) * SCALE,
                            baseline, paint
                        )
                    }
                    y += lineHeight
                }
            }
            finishPage()
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private fun newPageBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(
            (PAGE_W_PT * SCALE).toInt(), (PAGE_H_PT * SCALE).toInt(), Bitmap.Config.ARGB_8888
        )
        Canvas(bitmap).drawColor(Color.WHITE)
        return bitmap
    }

    private fun textPaint(line: Line): TextPaint = TextPaint().apply {
        isAntiAlias = true
        color = line.color
        textSize = line.sizePt * SCALE
        typeface = if (line.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    /** Word-wrap one logical line to the content width. */
    private fun wrap(line: Line, paint: TextPaint): List<String> {
        val rightReservePt = if (line.rightText != null) {
            paint.measureText(line.rightText) / SCALE + 16f
        } else 0f
        val maxWidthPx = (PAGE_W_PT - 2 * MARGIN_PT - rightReservePt) * SCALE
        if (paint.measureText(line.text) <= maxWidthPx) return listOf(line.text)

        val result = mutableListOf<String>()
        var current = StringBuilder()
        for (word in line.text.split(" ")) {
            if (word.isEmpty()) continue
            val candidate = if (current.isEmpty()) word else "$current $word"
            when {
                paint.measureText(candidate) <= maxWidthPx -> {
                    current = StringBuilder(candidate)
                }
                paint.measureText(word) <= maxWidthPx -> {
                    if (current.isNotEmpty()) result.add(current.toString())
                    current = StringBuilder(word)
                }
                else -> {
                    // Single very long word: hard-break it.
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                    }
                    var rest = word
                    while (paint.measureText(rest) > maxWidthPx) {
                        val count = paint.breakText(rest, true, maxWidthPx, null)
                            .coerceAtLeast(1)
                        result.add(rest.substring(0, count))
                        rest = rest.substring(count)
                    }
                    current = StringBuilder(rest)
                }
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result.ifEmpty { listOf("") }
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int) {
        val paint = TextPaint().apply {
            isAntiAlias = true
            color = GREY
            textSize = 9f * SCALE
            typeface = Typeface.DEFAULT
        }
        val note = "उद्धरण खतौनी (अप्रमाणित प्रति) — केवल संदर्भ हेतु • स्रोत: upbhulekh.gov.in"
        canvas.drawText(note, MARGIN_PT * SCALE, (PAGE_H_PT - 20f) * SCALE, paint)
        val pageText = "पृष्ठ $pageNumber"
        val widthPt = paint.measureText(pageText) / SCALE
        canvas.drawText(
            pageText, (PAGE_W_PT - MARGIN_PT - widthPt) * SCALE,
            (PAGE_H_PT - 20f) * SCALE, paint
        )
    }

    private fun buildLines(
        district: District,
        tehsil: Tehsil,
        village: Village,
        fasli: String,
        owner: Owner,
        records: List<RecordRow>,
        details: Map<String, RorDetail>
    ): List<Line> {
        val lines = mutableListOf<Line>()
        val dateText = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date())

        lines += Line("उत्तर प्रदेश भूलेख — खतौनी विवरण", 19f, bold = true, color = BLUE, align = Align.CENTER)
        lines += Line("उद्धरण खतौनी (अप्रमाणित प्रति)", 13f, bold = true, align = Align.CENTER, spaceBeforePt = 4f)
        lines += Line(
            "केवल संदर्भ हेतु — न्यायालय/बैंक/सरकारी कार्य हेतु प्रमाणित प्रति ही मान्य है।",
            10.5f, color = GREY, align = Align.CENTER, spaceBeforePt = 2f
        )

        lines += Line("जिला: ${district.hindi}    तहसील: ${tehsil.hindi}", 12.5f, spaceBeforePt = 16f)
        lines += Line("ग्राम: ${village.hindi} (${village.english})    ग्राम कोड: ${village.code}", 12.5f)
        if (fasli.isNotBlank()) lines += Line("फसली वर्ष: $fasli (वर्तमान फसली)", 12.5f)
        lines += Line("खातेदार: ${owner.name}", 14f, bold = true, spaceBeforePt = 10f)
        lines += Line("पिता/पति: ${owner.father}", 12.5f)
        lines += Line("दिनांक: $dateText", 11f, color = GREY)

        val totalArea = records.sumOf { it.area.toDoubleOrNull() ?: 0.0 }
        lines += Line(
            "कुल रिकॉर्ड: ${records.size}    कुल क्षेत्रफल: ${formatArea(totalArea)} हेक्टेयर",
            12.5f, bold = true, color = GREEN, spaceBeforePt = 10f
        )

        // One section per khata (a khata can hold several gata rows).
        val byKhata = records.groupBy { it.khata }
        for ((khata, khataRecords) in byKhata) {
            lines += Line("खाता संख्या: $khata", 15f, bold = true, color = BLUE, spaceBeforePt = 18f)
            val detail = khataRecords.firstNotNullOfOrNull {
                details["${it.khata}|${it.uniqueCode}"]
            }

            val khasras = if (!detail?.khasras.isNullOrEmpty()) {
                detail!!.khasras
            } else {
                khataRecords.map { it.khasra to it.area }
            }
            lines += Line("गाटा/खसरा व क्षेत्रफल:", 12.5f, bold = true, spaceBeforePt = 6f)
            for ((khasra, area) in khasras) {
                lines += Line("    गाटा $khasra", 12.5f, rightText = "$area हेक्टेयर")
            }
            val khataArea = khasras.sumOf { it.second.toDoubleOrNull() ?: 0.0 }
            if (khasras.size > 1) {
                lines += Line(
                    "    खाता कुल क्षेत्रफल", 12.5f, bold = true,
                    rightText = "${formatArea(khataArea)} हेक्टेयर"
                )
            }

            if (detail == null) {
                lines += Line(
                    "(इस खाते का पूरा विवरण सर्वर से नहीं मिल सका, केवल सारांश दिया गया है।)",
                    11f, color = GREY, spaceBeforePt = 6f
                )
            } else {
                if (detail.landTypes.isNotEmpty()) {
                    lines += Line("भूमि का प्रकार:", 12.5f, bold = true, spaceBeforePt = 8f)
                    detail.landTypes.forEach { lines += Line("    $it", 12f) }
                }
                if (detail.owners.isNotEmpty()) {
                    lines += Line("खातेदार (खाते के सभी):", 12.5f, bold = true, spaceBeforePt = 8f)
                    for (o in detail.owners) {
                        lines += Line("    ${o.name}, पिता/पति: ${o.father}", 12.5f, bold = true)
                        val extra = buildString {
                            if (o.address.isNotBlank()) append("पता: ${o.address}")
                            if (o.share.isNotBlank() && o.share != "-") {
                                if (isNotEmpty()) append("  •  ")
                                append("अंश: ${o.share}")
                            }
                            if (o.hissa.isNotBlank()) {
                                if (isNotEmpty()) append("  •  ")
                                append("क्षेत्रफल: ${o.hissa} हे.")
                            }
                        }
                        if (extra.isNotEmpty()) lines += Line("        $extra", 11.5f)
                    }
                }
                if (detail.revenuePayable.isNotBlank()) {
                    lines += Line(
                        "भू-राजस्व देय: ₹${detail.revenuePayable}", 12.5f, spaceBeforePt = 8f
                    )
                }
                if (detail.remarks.isNotEmpty()) {
                    lines += Line("टिप्पणी / आदेश:", 12.5f, bold = true, spaceBeforePt = 8f)
                    detail.remarks.forEach { lines += Line("    $it", 11.5f, spaceBeforePt = 3f) }
                }
                lines += Line("यूनीक कोड: ${detail.uniqueCode}", 10f, color = GREY, spaceBeforePt = 6f)
            }
        }

        lines += Line(
            "नोट: यह उद्धरण खतौनी की अप्रमाणित प्रति है, केवल जानकारी हेतु। " +
                "न्यायालय/बैंक/सरकारी कार्य हेतु प्रमाणित प्रति ही मान्य है। डेटा स्रोत: upbhulekh.gov.in",
            10.5f, color = GREY, spaceBeforePt = 20f
        )
        return lines
    }

    private fun formatArea(value: Double): String =
        String.format(Locale.US, "%.4f", value)

    /**
     * Saves the PDF into the public Downloads folder via MediaStore
     * (Android 10+, no permission needed). On older Android it falls back
     * to the app-specific Downloads directory. Returns a Uri that can be
     * opened/shared.
     */
    fun saveToDownloads(context: Context, fileName: String, write: (OutputStream) -> Unit): Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Downloads mein file nahi ban saki")
            try {
                resolver.openOutputStream(uri)?.use(write)
                    ?: throw IllegalStateException("Downloads mein file nahi khul saki")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            return uri
        }

        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, fileName)
        FileOutputStream(file).use(write)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /** Opens the saved PDF in any installed PDF viewer. */
    fun openPdf(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "PDF खोलने वाला app नहीं मिला", Toast.LENGTH_LONG).show()
        }
    }
}
