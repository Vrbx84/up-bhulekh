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
 * Builds an easy-to-understand khatauni PDF for one khatedaar and saves it
 * to Downloads.
 *
 * The layout is deliberately NOT the official portal table (which Feroz
 * found hard to read). It uses big Hindi text, plain headings, a simple
 * plot table with bigha/acre conversions (villagers think in bigha), and a
 * prominent total. Data still comes from the official portal and the
 * uncertified-copy note is kept, in simple words.
 *
 * Hindi rendering: each page is first drawn onto a Bitmap with the normal
 * Android Canvas text stack (which shapes Devanagari correctly with the
 * system font), then the bitmap is placed into a PdfDocument page. Drawing
 * Devanagari text directly into PdfDocument is unreliable (matra shaping /
 * missing glyphs in some viewers), while the bitmap route looks exactly
 * like the on-screen text everywhere. Trade-off: text is not selectable.
 */
object KhatauniPdf {

    private const val PAGE_W_PT = 595 // A4 portrait
    private const val PAGE_H_PT = 842
    private const val SCALE = 2f // bitmap pixels per PDF point (~144 dpi)
    private const val MARGIN_PT = 40f
    private const val CONTENT_W = PAGE_W_PT - 2 * MARGIN_PT // 515
    private const val BOTTOM_PT = PAGE_H_PT - 46f // leave room for footer

    // 1 hectare ≈ 3.95 bigha (UP) ≈ 2.47 acre. Bigha varies by district,
    // so converted values are always labelled लगभग (approx).
    private const val BIGHA_PER_HA = 3.95
    private const val ACRE_PER_HA = 2.47

