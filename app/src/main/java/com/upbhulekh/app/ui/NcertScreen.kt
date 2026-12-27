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
import com.upbhulekh.app.data.NcertApi
import com.upbhulekh.app.data.NcertBook
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch

/**
 * Native NCERT Textbooks browser.
 * Dynamically parses ncert.nic.in/textbook.php and opens official chapter PDFs
 * directly from ncert.nic.in (never bundles PDFs inside the APK).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NcertScreen(
    onBack: () -> Unit,
    onOpenWeb: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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
                            OutlinedButton(onClick = { safeOpenUrl(context, book.prelimsPdfUrl) }) {
                                Text("प्रारंभिक (Prelims)")
                            }
                            OutlinedButton(onClick = { safeOpenUrl(context, book.fullBookZipUrl) }) {
                                Text("पूरी किताब (ZIP)")
                            }
                        }
                        Text("अध्याय PDF खोलें / डाउनलोड करें:", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (ch in 1..book.endChapter) {
                                Button(onClick = { safeOpenUrl(context, book.chapterPdfUrl(ch)) }) {
                                    Text("अध्याय $ch", fontSize = 12.5.sp)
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
