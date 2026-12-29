package com.upbhulekh.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.RecordRow
import com.upbhulekh.app.data.RorDetail
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.Village
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Per-khata khatauni PDF in the ORIGINAL official portal print format
 * (उद्धरण खतौनी अप्रमाणित प्रति table, like upbhulekh.gov.in), landscape A4.
 *
 * This is separate from [KhatauniPdf] (the easy-to-read combined PDF behind
 * the red PDF button beside the name), which stays exactly as it was.
 * Feroz asked for both: easy format for understanding, original format for
 * single-khata records like the website gives.
 *
 * Data mapping from the portal /ror response:
 *  (1) khasra_no            (2) owners name/father/address/caste/aadhar/pan/dob
 *  (3) cnameResponse1       (4) khasra.yr_co_ten
 *  (5) gata + unique code   (6) khasra.area
 *  (7) owners.share         (8) owners.hissa
 *  (9) land_revenue_payable
 *  (10)-(16) rname/aname mutation sides, order_no in (10)
 *  (17) getR6Deatils/specialOrder, (18) charge/decharge,
 *  (19) remark*, पूर्व आदेश allOldOrder/oldOrder* order_desc.
 * Anything the API does not return is left blank, like the official print;
 * nothing is invented. Aadhaar/PAN are shown masked (last 4 only).
 *
 * Rendering: bitmap pages into PdfDocument, same as [KhatauniPdf], so
 * Devanagari shaping is correct everywhere. Text is not selectable.
 */
// Cell model: a cell is lines; a line is coloured text segments.
private data class Seg(
    val text: String,
    val color: Int = Color.rgb(33, 33, 33),
    val bold: Boolean = false,
    val underline: Boolean = false
)
private typealias Line = List<Seg>
private typealias Cell = List<Line>

private fun line(text: String, bold: Boolean = false, underline: Boolean = false): Line =
    listOf(Seg(text, bold = bold, underline = underline))

object OriginalKhatauniPdf {

    private const val PAGE_W_PT = 842 // A4 landscape
    private const val PAGE_H_PT = 595
    private const val SCALE = 2f
    private const val MARGIN_PT = 24f
    private const val CONTENT_W = PAGE_W_PT - 2 * MARGIN_PT // 794
    private const val BOTTOM_PT = PAGE_H_PT - 22f

    private val DARK = Color.rgb(33, 33, 33)
    private val GREY = Color.rgb(97, 97, 97)
    private val RED = Color.rgb(198, 40, 40)
    private val BLUE = Color.rgb(21, 101, 192)
    private val BORDER = Color.rgb(120, 120, 120)
    private val HEADER_BG = Color.rgb(232, 240, 254)
    private val FOOTER_BG = Color.rgb(238, 238, 238)

