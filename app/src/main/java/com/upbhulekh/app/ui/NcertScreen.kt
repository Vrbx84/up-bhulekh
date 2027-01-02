package com.upbhulekh.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.upbhulekh.app.data.NcertApi
import com.upbhulekh.app.data.NcertBook
import com.upbhulekh.app.data.SharedHttp
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File

/**
 * Native NCERT Textbooks browser.
 * Dynamically parses ncert.nic.in/textbook.php and opens official chapter PDFs
 * directly from ncert.nic.in (never bundles PDFs inside the APK).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NcertScreen(
    onBack: () -> Unit,
    onOpenWeb: (String, String) -> Unit,
    onOpenPdf: ((String, Uri) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloadingUrl by remember { mutableStateOf<String?>(null) }

    fun openChapterPdf(label: String, pdfUrl: String, fileName: String) {
        if (onOpenPdf == null) {
            safeOpenUrl(context, pdfUrl)
            return
        }
        scope.launch {
            downloadingUrl = pdfUrl
            try {
                val uri = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "ncert_pdfs").apply { mkdirs() }
                    val file = File(dir, fileName)
                    val cachedValid = file.exists() && file.length() >= 1000L && runCatching {
                        file.inputStream().use { inp ->
                            val hdr = ByteArray(4)
                            inp.read(hdr) == 4 &&
                                hdr[0] == '%'.code.toByte() &&
                                hdr[1] == 'P'.code.toByte() &&
                                hdr[2] == 'D'.code.toByte() &&
                                hdr[3] == 'F'.code.toByte()
                        }
                    }.getOrDefault(false)
                    if (!cachedValid) {
                        if (file.exists()) file.delete()
                        val req = Request.Builder().url(pdfUrl).header("User-Agent", "UPInfoHub/1.12").build()
                        SharedHttp.base.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                            val body = resp.body ?: throw IllegalStateException("PDF खाली है")
                            val tmp = File(dir, "$fileName.tmp")
                            try {
                                body.byteStream().use { inp ->
                                    val hdr = ByteArray(4)
                                    val n = inp.read(hdr)
                                    if (n < 4 || hdr[0] != '%'.code.toByte() || hdr[1] != 'P'.code.toByte() ||
                                        hdr[2] != 'D'.code.toByte() || hdr[3] != 'F'.code.toByte()
                                    ) {
                                        throw IllegalStateException("PDF फ़ॉर्मैट अमान्य")
                                    }
                                    tmp.outputStream().use { out ->
                                        out.write(hdr, 0, n)
                                        inp.copyTo(out)
                                    }
                                }
                                if (!tmp.renameTo(file)) {
                                    tmp.copyTo(file, overwrite = true)
                                    tmp.delete()
                                }
                            } catch (e: Exception) {
                                tmp.delete()
                                throw e
                            }
                        }
                    }
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }
                onOpenPdf(label, uri)
            } catch (_: Exception) {
                Toast.makeText(context, "ऐप में PDF डाउनलोड नहीं हुई — ब्राउज़र में खोल रहे हैं।", Toast.LENGTH_SHORT).show()
                safeOpenUrl(context, pdfUrl)
            } finally {
                downloadingUrl = null
            }
        }
    }

    var catalog by remember { mutableStateOf<List<NcertBook>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var selectedClass by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var selectedSubject by remember { mutableStateOf<String?>(null) }
    var selectedBook by remember { mutableStateOf<NcertBook?>(null) }
    var picker by remember { mutableStateOf<String?>(null) }

    fun load(force: Boolean = false) {
        scope.launch {
            loading = true
            error = null
            try {
                catalog = NcertApi.fetchCatalog(forceRefresh = force)
                if (catalog.isEmpty()) {
                    error = "पुस्तक सूची नहीं पढ़ी जा सकी। नीचे 'वेबसाइट खोलें' का उपयोग करें।"
                }
            } catch (e: Exception) {
                error = "NCERT सूची लोड नहीं हुई (${e.message ?: "नेटवर्क त्रुटि"})।"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    val classOptions = remember(catalog) {
        catalog.map { it.classValue to it.classLabel }.distinct().sortedBy { it.first }
    }
    val subjectOptions = remember(catalog, selectedClass) {
        val c = selectedClass ?: return@remember emptyList()
        catalog.filter { it.classValue == c.first }.map { it.subject }.distinct().sorted()
    }
    val bookOptions = remember(catalog, selectedClass, selectedSubject) {
        val c = selectedClass ?: return@remember emptyList()
        val s = selectedSubject ?: return@remember emptyList()
        catalog.filter { it.classValue == c.first && it.subject == s }.sortedBy { it.title }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("NCERT किताबें (PDF)", onBack) }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "कक्षा, विषय और किताब चुनें — हर अध्याय की आधिकारिक PDF सीधे ncert.nic.in से खुलेगी।",
                fontSize = 13.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("NCERT पुस्तक सूची लोड हो रही है...", fontSize = 13.sp)
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { load(force = true) }) { Text("दोबारा प्रयास करें") }
                    OutlinedButton(onClick = { onOpenWeb("NCERT", NcertApi.PORTAL_URL) }) { Text("वेबसाइट खोलें") }
                }
            }

            SelectField(
                label = "कक्षा (Class)",
                value = selectedClass?.second ?: "कक्षा चुनें",
                enabled = classOptions.isNotEmpty()
            ) { picker = "class" }

            SelectField(
                label = "विषय (Subject)",
                value = selectedSubject ?: "विषय चुनें",
                enabled = subjectOptions.isNotEmpty()
            ) { picker = "subject" }

            SelectField(
                label = "किताब (Book Title)",
                value = selectedBook?.title ?: "किताब चुनें",
                enabled = bookOptions.isNotEmpty()
            ) { picker = "book" }

            selectedBook?.let { book ->
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            book.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "${book.classLabel} • ${book.subject} • कोड: ${book.bookCode}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                enabled = downloadingUrl == null,
                                onClick = {
                                    openChapterPdf(
                                        "${book.title} — प्रारंभिक",
                                        book.prelimsPdfUrl,
                                        "${book.bookCode}_ps.pdf"
                                    )
                                }
                            ) {
                                Text(if (downloadingUrl == book.prelimsPdfUrl) "लोड..." else "प्रारंभिक (Prelims)")
                            }
                            OutlinedButton(onClick = { safeOpenUrl(context, book.fullBookZipUrl) }) {
                                Text("पूरी किताब (ZIP)")
                            }
                        }
                        Text("अध्याय PDF (इन-ऐप व्यूअर में खोलें):", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val chStart = book.startChapter.coerceAtLeast(0)
                            val chRange = if (chStart <= book.endChapter) chStart..book.endChapter else 1..book.endChapter
                            for (ch in chRange) {
                                val chUrl = book.chapterPdfUrl(ch)
                                Button(
                                    enabled = downloadingUrl == null,
                                    onClick = {
                                        openChapterPdf(
                                            "${book.title} — अध्याय $ch",
                                            chUrl,
                                            "${book.bookCode}_${ch.toString().padStart(2, '0')}.pdf"
                                        )
                                    }
                                ) {
                                    Text(if (downloadingUrl == chUrl) "..." else "अध्याय $ch", fontSize = 12.5.sp)
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { onOpenWeb(book.title, book.portalUrl) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("पोर्टल पर किताब खोलें")
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { onOpenWeb("NCERT", NcertApi.PORTAL_URL) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("NCERT आधिकारिक वेबसाइट खोलें")
            }

            Text(
                "नोट: सभी PDF सीधे ncert.nic.in से खुलती हैं; ऐप के अंदर कोई PDF सेव/बंडल नहीं की गई है।",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    when (picker) {
        "class" -> PickerDialog(
            title = "कक्षा चुनें",
            items = classOptions,
            label = { it.second },
            onDismiss = { picker = null }
        ) { picked ->
            selectedClass = picked
            selectedSubject = null
            selectedBook = null
            picker = null
        }
        "subject" -> PickerDialog(
            title = "विषय चुनें",
            items = subjectOptions,
            label = { it },
            onDismiss = { picker = null }
        ) { picked ->
            selectedSubject = picked
            selectedBook = null
            picker = null
        }
        "book" -> PickerDialog(
            title = "किताब चुनें",
            items = bookOptions,
            label = { it.title },
            onDismiss = { picker = null }
        ) { picked ->
            selectedBook = picked
            picker = null
        }
    }
}