    private val BLUE = Color.rgb(21, 101, 192)
    private val DARK = Color.rgb(33, 33, 33)
    private val GREY = Color.rgb(97, 97, 97)
    private val GREEN = Color.rgb(27, 122, 46)
    private val LIGHT_BLUE_BG = Color.rgb(227, 242, 253)
    private val LIGHT_GREEN_BG = Color.rgb(232, 245, 233)
    private val LIGHT_YELLOW_BG = Color.rgb(255, 248, 225)
    private val BORDER = Color.rgb(158, 158, 158)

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
        details: Map<String, RorDetail>,
        context: Context? = null
    ) {
        val doc = PdfDocument()
        try {
            val pager = Pager(
                doc,
                regularTypeface = PdfTypefaces.regular(context),
                boldTypeface = PdfTypefaces.bold(context)
            )
            drawDocument(pager, district, tehsil, village, fasli, owner, records, details)
            pager.finish()
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    // ------------------------------------------------------------------
    // Document layout
    // ------------------------------------------------------------------

    private fun drawDocument(
        p: Pager,
        district: District,
        tehsil: Tehsil,
        village: Village,
        fasli: String,
        owner: Owner,
        records: List<RecordRow>,
        details: Map<String, RorDetail>
    ) {
        val byKhata = records.groupBy { it.khata }
        fun detailOf(khataRecords: List<RecordRow>): RorDetail? =
            khataRecords.firstNotNullOfOrNull { details["${it.khata}|${it.uniqueCode}"] }

        // Owner's own land per khata: his hissa area when the detail has it,
        // otherwise the khata's total gata area (summary-only fallback).
        fun ownAreaHa(khataRecords: List<RecordRow>): Double {
            val detail = detailOf(khataRecords)
            val me = detail?.owners?.firstOrNull { sameName(it.name, owner.name) }
            val hissa = me?.hissa?.toDoubleOrNull()
            if (hissa != null && hissa > 0) return hissa
            val khasras = if (!detail?.khasras.isNullOrEmpty()) detail!!.khasras
            else khataRecords.map { it.khasra to it.area }
            return khasras.sumOf { it.second.toDoubleOrNull() ?: 0.0 }
        }
        val totalOwnHa = byKhata.values.sumOf { ownAreaHa(it) }
        val totalPlots = byKhata.values.sumOf { khataRecords ->
            val detail = detailOf(khataRecords)
            if (!detail?.khasras.isNullOrEmpty()) detail!!.khasras.size else khataRecords.size
        }

        // Title
        p.centeredText("मेरी जमीन की जानकारी", 24f, bold = true, color = BLUE)
        p.centeredText("खतौनी (अप्रमाणित प्रति)", 15f, bold = true, spaceBefore = 4f)
        p.noteBox(
            "ये अप्रमाणित प्रति है, सिर्फ जानकारी के लिए। " +
                "पक्की (प्रमाणित) प्रति के लिए CSC / तहसील से लें।",
            LIGHT_YELLOW_BG, spaceBefore = 10f
        )

        // Who / where
        p.space(16f)
        p.infoLine("खातेदार का नाम", owner.name)
        if (owner.father.isNotBlank()) p.infoLine("पिता / पति का नाम", owner.father)
        p.infoLine("गाँव", "${village.hindi} (कोड ${village.code})")
        p.infoLine("तहसील", tehsil.hindi)
        p.infoLine("जिला", district.hindi)
        if (fasli.isNotBlank()) p.infoLine("फसली वर्ष", fasli)
        p.infoLine(
            "डाउनलोड की तारीख",
            SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date())
        )

        // Prominent total
        p.noteBox(
            "कुल जमीन (आपके हिस्से की): ${formatHa(totalOwnHa)} हेक्टेयर\n" +
                "लगभग ${formatConv(totalOwnHa * BIGHA_PER_HA)} बीघा  •  " +
                "लगभग ${formatConv(totalOwnHa * ACRE_PER_HA)} एकड़\n" +
                "कुल खाते: ${byKhata.size}  •  कुल गाटे (खेत): $totalPlots",
            LIGHT_GREEN_BG, spaceBefore = 16f, sizePt = 16f, bold = true, color = GREEN
        )

        // One clear section per khata
        for ((khata, khataRecords) in byKhata) {
            val detail = detailOf(khataRecords)
            val khasras = if (!detail?.khasras.isNullOrEmpty()) detail!!.khasras
            else khataRecords.map { it.khasra to it.area }
            val khataTotalHa = khasras.sumOf { it.second.toDoubleOrNull() ?: 0.0 }
            val me = detail?.owners?.firstOrNull { sameName(it.name, owner.name) }

            p.space(20f)
            p.sectionBar("खाता संख्या: $khata")

            // Simple plot table
            p.space(8f)
            p.table(
                headers = listOf("गाटा नंबर", "क्षेत्रफल\n(हेक्टेयर)", "लगभग\nबीघा", "लगभग\nएकड़"),
                rows = khasras.map { (gata, area) ->
                    val ha = area.toDoubleOrNull() ?: 0.0
                    listOf(
                        gata,
                        area,
                        formatConv(ha * BIGHA_PER_HA),
                        formatConv(ha * ACRE_PER_HA)
                    )
                },
                totalRow = if (khasras.size > 1) listOf(
                    "कुल",
                    formatHa(khataTotalHa),
                    formatConv(khataTotalHa * BIGHA_PER_HA),
                    formatConv(khataTotalHa * ACRE_PER_HA)
                ) else null
            )
            p.text(
                "नोट: बीघा का मान जिले/क्षेत्र के अनुसार थोड़ा बदल सकता है, इसलिए \"लगभग\" लिखा है।",
                11f, color = GREY, spaceBefore = 5f
            )

            if (detail == null) {
                p.text(
                    "इस खाते की पूरी जानकारी सर्वर से नहीं मिल सकी, ऊपर सिर्फ गाटा और क्षेत्रफल दिया है।",
                    12.5f, color = GREY, spaceBefore = 8f
                )
                continue
            }

            // Share / revenue in plain words
            p.space(8f)
            if (me != null) {
                if (me.share.isNotBlank() && me.share != "-") {
                    p.infoLine("इस खाते में आपका हिस्सा", me.share)
                }
                val hissa = me.hissa.toDoubleOrNull()
                if (hissa != null && hissa > 0) {
                    p.infoLine(
                        "आपके हिस्से की जमीन",
                        "${formatHa(hissa)} हेक्टेयर (लगभग ${formatConv(hissa * BIGHA_PER_HA)} बीघा)"
                    )
                }
            }
            if (detail.revenuePayable.isNotBlank()) {
                p.infoLine("भू-राजस्व (लगान)", "₹${detail.revenuePayable}")
            }
            if (detail.landTypes.isNotEmpty()) {
                p.infoLine("जमीन का प्रकार", detail.landTypes.joinToString("; "))
            }
            val others = detail.owners.filter { !sameName(it.name, owner.name) }
            if (others.isNotEmpty()) {
                p.infoLine(
                    "इस खाते में अन्य खातेदार",
                    others.joinToString(", ") { o ->
                        if (o.father.isNotBlank()) "${o.name} (पिता/पति: ${o.father})" else o.name
                    }
                )
            }

            // Remarks / orders, simply headed
            if (detail.remarks.isNotEmpty()) {
                p.text("खास बात / टिप्पणी:", 15f, bold = true, color = BLUE, spaceBefore = 12f)
                detail.remarks.forEachIndexed { i, remark ->
                    p.text("${i + 1}. $remark", 13f, spaceBefore = 4f, indentPt = 14f)
                }
            }
        }

        p.noteBox(
            "ये जानकारी upbhulekh.gov.in से ली गई है। ये अप्रमाणित प्रति है, " +
                "सिर्फ जानकारी के लिए — कोर्ट/बैंक/सरकारी काम के लिए पक्की प्रति CSC/तहसील से लें।",
            LIGHT_BLUE_BG, spaceBefore = 22f, sizePt = 12f
        )
    }

    private fun sameName(a: String, b: String): Boolean =
        a.trim().replace(Regex("\\s+"), " ") == b.trim().replace(Regex("\\s+"), " ")

    /** Hectares with up to 4 decimals, trailing zeros trimmed (0.3010 -> 0.301). */
    private fun formatHa(value: Double): String =
        String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')

    /** Converted bigha/acre with up to 2 decimals, trailing zeros trimmed. */
    private fun formatConv(value: Double): String =
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

    // ------------------------------------------------------------------
    // Page drawing helper (bitmap pages -> PdfDocument)
    // ------------------------------------------------------------------

    private class Pager(
        private val doc: PdfDocument,
        private val regularTypeface: Typeface = Typeface.DEFAULT,
        private val boldTypeface: Typeface = Typeface.DEFAULT_BOLD
    ) {
        private var pageNumber = 1
        private var bitmap: Bitmap = newBitmap()
        private var canvas: Canvas = Canvas(bitmap)
        private var y: Float = MARGIN_PT

        private fun newBitmap(): Bitmap {
            val b = Bitmap.createBitmap(
                (PAGE_W_PT * SCALE).toInt(), (PAGE_H_PT * SCALE).toInt(),
                Bitmap.Config.ARGB_8888
            )
            Canvas(b).drawColor(Color.WHITE)
            return b
        }

        private fun flushPage() {
            // Footer
            val footer = paint(9.5f, color = GREY)
            canvas.drawText(
                "उद्धरण खतौनी (अप्रमाणित प्रति) — सिर्फ जानकारी के लिए • स्रोत: upbhulekh.gov.in",
                MARGIN_PT * SCALE, (PAGE_H_PT - 24f) * SCALE, footer
            )
            val pageText = "पृष्ठ $pageNumber"
            canvas.drawText(
                pageText,
                (PAGE_W_PT - MARGIN_PT - footer.measureText(pageText) / SCALE) * SCALE,
                (PAGE_H_PT - 24f) * SCALE, footer
            )
            val info = PdfDocument.PageInfo.Builder(PAGE_W_PT, PAGE_H_PT, pageNumber).create()
            val page = doc.startPage(info)
            page.canvas.drawBitmap(
                bitmap, null,
                RectF(0f, 0f, PAGE_W_PT.toFloat(), PAGE_H_PT.toFloat()),
                Paint().apply { isFilterBitmap = true }
            )
            doc.finishPage(page)
            bitmap.recycle()
            pageNumber++
            bitmap = newBitmap()
            canvas = Canvas(bitmap)
            y = MARGIN_PT
        }

        fun finish() = flushPage()

        /** Move to a new page if [heightPt] does not fit in what is left. */
        fun ensure(heightPt: Float) {
            if (y + heightPt > BOTTOM_PT && y > MARGIN_PT) flushPage()
        }

        fun space(pt: Float) {
            ensure(pt + 10f)
            y += pt
        }

        private fun paint(sizePt: Float, bold: Boolean = false, color: Int = DARK): TextPaint =
            TextPaint().apply {
                isAntiAlias = true
                this.color = color
                textSize = sizePt * SCALE
                typeface = if (bold) boldTypeface else regularTypeface
            }

        /** Word-wrap [text] to [maxWidthPt]; explicit \n starts a new line. */
        private fun wrap(text: String, paint: TextPaint, maxWidthPt: Float): List<String> {
            val maxPx = maxWidthPt * SCALE
            val result = mutableListOf<String>()
            for (paragraph in text.split("\n")) {
                if (paint.measureText(paragraph) <= maxPx) {
                    result.add(paragraph)
                    continue
                }
                var current = StringBuilder()
                for (word in paragraph.split(" ")) {
                    if (word.isEmpty()) continue
                    val candidate = if (current.isEmpty()) word else "$current $word"
                    when {
                        paint.measureText(candidate) <= maxPx ->
                            current = StringBuilder(candidate)
                        paint.measureText(word) <= maxPx -> {
                            if (current.isNotEmpty()) result.add(current.toString())
                            current = StringBuilder(word)
                        }
                        else -> {
                            if (current.isNotEmpty()) result.add(current.toString())
                            var rest = word
                            while (paint.measureText(rest) > maxPx) {
                                val count = paint.breakText(rest, true, maxPx, null)
                                    .coerceAtLeast(1)
                                result.add(rest.substring(0, count))
                                rest = rest.substring(count)
                            }
                            current = StringBuilder(rest)
                        }
                    }
                }
                if (current.isNotEmpty()) result.add(current.toString())
            }
            return result.ifEmpty { listOf("") }
        }

        fun text(
            text: String,
            sizePt: Float,
            bold: Boolean = false,
            color: Int = DARK,
            spaceBefore: Float = 0f,
            indentPt: Float = 0f
        ) {
            val paint = paint(sizePt, bold, color)
            val lineHeight = sizePt * 1.45f
            y += spaceBefore
            for (line in wrap(text, paint, CONTENT_W - indentPt)) {
                ensure(lineHeight)
                canvas.drawText(
                    line, (MARGIN_PT + indentPt) * SCALE, (y + sizePt) * SCALE, paint
                )
                y += lineHeight
            }
        }

        fun centeredText(
            text: String,
            sizePt: Float,
            bold: Boolean = false,
            color: Int = DARK,
            spaceBefore: Float = 0f
        ) {
            val paint = paint(sizePt, bold, color)
            val lineHeight = sizePt * 1.45f
            y += spaceBefore
            for (line in wrap(text, paint, CONTENT_W)) {
                ensure(lineHeight)
                val wPt = paint.measureText(line) / SCALE
                canvas.drawText(
                    line, ((PAGE_W_PT - wPt) / 2f) * SCALE, (y + sizePt) * SCALE, paint
                )
                y += lineHeight
            }
        }

        /** "label: value" with the label bold; value wraps under if long. */
        fun infoLine(label: String, value: String) {
            val sizePt = 14f
            val lineHeight = sizePt * 1.5f
            val labelPaint = paint(sizePt, bold = true)
            val valuePaint = paint(sizePt)
            val labelText = "$label: "
            val labelWPt = labelPaint.measureText(labelText) / SCALE
            val valueLines = wrap(value, valuePaint, CONTENT_W - labelWPt)
            valueLines.forEachIndexed { i, line ->
                ensure(lineHeight)
                if (i == 0) {
                    canvas.drawText(
                        labelText, MARGIN_PT * SCALE, (y + sizePt) * SCALE, labelPaint
                    )
                }
                canvas.drawText(
                    line, (MARGIN_PT + labelWPt) * SCALE, (y + sizePt) * SCALE, valuePaint
                )
                y += lineHeight
            }
        }

        /** Rounded coloured box with wrapped text inside. */
        fun noteBox(
            text: String,
            bgColor: Int,
            spaceBefore: Float = 0f,
            sizePt: Float = 13f,
            bold: Boolean = false,
            color: Int = DARK
        ) {
            val padPt = 12f
            val paint = paint(sizePt, bold, color)
            val lineHeight = sizePt * 1.5f
            val lines = wrap(text, paint, CONTENT_W - 2 * padPt)
            val boxHeight = lines.size * lineHeight + 2 * padPt
            y += spaceBefore
            ensure(boxHeight)
            val rect = RectF(
                MARGIN_PT * SCALE, y * SCALE,
                (PAGE_W_PT - MARGIN_PT) * SCALE, (y + boxHeight) * SCALE
            )
            canvas.drawRoundRect(rect, 10f * SCALE, 10f * SCALE, Paint().apply {
                isAntiAlias = true
                this.color = bgColor
                style = Paint.Style.FILL
            })
            var ly = y + padPt
            for (line in lines) {
                canvas.drawText(
                    line, (MARGIN_PT + padPt) * SCALE, (ly + sizePt) * SCALE, paint
                )
                ly += lineHeight
            }
            y += boxHeight
        }

        /** Blue bar with white bold text, e.g. the khata heading. */
        fun sectionBar(text: String) {
            val sizePt = 16f
            val barHeight = 34f
            ensure(barHeight)
            val rect = RectF(
                MARGIN_PT * SCALE, y * SCALE,
                (PAGE_W_PT - MARGIN_PT) * SCALE, (y + barHeight) * SCALE
            )
            canvas.drawRoundRect(rect, 8f * SCALE, 8f * SCALE, Paint().apply {
                isAntiAlias = true
                color = BLUE
                style = Paint.Style.FILL
            })
            canvas.drawText(
                text, (MARGIN_PT + 14f) * SCALE,
                (y + barHeight / 2f + sizePt / 2f - 2f) * SCALE,
                paint(sizePt, bold = true, color = Color.WHITE)
            )
            y += barHeight
        }

        /**
         * Simple bordered table. First column left-aligned, the rest
         * centered. Header row light blue; optional bold total row.
         */
        fun table(
            headers: List<String>,
            rows: List<List<String>>,
            totalRow: List<String>? = null
        ) {
            val colCount = headers.size
            // Gata column a bit narrower; area columns share the rest.
            val weights = listOf(1.1f, 1.4f, 1.0f, 1.0f).take(colCount)
            val totalWeight = weights.sum()
            val colWidths = weights.map { CONTENT_W * it / totalWeight }
            val colX = mutableListOf<Float>()
            var acc = MARGIN_PT
            for (w in colWidths) {
                colX.add(acc)
                acc += w
            }

            fun drawRow(
                cells: List<String>,
                sizePt: Float,
                bold: Boolean,
                bgColor: Int?
            ) {
                val paint = paint(sizePt, bold)
                val lineHeight = sizePt * 1.4f
                val wrappedCells = cells.mapIndexed { i, cell ->
                    wrap(cell, paint, colWidths[i] - 16f)
                }
                val rowHeight = (wrappedCells.maxOf { it.size }) * lineHeight + 10f
                ensure(rowHeight)
                if (bgColor != null) {
                    canvas.drawRect(
                        MARGIN_PT * SCALE, y * SCALE,
                        (PAGE_W_PT - MARGIN_PT) * SCALE, (y + rowHeight) * SCALE,
                        Paint().apply { color = bgColor; style = Paint.Style.FILL }
                    )
                }
                val borderPaint = Paint().apply {
                    color = BORDER
                    style = Paint.Style.STROKE
                    strokeWidth = 1f * SCALE
                }
                wrappedCells.forEachIndexed { i, lines ->
                    canvas.drawRect(
                        colX[i] * SCALE, y * SCALE,
                        (colX[i] + colWidths[i]) * SCALE, (y + rowHeight) * SCALE,
                        borderPaint
                    )
                    lines.forEachIndexed { li, line ->
                        val wPt = paint.measureText(line) / SCALE
                        val xPt = if (i == 0) colX[i] + 10f
                        else colX[i] + (colWidths[i] - wPt) / 2f
                        canvas.drawText(
                            line, xPt * SCALE,
                            (y + 5f + li * lineHeight + sizePt) * SCALE, paint
                        )
                    }
                }
                y += rowHeight
            }

            drawRow(headers, 13.5f, bold = true, bgColor = LIGHT_BLUE_BG)
            rows.forEach { drawRow(it, 14f, bold = false, bgColor = null) }
            if (totalRow != null) {
                drawRow(totalRow, 14f, bold = true, bgColor = LIGHT_GREEN_BG)
            }
        }
    }

    // ------------------------------------------------------------------
    // Saving / opening (unchanged behaviour)
    // ------------------------------------------------------------------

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
