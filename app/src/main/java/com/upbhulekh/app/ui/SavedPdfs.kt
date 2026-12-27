package com.upbhulekh.app.ui

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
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
import androidx.core.content.FileProvider
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One PDF saved by this app (in Downloads). */
data class SavedPdf(val name: String, val uri: Uri, val modifiedMs: Long, val sizeBytes: Long)

/**
 * Lists PDFs this app saved into Downloads (Khatauni-*.pdf and UPInfoHub-Scan-*.pdf).
 * Android 10+: MediaStore query — an app can always see its own files
 * without any permission. Older Android: app-specific Download folder.
 */
suspend fun loadSavedPdfs(context: Context): List<SavedPdf> = withContext(Dispatchers.IO) {
    val result = mutableListOf<SavedPdf>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.DATE_MODIFIED,
            MediaStore.Downloads.SIZE
        )
        val selection = "${MediaStore.Downloads.DISPLAY_NAME} LIKE ? OR ${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
        try {
            context.contentResolver.query(
                collection, projection, selection, arrayOf("Khatauni-%.pdf", "UPInfoHub-Scan-%.pdf"),
                "${MediaStore.Downloads.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_MODIFIED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                while (cursor.moveToNext()) {
                    result.add(
                        SavedPdf(
                            name = cursor.getString(nameCol) ?: "Khatauni.pdf",
                            uri = ContentUris.withAppendedId(collection, cursor.getLong(idCol)),
                            modifiedMs = cursor.getLong(dateCol) * 1000,
                            sizeBytes = cursor.getLong(sizeCol)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Fall through to empty list; UI explains where PDFs live.
        }
    } else {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        dir?.listFiles { f: File ->
            (f.name.startsWith("Khatauni-") || f.name.startsWith("UPInfoHub-Scan-")) && f.name.endsWith(".pdf")
        }
            ?.sortedByDescending { it.lastModified() }
            ?.forEach { file ->
                result.add(
                    SavedPdf(
                        name = file.name,
                        uri = FileProvider.getUriForFile(
                            context, "${context.packageName}.fileprovider", file
                        ),
                        modifiedMs = file.lastModified(),
                        sizeBytes = file.length()
                    )
                )
            }
    }
    result
}

private fun sharePdf(context: Context, pdf: SavedPdf) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, pdf.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "PDF भेजें"))
    } catch (_: Exception) {
        // No app to share with; ignore.
    }
}

@Composable
fun SavedPdfsScreen(
    onBack: () -> Unit,
    onOpenPdf: ((String, Uri) -> Unit)? = null,
    onOpenOcr: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdfs by remember { mutableStateOf<List<SavedPdf>?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }

    fun refreshList() {
        scope.launch { pdfs = loadSavedPdfs(context) }
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(res.data) ?: return@rememberLauncherForActivityResult
        val pdfUri = scanResult.pdf?.uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { saveScannedPdfToDownloads(context, pdfUri) }
            }.onSuccess { (name, savedUri) ->
                Toast.makeText(context, "स्कैन PDF सेव हो गई: $name", Toast.LENGTH_SHORT).show()
                refreshList()
                if (onOpenPdf != null) onOpenPdf(name, savedUri)
                else KhatauniPdf.openPdf(context, savedUri)
            }.onFailure {
                scanError = "स्कैन PDF सेव नहीं हो सकी।"
            }
        }
    }

    fun startDocumentScanner() {
        val activity = context as? Activity
        if (activity == null) {
            scanError = "स्कैनर शुरू नहीं हो सका।"
            return
        }
        scanError = null
        val scanner = GmsDocumentScanning.getClient(buildDocumentScannerOptions())
        scanner.getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener {
                scanError = "इस डिवाइस में Google Play Services दस्तावेज़ स्कैनर उपलब्ध नहीं है।"
            }
    }

    LaunchedEffect(Unit) { pdfs = loadSavedPdfs(context) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("सेव PDF", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { startDocumentScanner() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("दस्तावेज़ स्कैन करें (PDF)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
                if (onOpenOcr != null) {
                    OutlinedButton(onClick = onOpenOcr) {
                        Text("हिंदी OCR", fontSize = 12.5.sp)
                    }
                }
            }
            scanError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.5.sp)
            }
            Text(
                "इस app से डाउनलोड या स्कैन की गई PDF (Downloads फोल्डर में — बिना CAMERA अनुमति के)",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val list = pdfs
            when {
                list == null -> Text("लोड हो रहा है...", fontSize = 16.sp)
                list.isEmpty() -> {
                    Spacer(Modifier.height(12.dp))
                    Text("अभी कोई PDF सेव नहीं है।", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "ऊपर 'दस्तावेज़ स्कैन करें (PDF)' दबाएँ या खतौनी में किसी खातेदार का PDF डाउनलोड करें — " +
                            "फ़ाइल यहाँ दिखने लगेगी।",
                        fontSize = 14.5.sp
                    )
                }
                else -> {
                    Text("कुल PDF: ${list.size}", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(list) { pdf ->
                            GlassCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(pdf.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    val date = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("hi", "IN"))
                                        .format(Date(pdf.modifiedMs))
                                    val kb = (pdf.sizeBytes + 1023) / 1024
                                    Text("$date • $kb KB", fontSize = 13.sp)
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(onClick = {
                                            if (onOpenPdf != null) onOpenPdf(pdf.name, pdf.uri)
                                            else KhatauniPdf.openPdf(context, pdf.uri)
                                        }) {
                                            Text("खोलें")
                                        }
                                        OutlinedButton(onClick = { KhatauniPdf.openPdf(context, pdf.uri) }) {
                                            Text("बाहरी ऐप")
                                        }
                                        OutlinedButton(onClick = { sharePdf(context, pdf) }) {
                                            Text("शेयर")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