    /** "Khatauni-<village>-Khata<no>-original.pdf", sanitised. */
    fun fileName(village: Village, khata: String): String {
        fun clean(s: String): String = s
            .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "")
            .trim()
            .replace(Regex("\\s+"), "-")
            .take(60)
        val villagePart = clean(village.english.ifBlank { village.hindi })
        return "Khatauni-$villagePart-Khata${clean(khata)}-original.pdf"
    }

    fun writePdf(
        out: OutputStream,
        district: District,
        tehsil: Tehsil,
        village: Village,
        fasli: String,
        record: RecordRow,
        detail: RorDetail,
        context: Context? = null
    ) {
        val doc = PdfDocument()
        try {
            val pager = Pager(
                doc,
                regularTypeface = PdfTypefaces.regular(context),
                boldTypeface = PdfTypefaces.bold(context)
            )
            drawDocument(pager, district, tehsil, village, fasli, record, detail)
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
        record: RecordRow,
        detail: RorDetail
    ) {
        // Header
        p.centeredText("उद्धरण खतौनी (अप्रमाणित प्रति)", 14.5f, bold = true)
        p.rightText(
            "दिनांक: " + SimpleDateFormat("dd/MM/yyyy hh:mm:ss a", Locale.US).format(Date()),
            8.5f, color = GREY
        )
        p.infoRow(
            listOf(
                "जनपद" to district.hindi,
                "तहसील" to tehsil.hindi,
                "ग्राम" to village.hindi
            )
        )
        p.infoRow(
            listOf(
                "ग्राम का क्रमांक (कोड)" to village.code,
                "कृषि वर्ष" to krishiVarsh(fasli),
                "खाता संख्या" to detail.khata
            )
        )
        p.space(4f)

        // Official bordered category bar directly above the main table
        if (detail.landTypes.isNotEmpty()) {
            p.borderedBar("श्रेणी : ${detail.landTypes.joinToString(" ; ")}")
        }

        // ---- Main table (1)-(9) ----
        val gatas = when {
            detail.khasraDetails.isNotEmpty() -> detail.khasraDetails
            detail.khasras.isNotEmpty() -> detail.khasras.map {
                com.upbhulekh.app.data.RorKhasra(it.first, it.second, "")
            }
            else -> listOf(
                com.upbhulekh.app.data.RorKhasra(record.khasra, record.area, "")
            )
        }
        val owners = detail.owners
        val totalArea = gatas.sumOf { it.area.toDoubleOrNull() ?: 0.0 }
        val totalHissa = owners.sumOf { it.hissa.toDoubleOrNull() ?: 0.0 }

        val ownerCell: Cell = if (owners.isNotEmpty()) {
            owners.flatMapIndexed { i, o ->
                val main = listOf(o.name, o.father, o.address)
                    .filter { isMeaningful(it) }.joinToString(" / ")
                val lines = mutableListOf(line("${i + 1}) $main"))
                val extras = mutableListOf<String>()
                if (isMeaningful(o.caste)) extras.add("जाति कोड: ${o.caste.trim()}")
                if (isMeaningful(o.aadhar)) extras.add("आधार: ****${o.aadhar.trim().takeLast(4)}")
                if (isMeaningful(o.pan)) extras.add("पेन: ****${o.pan.trim().takeLast(4)}")
                if (isMeaningful(o.dob)) extras.add("जन्मतिथि: ${o.dob.trim()}")
                if (extras.isNotEmpty()) lines.add(line(extras.joinToString(" / ")))
                lines
            }
        } else if (!record.name.isNullOrBlank()) {
            listOf(
                line(
                    "1) " + listOf(record.name, record.father ?: "")
                        .filter { isMeaningful(it) }.joinToString(" / ")
                )
            )
        } else {
            emptyList()
        }

        val commencementCell: Cell = detail.commencement.flatMapIndexed { i, c ->
            val lines = mutableListOf<Line>()
            val hasOrder = isMeaningful(c.orderNo)
            val prefix = if (detail.commencement.size > 1 || hasOrder) "${i + 1}) " else ""
            if (isMeaningful(c.designation)) {
                lines.add(line("$prefix${c.designation.trim()} /"))
            }
            if (hasOrder) {
                val orderPrefix = if (!isMeaningful(c.designation)) prefix else ""
                lines.add(
                    buildList {
                        if (orderPrefix.isNotEmpty()) add(Seg(orderPrefix))
                        add(Seg("${c.orderNo.trim()} /", color = RED, underline = true))
                    }
                )
            }
            val tail = listOf(c.orderDate, c.transferDesc)
                .filter { isMeaningful(it) }.joinToString(" / ")
            if (tail.isNotEmpty()) {
                lines.add(line(tail))
            }
            lines
        }
        val shareCell: Cell = owners.mapIndexed { i, o ->
            if (isMeaningful(o.share)) line("${i + 1}) ${o.share.trim()}")
            else line("${i + 1})")
        }
        val hissaCell: Cell = owners.mapIndexed { i, o ->
            val h = o.hissa.toDoubleOrNull()
            if (h != null && h > 0) line("${i + 1}) ${o.hissa}") else line("")
        }

        val mainRows = gatas.mapIndexed { gi, gata ->
            val uniqueSegs = if (gata.khasra == record.khasra && detail.uniqueCode.isNotBlank()) {
                listOf(Seg("${gata.khasra} (${detail.uniqueCode})", RED, underline = true))
            } else {
                listOf(Seg(gata.khasra))
            }
            listOf(
                listOf(line(gata.khasra)),                                  // (1)
                if (gi == 0) ownerCell else emptyList(),                    // (2)
                if (gi == 0) commencementCell else emptyList(),             // (3)
                listOf(line(yearText(gata.year))),                          // (4)
                listOf(uniqueSegs),                                         // (5)
                listOf(line(gata.area)),                                    // (6)
                if (gi == 0) shareCell else emptyList(),                    // (7)
                if (gi == 0) hissaCell else emptyList(),                    // (8)
                if (gi == 0 && detail.revenuePayable.isNotBlank())          // (9)
                    listOf(line(formatRevenue(detail.revenuePayable)))
                else emptyList()
            )
        }
        val totalRow = listOf(
            emptyList(), emptyList(), emptyList(), emptyList(),
            listOf(line("कुल", bold = true)),
            listOf(line(format6(totalArea), bold = true)),
            emptyList(),
            if (totalHissa > 0) listOf(line(format6(totalHissa), bold = true)) else emptyList(),
            emptyList()
        )

        p.table(
            colWidths = listOf(52f, 194f, 132f, 44f, 120f, 66f, 52f, 66f, 68f),
            groupHeaders = listOf(
                1 to "", 1 to "खातेदार का विवरण", 2 to "खातेदारी प्रारम्भ होने का विवरण",
                2 to "भूमि का विवरण", 3 to "खातेदार का अंश"
            ),
            headers = listOf(
                "(1)\nखसरा/गाटा\nसंख्या",
                "(2)\nनाम/पिता-पति-संरक्षक-प्रबंधक का नाम / जाति कोड / आधार नं० (अंतिम चार अंक) अथवा पेन नं० (6-9 स्थान के अंक) / पता / जन्मतिथि (आवश्यक हेतु)",
                "(3)\nन्यायालय का नाम / कम्प्यूटरीकृत वाद संख्या अथवा आदेश संख्या / आदेश का दिनांक / जोत का आधार",
                "(4)\nवर्ष",
                "(5)\nगाटा\n(यूनिक कोड)",
                "(6)\nगाटे का कुल\nक्षेत्रफल (हे०)",
                "(7)\nहिस्से\nमें",
                "(8)\nक्षेत्रफल\nमें (हे०)",
                "(9)\nखातेदार द्वारा\nदेय भू-राजस्व"
            ),
            rows = mainRows,
            totalRow = totalRow
        )

        // ---- Mutation table (10)-(16) ----
        p.space(6f)
        val removed = detail.mutationRemoved
        val added = detail.mutationAdded
        val mutationRowCount = maxOf(removed.size, added.size, 1)
        val hasAnyMutation = removed.isNotEmpty() || added.isNotEmpty()
        val gataWithCode = if (detail.uniqueCode.isNotBlank()) {
            "${record.khasra}\n(${detail.uniqueCode})"
        } else {
            record.khasra
        }
        val mutationRows = (0 until mutationRowCount).map { i ->
            val r = removed.getOrNull(i)
            val a = added.getOrNull(i)
            val rawOrder = r?.orderNo?.takeIf { isMeaningful(it) } ?: a?.orderNo?.takeIf { isMeaningful(it) } ?: ""
            val rText = r?.let {
                listOf(it.name, it.father, it.address).filter { s -> isMeaningful(s) }.joinToString(" / ")
            } ?: ""
            val aText = a?.let {
                listOf(it.name, it.father, it.address).filter { s -> isMeaningful(s) }.joinToString(" / ")
            } ?: ""
            listOf(
                if (hasAnyMutation && rawOrder.isNotBlank()) listOf(line("${i + 1}) $rawOrder")) else emptyList(),
                if (r != null) listOf(line("${i + 1}.1) ${rText.ifEmpty { "/ /" }}")) else emptyList(),
                if (r != null) listOf(line(gataWithCode)) else emptyList(),
                if (r != null && isMeaningful(r.hissa)) listOf(line(r.hissa)) else emptyList(),
                if (a != null) listOf(line("${i + 1}.1) ${aText.ifEmpty { "/ /" }}")) else emptyList(),
                if (a != null) listOf(line(gataWithCode)) else emptyList(),
                if (a != null && isMeaningful(a.hissa)) listOf(line(a.hissa)) else emptyList()
            )
        }
        p.table(
            colWidths = listOf(152f, 172f, 76f, 62f, 172f, 76f, 84f),
            groupHeaders = listOf(
                1 to "नामान्तरण / परिवर्तन का विवरण",
                3 to "खारिज किया गया",
                3 to "दर्ज किया गया"
            ),
            headers = listOf(
                "(10)\nन्यायालय का नाम / कम्प्यूटरीकृत वाद संख्या अथवा आदेश संख्या / आदेश का दिनांक / नामान्तरण का आधार / डिजिटल हस्ताक्षर नाम (पदनाम) / डिजिटल हस्ताक्षर दिनांक",
                "(11)\nनाम/पिता-पति-संरक्षक-प्रबंधक का नाम / जाति कोड / आधार नं० (अंतिम चार अंक) अथवा पेन नं० (6-9 स्थान के अंक) / पता / जन्मतिथि (आवश्यक हेतु)",
                "(12)\nगाटे का खसरा\nनम्बर / यूनिक\nकोड",
                "(13)\nक्षेत्रफल (हे०)",
                "(14)\nनाम/पिता-पति-संरक्षक-प्रबंधक का नाम / जाति कोड / आधार नं० (अंतिम चार अंक) अथवा पेन नं० (6-9 स्थान के अंक) / पता / जन्मतिथि (आवश्यक हेतु)",
                "(15)\nगाटे का खसरा नम्बर /\nयूनिक कोड",
                "(16)\nक्षेत्रफल (हे०)"
            ),
            rows = mutationRows,
            totalRow = null,
            minRowHeightPt = 24f
        )

        // ---- Sections (17)-(19) + पूर्व आदेश ----
        p.space(6f)
        p.text(
            "(17) भूमि के सम्बन्ध में विचाराधीन राजस्व वाद की कम्प्यूटरीकृत संख्या",
            9.2f, color = BLUE, underline = true
        )
        detail.pendingCaseTexts.forEachIndexed { i, t ->
            p.text("${i + 1}) $t", 8.5f, indentPt = 10f)
        }
        p.text("(18) बंधक/बंधक-मुक्त होने की स्थिति", 9.2f, bold = true, spaceBefore = 3f)
        p.text(
            "(18.1) बंधक होने की स्थिति (संस्था अथवा बैंक का नाम/कोड/बंधक का दिनांक/धनराशि/आवेदन संख्या/खातेदार(पिता-पति-संरक्षक)) :",
            8.4f, bold = true, spaceBefore = 1.5f
        )
        detail.chargeTexts.forEachIndexed { i, t ->
            p.text("${i + 1}) $t", 8.2f, indentPt = 10f)
        }
        p.text(
            "(18.2) बंधक-मुक्त होने की स्थिति (संस्था अथवा बैंक का नाम/कोड/बंधक-मुक्त का दिनांक/धनराशि/आवेदन संख्या/खातेदार(पिता-पति-संरक्षक)) :",
            8.4f, bold = true, spaceBefore = 1.5f
        )
        detail.dechargeTexts.forEachIndexed { i, t ->
            p.text("${i + 1}) $t", 8.2f, indentPt = 10f)
        }
        p.text("(19) अभ्युक्ति :", 9.2f, bold = true, spaceBefore = 3f)
        if (detail.abhyukti.isEmpty()) {
            p.text("--", 8.2f)
        } else {
            detail.abhyukti.forEachIndexed { i, t ->
                p.text("${i + 1}) $t", 8.2f, indentPt = 6f)
            }
        }
        p.text("पूर्व आदेशों का विवरण :", 9.2f, bold = true, spaceBefore = 3f)
        if (detail.oldOrders.isEmpty()) {
            p.text("--", 8.2f)
        } else {
            detail.oldOrders.forEachIndexed { i, t ->
                p.text("${i + 1}) $t", 8.2f, indentPt = 6f)
            }
        }

        // ---- Footer disclaimer box (exact 4-line upbhulekh.gov.in footer) ----
        p.space(6f)
        p.footerBox(
            listOf(
                "कृपया उक्त खसरे की प्रस्थिति (भूखंड (गाटा) के वाद ग्रस्त /विक्रय /भू-नक्शा /नामांतरण बही ) हेतु खसरा संख्या पर क्लिक करें।",
                "Disclaimer: उक्त आँकडे मात्र अवलोकनार्थ हैं, उक्त विवरण अद्यतन है, तहसील कम्प्यूटर केन्द्र एवम सी.एस.सी /लोकवाणी केन्द्र से उद्धरण की प्रमाणित प्रति प्राप्त की जा सकती है।",
                "Above content is for information. The information provided online is updated and no physical visit is required. " +
                    "For Certified copy, apply through e-district portal/CSC/Tehsil Computer Centre.",
                "Software Powered By: National Informatics Center, Uttar Pradesh State Unit, Lucknow."
            )
        )
    }

    /** True only if portal returned a real value (hides blank, "-", "--", "0", "null"). */
    private fun isMeaningful(value: String?): Boolean {
        val v = value?.trim() ?: return false
        return v.isNotEmpty() && v != "-" && v != "--" && v != "0" && !v.equals("null", ignoreCase = true)
    }

    /** "2026-2027" -> "01 जुलाई 2026 से 30 जून 2027"; anything else as-is. */
    private fun krishiVarsh(fasli: String): String {
        val m = Regex("""^(\d{4})-(\d{4})$""").find(fasli.trim()) ?: return fasli
        return "01 जुलाई ${m.groupValues[1]} से 30 जून ${m.groupValues[2]}"
    }

    /** Portal year "1413फ" is printed officially as "1413फ०". */
    private fun yearText(year: String): String =
        if (year.endsWith("फ")) year + "०" else year

    private fun format6(value: Double): String =
        String.format(Locale.US, "%.6f", value)

    private fun formatRevenue(value: String): String {
        val d = value.toDoubleOrNull() ?: return value
        return String.format(Locale.US, "%.2f", d).trimEnd('0').trimEnd('.')
    }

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
            val c = Canvas(b)
            c.drawColor(Color.WHITE)
            // Diagonal watermark, like the official print.
            val paint = TextPaint().apply {
                isAntiAlias = true
                color = Color.argb(30, 110, 110, 110)
                textSize = 64f * SCALE
                typeface = boldTypeface
            }
            val text = "अप्रमाणित प्रति"
            val w = paint.measureText(text)
            c.save()
            c.translate(PAGE_W_PT * SCALE / 2f, PAGE_H_PT * SCALE / 2f)
            c.rotate(-28f)
            c.drawText(text, -w / 2f, 22f * SCALE, paint)
            c.restore()
            return b
        }

        private fun flushPage() {
            val footer = paint(8.5f, color = GREY)
            val pageText = "पृष्ठ $pageNumber"
            canvas.drawText(
                pageText,
                (PAGE_W_PT - MARGIN_PT - footer.measureText(pageText) / SCALE) * SCALE,
                (PAGE_H_PT - 12f) * SCALE, footer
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

        fun ensure(heightPt: Float) {
            if (y + heightPt > BOTTOM_PT && y > MARGIN_PT) flushPage()
        }

        fun space(pt: Float) {
            ensure(pt + 10f)
            y += pt
        }

        private fun paint(
            sizePt: Float,
            bold: Boolean = false,
            color: Int = DARK,
            underline: Boolean = false
        ): TextPaint =
            TextPaint().apply {
                isAntiAlias = true
                this.color = color
                textSize = sizePt * SCALE
                typeface = if (bold) boldTypeface else regularTypeface
                isUnderlineText = underline
            }

        /** Word-wrap one segment line to [maxWidthPt], keeping colours and underline. */
        private fun wrapLine(line: Line, sizePt: Float, maxWidthPt: Float): List<Line> {
            val maxPx = maxWidthPt * SCALE
            // Split into words, each word carrying its segment's style.
            val words = mutableListOf<Seg>()
            for (seg in line) {
                seg.text.split("\n").forEachIndexed { pi, para ->
                    if (pi > 0) words.add(Seg("\n"))
                    para.split(" ").filter { it.isNotEmpty() }.forEach { w ->
                        words.add(Seg(w, seg.color, seg.bold, seg.underline))
                    }
                }
            }
            if (words.isEmpty()) return listOf(emptyList())
            fun width(seg: Seg): Float = paint(sizePt, seg.bold, seg.color).measureText(seg.text)
            val spaceW = paint(sizePt).measureText(" ")
            val result = mutableListOf<Line>()
            var current = mutableListOf<Seg>()
            var currentW = 0f
            fun flush() {
                result.add(current)
                current = mutableListOf()
                currentW = 0f
            }
            for (word in words) {
                if (word.text == "\n") {
                    flush()
                    continue
                }
                var w = word
                // Hard-break a single word wider than the column (unique codes).
                while (width(w) > maxPx) {
                    if (current.isNotEmpty()) flush()
                    val p = paint(sizePt, w.bold, w.color)
                    val count = p.breakText(w.text, true, maxPx, null).coerceAtLeast(1)
                    result.add(listOf(Seg(w.text.substring(0, count), w.color, w.bold, w.underline)))
                    w = Seg(w.text.substring(count), w.color, w.bold, w.underline)
                }
                val needed = if (current.isEmpty()) width(w) else currentW + spaceW + width(w)
                if (needed <= maxPx) {
                    current.add(w)
                    currentW = needed
                } else {
                    flush()
                    current.add(w)
                    currentW = width(w)
                }
            }
            if (current.isNotEmpty() || result.isEmpty()) flush()
            return result
        }

        private fun drawLine(line: Line, xPt: Float, baselinePt: Float, sizePt: Float) {
            var x = xPt
            line.forEachIndexed { i, seg ->
                if (i > 0) x += paint(sizePt).measureText(" ") / SCALE
                val p = paint(sizePt, seg.bold, seg.color, seg.underline)
                canvas.drawText(seg.text, x * SCALE, baselinePt * SCALE, p)
                x += p.measureText(seg.text) / SCALE
            }
        }

        fun text(
            text: String,
            sizePt: Float,
            bold: Boolean = false,
            color: Int = DARK,
            spaceBefore: Float = 0f,
            indentPt: Float = 0f,
            underline: Boolean = false
        ) {
            val lineHeight = sizePt * 1.28f
            y += spaceBefore
            for (wrapped in wrapLine(listOf(Seg(text, color, bold, underline)), sizePt, CONTENT_W - indentPt)) {
                ensure(lineHeight)
                drawLine(wrapped, MARGIN_PT + indentPt, y + sizePt, sizePt)
                y += lineHeight
            }
        }

        /** Single bordered full-width bar (used for official "श्रेणी : 1-क / ..." row). */
        fun borderedBar(text: String, sizePt: Float = 8.8f) {
            val lineHeight = sizePt * 1.3f
            val wrapped = wrapLine(listOf(Seg(text, DARK, bold = true)), sizePt, CONTENT_W - 10f)
            val h = wrapped.size * lineHeight + 6f
            ensure(h)
            val rect = RectF(
                MARGIN_PT * SCALE, y * SCALE,
                (PAGE_W_PT - MARGIN_PT) * SCALE, (y + h) * SCALE
            )
            canvas.drawRect(rect, Paint().apply { color = Color.WHITE; style = Paint.Style.FILL })
            canvas.drawRect(
                rect,
                Paint().apply {
                    color = BORDER
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f * SCALE
                }
            )
            var ly = y + 3f
            for (wLine in wrapped) {
                drawLine(wLine, MARGIN_PT + 5f, ly + sizePt, sizePt)
                ly += lineHeight
            }
            y += h
        }

        fun centeredText(text: String, sizePt: Float, bold: Boolean = false) {
            val p = paint(sizePt, bold)
            val wPt = p.measureText(text) / SCALE
            ensure(sizePt * 1.4f)
            canvas.drawText(text, ((PAGE_W_PT - wPt) / 2f) * SCALE, (y + sizePt) * SCALE, p)
            y += sizePt * 1.4f
        }

        fun rightText(text: String, sizePt: Float, color: Int = DARK) {
            val p = paint(sizePt, color = color)
            val wPt = p.measureText(text) / SCALE
            ensure(sizePt * 1.4f)
            canvas.drawText(
                text, (PAGE_W_PT - MARGIN_PT - wPt) * SCALE, (y + sizePt) * SCALE, p
            )
            y += sizePt * 1.4f
        }

        /** Three "label: value" pairs across the page, like the official header. */
        fun infoRow(pairs: List<Pair<String, String>>) {
            val sizePt = 10.5f
            val lineHeight = sizePt * 1.5f
            ensure(lineHeight)
            val xs = listOf(MARGIN_PT, MARGIN_PT + 270f, MARGIN_PT + 540f)
            pairs.forEachIndexed { i, (label, value) ->
                val labelPaint = paint(sizePt, bold = true)
                val labelText = "$label: "
                canvas.drawText(labelText, xs[i] * SCALE, (y + sizePt) * SCALE, labelPaint)
                canvas.drawText(
                    value,
                    (xs[i] + labelPaint.measureText(labelText) / SCALE) * SCALE,
                    (y + sizePt) * SCALE, paint(sizePt)
                )
            }
            y += lineHeight
        }

        /** Grey disclaimer box with centred lines, like the official footer. */
        fun footerBox(lines: List<String>) {
            val sizePt = 7.8f
            val lineHeight = sizePt * 1.32f
            val padPt = 7f
            val wrapped = lines.flatMap {
                wrapLine(listOf(Seg(it)), sizePt, CONTENT_W - 2 * padPt)
            }
            val boxHeight = wrapped.size * lineHeight + 2 * padPt
            ensure(boxHeight)
            val rect = RectF(
                MARGIN_PT * SCALE, y * SCALE,
                (PAGE_W_PT - MARGIN_PT) * SCALE, (y + boxHeight) * SCALE
            )
            val r = 5f * SCALE
            canvas.drawRoundRect(
                rect, r, r,
                Paint().apply { color = FOOTER_BG; style = Paint.Style.FILL; isAntiAlias = true }
            )
            canvas.drawRoundRect(
                rect, r, r,
                Paint().apply {
                    color = BORDER
                    style = Paint.Style.STROKE
                    strokeWidth = 0.7f * SCALE
                    isAntiAlias = true
                }
            )
            var ly = y + padPt
            for (wrappedLine in wrapped) {
                val wPt = wrappedLine.sumOf {
                    (paint(sizePt, it.bold, it.color).measureText(it.text) / SCALE).toDouble()
                }.toFloat() + (wrappedLine.size - 1).coerceAtLeast(0) *
                    (paint(sizePt).measureText(" ") / SCALE)
                drawLine(wrappedLine, (PAGE_W_PT - wPt) / 2f, ly + sizePt, sizePt)
                ly += lineHeight
            }
            y += boxHeight
        }

        /**
         * Bordered table with a group-header row, a detail-header row and
         * body rows. Long rows split across pages line by line.
         */
        fun table(
            colWidths: List<Float>,
            groupHeaders: List<Pair<Int, String>>, // span -> text
            headers: List<String>,
            rows: List<List<Cell>>,
            totalRow: List<Cell>?,
            minRowHeightPt: Float = 0f
        ) {
            val colX = mutableListOf<Float>()
            var acc = MARGIN_PT
            for (w in colWidths) {
                colX.add(acc)
                acc += w
            }
            val borderPaint = Paint().apply {
                color = BORDER
                style = Paint.Style.STROKE
                strokeWidth = 0.8f * SCALE
            }

            fun drawCells(
                cells: List<Cell>,
                widths: List<Float>,
                xs: List<Float>,
                sizePt: Float,
                bold: Boolean,
                bgColor: Int?,
                center: Boolean,
                minHeightPt: Float = 0f
            ) {
                val lineHeight = sizePt * 1.24f
                val wrappedCells = cells.mapIndexed { i, cell ->
                    cell.flatMap { wrapLine(it, sizePt, widths[i] - 8f) }
                        .ifEmpty { listOf(emptyList()) }
                }
                val maxLines = wrappedCells.maxOf { it.size }
                var startLine = 0
                var firstChunk = true
                while (firstChunk || startLine < maxLines) {
                    firstChunk = false
                    val remainingLines = maxLines - startLine
                    val wantedHeight = maxOf(remainingLines * lineHeight + 6f, minHeightPt)
                    if (y + wantedHeight > BOTTOM_PT && y > MARGIN_PT) {
                        // Fit as many lines as possible on this page.
                        val fitLines = ((BOTTOM_PT - y - 6f) / lineHeight).toInt()
                        if (fitLines < 1) {
                            flushPage()
                            continue
                        }
                        drawChunk(
                            wrappedCells, widths, xs, sizePt, bold, bgColor, center,
                            startLine, fitLines, lineHeight, borderPaint
                        )
                        startLine += fitLines
                        if (startLine < maxLines) flushPage()
                    } else {
                        drawChunk(
                            wrappedCells, widths, xs, sizePt, bold, bgColor, center,
                            startLine, remainingLines, lineHeight, borderPaint,
                            minHeightPt
                        )
                        startLine = maxLines
                    }
                }
            }

            // Group header row
            val groupWidths = mutableListOf<Float>()
            val groupXs = mutableListOf<Float>()
            var col = 0
            for ((span, _) in groupHeaders) {
                groupXs.add(colX[col])
                groupWidths.add(colWidths.subList(col, col + span).sum())
                col += span
            }
            drawCells(
                groupHeaders.map { listOf(line(it.second, bold = true)) },
                groupWidths, groupXs, 8.8f, bold = true,
                bgColor = HEADER_BG, center = true
            )
            // Detail header row
            drawCells(
                headers.map { listOf(line(it, bold = true)) },
                colWidths, colX, 7.6f, bold = true,
                bgColor = HEADER_BG, center = true
            )
            // Body rows
            for (row in rows) {
                drawCells(
                    row, colWidths, colX, 8.8f, bold = false,
                    bgColor = null, center = false, minHeightPt = minRowHeightPt
                )
            }
            if (totalRow != null) {
                drawCells(
                    totalRow, colWidths, colX, 8.8f, bold = true,
                    bgColor = FOOTER_BG, center = false
                )
            }
        }

        private fun drawChunk(
            wrappedCells: List<List<Line>>,
            widths: List<Float>,
            xs: List<Float>,
            sizePt: Float,
            bold: Boolean,
            bgColor: Int?,
            center: Boolean,
            startLine: Int,
            lineCount: Int,
            lineHeight: Float,
            borderPaint: Paint,
            minHeightPt: Float = 0f
        ) {
            val chunkHeight = maxOf(lineCount * lineHeight + 6f, minHeightPt)
            if (bgColor != null) {
                canvas.drawRect(
                    xs.first() * SCALE, y * SCALE,
                    (xs.last() + widths.last()) * SCALE, (y + chunkHeight) * SCALE,
                    Paint().apply { color = bgColor; style = Paint.Style.FILL }
                )
            }
            wrappedCells.forEachIndexed { i, lines ->
                canvas.drawRect(
                    xs[i] * SCALE, y * SCALE,
                    (xs[i] + widths[i]) * SCALE, (y + chunkHeight) * SCALE,
                    borderPaint
                )
                for (li in 0 until lineCount) {
                    val line = lines.getOrNull(startLine + li) ?: continue
                    if (line.isEmpty()) continue
                    val wPt = line.sumOf {
                        (paint(sizePt, bold || it.bold, it.color)
                            .measureText(it.text) / SCALE).toDouble()
                    }.toFloat() + (line.size - 1).coerceAtLeast(0) *
                        (paint(sizePt).measureText(" ") / SCALE)
                    val xPt = if (center) xs[i] + (widths[i] - wPt) / 2f else xs[i] + 4f
                    // Header/total bold applies to every segment.
                    val styled = if (bold) line.map { it.copy(bold = true) } else line
                    drawLine(styled, xPt, y + 3f + li * lineHeight + sizePt, sizePt)
                }
            }
            y += chunkHeight
        }
    }
}
