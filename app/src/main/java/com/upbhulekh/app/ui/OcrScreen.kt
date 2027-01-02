package com.upbhulekh.app.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.upbhulekh.app.data.OcrExtractors
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label कॉपी हो गया।", Toast.LENGTH_SHORT).show()
}

internal fun saveScannedPdfToDownloads(context: Context, sourceUri: Uri): Pair<String, Uri> {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val fileName = "UPInfoHub-Scan-$stamp.pdf"
    val savedUri = KhatauniPdf.saveToDownloads(context, fileName) { out ->
        context.contentResolver.openInputStream(sourceUri)?.use { inp ->
            inp.copyTo(out)
        } ?: throw IllegalStateException("स्कैन PDF पढ़ी नहीं जा सकी।")
    }
    return fileName to savedUri
}

internal fun buildDocumentScannerOptions(maxPages: Int = 20): GmsDocumentScannerOptions =
    GmsDocumentScannerOptions.Builder()
        .setGalleryImportAllowed(true)
        .setPageLimit(maxPages)
        .setResultFormats(
            GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
            GmsDocumentScannerOptions.RESULT_FORMAT_JPEG
        )
        .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
        .build()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OcrScreen(
    onBack: () -> Unit,
    onOpenPdf: (String, Uri) -> Unit,
    onOpenIfsc: (String) -> Unit,
    onOpenPin: (String) -> Unit,
    onOpenEcourts: () -> Unit,
    onOpenEdistrict: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tts = rememberHindiTts()

    var processing by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var extractedText by remember { mutableStateOf("") }
    var entities by remember { mutableStateOf(OcrExtractors.ExtractedEntities()) }
    var lastScannedPdf by remember { mutableStateOf<Pair<String, Uri>?>(null) }

    var activeRecognizer by remember { mutableStateOf<com.google.mlkit.vision.text.TextRecognizer?>(null) }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecognizer?.close() }
            activeRecognizer = null
        }
    }

    fun findActivity(ctx: Context): Activity? {
        var c: Context? = ctx
        while (c is android.content.ContextWrapper) {
            if (c is Activity) return c
            c = c.baseContext
        }
        return null
    }

    fun runDevanagariOcr(uris: List<Uri>, onComplete: (() -> Unit)? = null) {
        if (uris.isEmpty()) {
            onComplete?.invoke()
            return
        }
        runCatching { activeRecognizer?.close() }
        processing = true
        errorMsg = null
        statusMsg = "फ़ोटो से हिंदी/अंग्रेज़ी टेक्स्ट पढ़ा जा रहा है (Play Services OCR)..."
        val recognizer = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        activeRecognizer = recognizer
        val sb = StringBuilder()

        fun finish(closeError: String? = null) {
            if (activeRecognizer === recognizer) activeRecognizer = null
            runCatching { recognizer.close() }
            processing = false
            if (closeError != null) {
                errorMsg = closeError
            }
        }

        fun processNext(idx: Int) {
            if (activeRecognizer !== recognizer) return
            if (idx >= uris.size) {
                val text = sb.toString().trim()
                extractedText = text
                entities = OcrExtractors.extractAll(text)
                statusMsg = if (text.isBlank()) "फ़ोटो में कोई साफ़ टेक्स्ट नहीं मिला।" else "OCR पूर्ण (${uris.size} पृष्ठ)"
                finish()
                onComplete?.invoke()
                return
            }
            scope.launch {
                val imgRes = withContext(Dispatchers.IO) {
                    runCatching { InputImage.fromFilePath(context, uris[idx]) }
                }
                if (activeRecognizer !== recognizer) return@launch
                val img = imgRes.getOrElse { e ->
                    finish("फ़ोटो नहीं खुल सकी: ${e.message}")
                    onComplete?.invoke()
                    return@launch
                }
                recognizer.process(img)
                    .addOnSuccessListener { result ->
                        if (activeRecognizer !== recognizer) return@addOnSuccessListener
                        if (uris.size > 1) sb.appendLine("--- पृष्ठ ${idx + 1} ---")
                        sb.appendLine(result.text)
                        processNext(idx + 1)
                    }
                    .addOnFailureListener { e ->
                        if (activeRecognizer !== recognizer) return@addOnFailureListener
                        val msg = e.message.orEmpty()
                        val hint = if (msg.contains("model", ignoreCase = true) || msg.contains("unavailable", ignoreCase = true)) {
                            "पहली बार Play Services हिंदी OCR मॉडल डाउनलोड करने के लिए इंटरनेट चालू रखें।"
                        } else {
                            msg.ifBlank { "कृपया साफ़ फ़ोटो चुनें।" }
                        }
                        finish("OCR विफल: $hint")
                        onComplete?.invoke()
                    }
            }
        }
        processNext(0)
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) runDevanagariOcr(listOf(uri))
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(res.data) ?: return@rememberLauncherForActivityResult
        val pageUris = scanResult.pages?.map { it.imageUri }.orEmpty()
        val pdfUri = scanResult.pdf?.uri
        if (pdfUri != null) {
            scope.launch {
                val saved = runCatching {
                    withContext(Dispatchers.IO) { saveScannedPdfToDownloads(context, pdfUri) }
                }
                saved.onSuccess { (name, savedUri) ->
                    lastScannedPdf = name to savedUri
                    Toast.makeText(context, "स्कैन PDF सेव हो गई: $name", Toast.LENGTH_SHORT).show()
                    if (pageUris.isNotEmpty()) {
                        runDevanagariOcr(pageUris)
                    } else {
                        onOpenPdf(name, savedUri)
                    }
                }.onFailure { e ->
                    Toast.makeText(context, "स्कैन PDF सेव नहीं हो सकी: ${e.message ?: "त्रुटि"}", Toast.LENGTH_LONG).show()
                    if (pageUris.isNotEmpty()) runDevanagariOcr(pageUris)
                }
            }
        } else if (pageUris.isNotEmpty()) {
            runDevanagariOcr(pageUris)
        }
    }

    fun startScanner() {
        val activity = findActivity(context)
        if (activity == null) {
            errorMsg = "स्कैनर शुरू नहीं हो सका।"
            return
        }
        errorMsg = null
        val scanner = GmsDocumentScanning.getClient(buildDocumentScannerOptions())
        scanner.getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener {
                errorMsg = "इस डिवाइस में Google Play Services दस्तावेज़ स्कैनर उपलब्ध नहीं है — कृपया नीचे 'गैलरी से फ़ोटो चुनें' का उपयोग करें।"
            }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("दस्तावेज़ स्कैनर व हिंदी OCR", onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "खतौनी, CSC रसीद, कोर्ट नोटिस या रजिस्ट्री को स्कैन करके PDF बनाएँ और ऑफ़लाइन हिंदी/अंग्रेज़ी टेक्स्ट निकालें।",
                        fontSize = 13.5.sp
                    )
                    Button(
                        enabled = !processing,
                        onClick = { startScanner() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("दस्तावेज़ स्कैन करें (PDF + OCR)", fontWeight = FontWeight.Bold)
                    }
                    lastScannedPdf?.let { (pdfName, pdfSavedUri) ->
                        OutlinedButton(
                            onClick = { onOpenPdf(pdfName, pdfSavedUri) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("सेव की गई स्कैन PDF खोलें", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    OutlinedButton(
                        enabled = !processing,
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("गैलरी से फ़ोटो चुनें (Play Services OCR)")
                    }
                    Text(
                        "गोपनीयता: इस ऐप में CAMERA या Storage अनुमति नहीं है। Google Play Services सुरक्षित रूप से स्कैन व OCR मॉडल प्रबंधित करता है।",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (processing) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(statusMsg ?: "प्रोसेसिंग...", fontSize = 13.sp)
                }
            } else statusMsg?.let {
                Text(it, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }

            errorMsg?.let {
                Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
            }

            if (!entities.isEmpty) {
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "मिले हुए प्रमुख नंबर (1-टैप कॉपी / खोज)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            entities.srns.forEach { srn ->
                                AssistChip(
                                    onClick = {
                                        copyToClipboard(context, "SRN", srn)
                                        onOpenEdistrict()
                                    },
                                    label = { Text("SRN: $srn", fontSize = 12.sp) }
                                )
                            }
                            entities.cnrs.forEach { cnr ->
                                AssistChip(
                                    onClick = {
                                        copyToClipboard(context, "CNR", cnr)
                                        onOpenEcourts()
                                    },
                                    label = { Text("CNR: $cnr", fontSize = 12.sp) }
                                )
                            }
                            entities.ifscs.forEach { ifsc ->
                                AssistChip(
                                    onClick = {
                                        copyToClipboard(context, "IFSC", ifsc)
                                        onOpenIfsc(ifsc)
                                    },
                                    label = { Text("IFSC: $ifsc", fontSize = 12.sp) }
                                )
                            }
                            entities.pincodes.forEach { pin ->
                                AssistChip(
                                    onClick = {
                                        copyToClipboard(context, "PIN", pin)
                                        onOpenPin(pin)
                                    },
                                    label = { Text("PIN: $pin", fontSize = 12.sp) }
                                )
                            }
                            entities.khataNumbers.forEach { k ->
                                AssistChip(
                                    onClick = { copyToClipboard(context, "खाता", k) },
                                    label = { Text("खाता: $k", fontSize = 12.sp) }
                                )
                            }
                            entities.gataNumbers.forEach { g ->
                                AssistChip(
                                    onClick = { copyToClipboard(context, "गाटा", g) },
                                    label = { Text("गाटा: $g", fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                }
            }

            if (extractedText.isNotBlank()) {
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "निकाला गया टेक्स्ट",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                copyToClipboard(context, "OCR टेक्स्ट", extractedText)
                            }) { Text("सब कॉपी करें", fontSize = 12.5.sp) }
                            SpeakButton(text = extractedText, tts = tts)
                        }
                        SelectionContainer {
                            Text(extractedText, fontSize = 13.5.sp, lineHeight = 20.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
