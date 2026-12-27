package com.upbhulekh.app.ui

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One PDF saved by this app (in Downloads). */
data class SavedPdf(val name: String, val uri: Uri, val modifiedMs: Long, val sizeBytes: Long)

/**
 * Lists PDFs this app saved into Downloads (Khatauni-*.pdf).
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
        val selection = "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
        try {
            context.contentResolver.query(
                collection, projection, selection, arrayOf("Khatauni-%.pdf"),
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
        } catch (e: Exception) {
            // Fall through to empty list; UI explains where PDFs live.
        }
    } else {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        dir?.listFiles { f: File -> f.name.startsWith("Khatauni-") && f.name.endsWith(".pdf") }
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
    } catch (e: Exception) {
        // No app to share with; ignore.
    }
}

@Composable
fun SavedPdfsScreen(
    onBack: () -> Unit,
    onOpenPdf: ((String, Uri) -> Unit)? = null
) {
    val context = LocalContext.current
    var pdfs by remember { mutableStateOf<List<SavedPdf>?>(null) }
    LaunchedEffect(Unit) { pdfs = loadSavedPdfs(context) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("सेव PDF", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "इस app से डाउनलोड की गई खतौनी PDF (Downloads फोल्डर में)",
                fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val list = pdfs
            when {
                list == null -> Text("लोड हो रहा है...", fontSize = 16.sp)
                list.isEmpty() -> {
                    Spacer(Modifier.height(12.dp))
                    Text("अभी कोई PDF सेव नहीं है।", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "खतौनी में किसी खातेदार के नाम के पास लाल PDF बटन दबाएँ, " +
                            "PDF यहाँ दिखने लगेगी।",
                        fontSize = 15.sp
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
