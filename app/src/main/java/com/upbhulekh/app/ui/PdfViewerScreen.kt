package com.upbhulekh.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.upbhulekh.app.ui.theme.GlassBannerSurface
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Zero-dependency in-app PDF viewer built on Android's native [PdfRenderer].
 * Supports vertical lazy scrolling, pinch-to-zoom & pan, page indicator,
 * Share (FileProvider / content URI), and external-app fallback.
 */
@Composable
fun PdfViewerScreen(
    uriString: String,
    title: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val uri = remember(uriString) {
        try {
            when {
                uriString.startsWith("/") ->
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(uriString))
                uriString.startsWith("file://") -> {
                    val path = Uri.parse(uriString).path
                    if (!path.isNullOrBlank()) {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
                    } else null
                }
                else -> Uri.parse(uriString)
            }
        } catch (_: Exception) {
            null
        }
    }

    var pfd by remember(uriString) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var renderer by remember(uriString) { mutableStateOf<PdfRenderer?>(null) }
    var pageCount by remember(uriString) { mutableIntStateOf(0) }
    var errorMsg by remember(uriString) { mutableStateOf<String?>(null) }
    var opening by remember(uriString) { mutableStateOf(true) }
    val renderMutex = remember(uriString) { Mutex() }

    val listState = rememberLazyListState()
    val currentPage by remember(pageCount) {
        derivedStateOf {
            if (pageCount == 0) 0 else (listState.firstVisibleItemIndex + 1).coerceIn(1, pageCount)
        }
    }

    var scale by remember(uriString) { mutableFloatStateOf(1f) }
    var offsetX by remember(uriString) { mutableFloatStateOf(0f) }
    var offsetY by remember(uriString) { mutableFloatStateOf(0f) }

    LaunchedEffect(uriString) {
        opening = true
        errorMsg = null
        val safeUri = uri
        if (safeUri == null) {
            errorMsg = "यह PDF पथ ऐप के अंदर नहीं खुल सका। कृपया बाहरी PDF ऐप में खोलें।"
            opening = false
            return@LaunchedEffect
        }
        try {
            val (fd, r) = withContext(Dispatchers.IO) {
                val descriptor = context.contentResolver.openFileDescriptor(safeUri, "r")
                    ?: throw IllegalStateException("फ़ाइल खोली नहीं जा सकी।")
                val pdfRenderer = try {
                    PdfRenderer(descriptor)
                } catch (e: SecurityException) {
                    descriptor.close()
                    throw SecurityException("यह PDF पासवर्ड से सुरक्षित है। कृपया बाहरी PDF ऐप में खोलें।")
                } catch (e: Exception) {
                    descriptor.close()
                    throw IllegalStateException("यह PDF खराब या असमर्थित फ़ॉर्मैट में है।")
                }
                descriptor to pdfRenderer
            }
            pfd = fd
            renderer = r
            pageCount = r.pageCount
            if (r.pageCount == 0) {
                errorMsg = "इस PDF में कोई पृष्ठ नहीं है।"
            }
        } catch (e: SecurityException) {
            errorMsg = e.message ?: "पासवर्ड सुरक्षित PDF — बाहरी ऐप में खोलें।"
        } catch (e: Exception) {
            errorMsg = e.message ?: "PDF नहीं खुल सकी। बाहरी PDF ऐप में खोलें।"
        } finally {
            opening = false
        }
    }

    DisposableEffect(uriString) {
        onDispose {
            val r = renderer
            val d = pfd
            renderer = null
            pfd = null
            if (r != null || d != null) {
                kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                    renderMutex.withLock {
                        try { r?.close() } catch (_: Exception) {}
                        try { d?.close() } catch (_: Exception) {}
                    }
                }
            }
        }
    }

    fun shareCurrentPdf() {
        val safeUri = uri ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, safeUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        safeStartActivity(
            context,
            Intent.createChooser(intent, "PDF शेयर करें"),
            "PDF शेयर करने के लिए कोई ऐप उपलब्ध नहीं है।"
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            val g = LocalGlassPalette.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                GlassBannerSurface(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 4.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(44.dp).semantics { contentDescription = "पीछे जाएं" }
                    ) {
                        Text("←", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = g.bannerContent)
                    }
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = g.bannerContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (pageCount > 0) {
                        Text(
                            text = "पृष्ठ $currentPage / $pageCount",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = g.bannerContent,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    TextButton(
                        onClick = { shareCurrentPdf() },
                        enabled = uri != null,
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.semantics { contentDescription = "PDF शेयर करें" }
                    ) {
                        Text("शेयर", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = g.bannerContent)
                    }
                    IconButton(
                        onClick = { uri?.let { KhatauniPdf.openPdf(context, it) } },
                        enabled = uri != null,
                        modifier = Modifier.size(40.dp).semantics { contentDescription = "बाहरी PDF ऐप में खोलें" }
                    ) {
                        Text("↗", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = g.bannerContent)
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
        ) {
            when {
                opening -> {
                    Column(
                        Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("PDF लोड हो रही है...", fontSize = 14.sp)
                    }
                }
                errorMsg != null -> {
                    GlassCard(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .padding(20.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(errorMsg!!, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (uri != null) {
                                    Button(onClick = { KhatauniPdf.openPdf(context, uri) }) {
                                        Text("External App में खोलें")
                                    }
                                }
                                OutlinedButton(onClick = onBack) {
                                    Text("वापस जाएं")
                                }
                            }
                        }
                    }
                }
                renderer != null && pageCount > 0 -> {
                    val activeRenderer = renderer!!
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 3.5f)
                                    scale = newScale
                                    if (newScale > 1f) {
                                        offsetX = (offsetX + pan.x).coerceIn(-600f * (newScale - 1f), 600f * (newScale - 1f))
                                        offsetY = (offsetY + pan.y).coerceIn(-600f * (newScale - 1f), 600f * (newScale - 1f))
                                    } else {
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                }
                            }
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offsetX
                                    translationY = offsetY
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(pageCount, key = { it }) { pageIdx ->
                                PdfPageTile(
                                    renderer = activeRenderer,
                                    pageIndex = pageIdx,
                                    mutex = renderMutex
                                )
                            }
                            item { Spacer(Modifier.height(12.dp)) }
                        }
                        if (scale > 1.05f) {
                            OutlinedButton(
                                onClick = {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(14.dp)
                            ) {
                                Text("ज़ूम रीसेट")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageTile(
    renderer: PdfRenderer,
    pageIndex: Int,
    mutex: Mutex
) {
    var bitmap by remember(renderer, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(renderer, pageIndex) { mutableStateOf(false) }

    LaunchedEffect(renderer, pageIndex) {
        val rendered = withContext(Dispatchers.IO) {
            try {
                mutex.withLock {
                    renderer.openPage(pageIndex).use { page ->
                        val pw = page.width.coerceAtLeast(1).toFloat()
                        val ph = page.height.coerceAtLeast(1).toFloat()
                        val scaleFactor = minOf(1440f / pw, 2400f / ph).coerceAtLeast(0.1f)
                        val targetW = (pw * scaleFactor).roundToInt().coerceAtLeast(100)
                        val targetH = (ph * scaleFactor).roundToInt().coerceAtLeast(100)
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            } catch (_: Throwable) {
                null
            }
        }
        if (rendered != null) {
            bitmap = rendered
        } else {
            failed = true
        }
    }

    DisposableEffect(renderer, pageIndex) {
        onDispose {
            bitmap = null
        }
    }

    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        when {
            bitmap != null -> Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "पृष्ठ ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth()
            )
            failed -> Text(
                "पृष्ठ ${pageIndex + 1} लोड नहीं हो सका।",
                color = Color.DarkGray,
                fontSize = 13.sp,
                modifier = Modifier.padding(24.dp)
            )
            else -> Box(
                Modifier.fillMaxWidth().height(260.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(Modifier.size(28.dp))
            }
        }
    }
}
