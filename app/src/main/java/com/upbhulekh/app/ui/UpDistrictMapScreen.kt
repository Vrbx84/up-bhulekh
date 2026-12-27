package com.upbhulekh.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.R
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.HindiMatcher
import com.upbhulekh.app.data.UpDistrictMapData
import com.upbhulekh.app.data.UpDistrictMapData.DistrictShape
import com.upbhulekh.app.data.UpDistrictMapData.MapDataset
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.GlassDragHandle
import com.upbhulekh.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpDistrictMapScreen(
    onBack: () -> Unit,
    onOpenWeather: (String) -> Unit,
    onOpenKhatauni: (District) -> Unit,
    onOpenOfficers: (District) -> Unit,
    onOpenCircleRate: () -> Unit,
    onOpenRegistry: (District) -> Unit
) {
    val context = LocalContext.current
    val g = LocalGlassPalette.current
    val primary = MaterialTheme.colorScheme.primary

    var dataset by remember { mutableStateOf<MapDataset?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<DistrictShape?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        try {
            val loaded = withContext(Dispatchers.IO) {
                val raw = context.resources.openRawResource(R.raw.up_districts)
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                UpDistrictMapData.parseGeoJson(raw)
            }
            dataset = loaded
        } catch (e: Exception) {
            loadError = "मानचित्र लोड नहीं हो सका: ${e.message}"
        }
    }

    fun matchBhulekhDistrict(shape: DistrictShape): District {
        return BhulekhApi.districts.firstOrNull { it.code == shape.code }
            ?: BhulekhApi.districts.firstOrNull {
                HindiMatcher.matches(shape.nameEn, it.english, it.hindi)
            }
            ?: District(shape.code, shape.nameHi, shape.nameEn)
    }

    val matchedFromSearch = remember(dataset, search) {
        val ds = dataset ?: return@remember emptyList()
        val q = search.trim()
        if (q.isEmpty()) emptyList()
        else ds.districts.filter {
            HindiMatcher.matches(q, it.nameHi, it.nameEn)
        }.take(4)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("UP जिला मानचित्र (75 जिले)", onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("जिला खोजें या नीचे नक्शे पर टैप करें") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (matchedFromSearch.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (d in matchedFromSearch) {
                        OutlinedButton(onClick = {
                            selected = d
                            showSheet = true
                        }) {
                            Text(d.nameHi, fontSize = 11.5.sp)
                        }
                    }
                }
            }

            selected?.let { sel ->
                GlassCard(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    onClick = { showSheet = true }
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${sel.nameHi} (${sel.nameEn})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = primary
                        )
                        Text("कार्य खोलें →", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (g.isDark) Color(0x28FFFFFF) else Color(0x40FFFFFF))
                    .border(1.dp, g.cardBorderTop.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    .onSizeChanged { canvasSize = it }
            ) {
                val ds = dataset
                when {
                    loadError != null -> Text(
                        loadError!!,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center).padding(16.dp)
                    )
                    ds == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    else -> {
                        val baseFill = if (g.isDark) Color(0x3894A3B8) else Color(0x4D0F766E)
                        val selectedFill = primary.copy(alpha = 0.65f)
                        val borderColor = if (g.isDark) Color(0xBBFFFFFF) else Color(0xAA0F172A)

                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(ds) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                                        scale = nextScale
                                        if (nextScale > 1f) {
                                            panX = (panX + pan.x).coerceIn(-size.width * nextScale, size.width * nextScale)
                                            panY = (panY + pan.y).coerceIn(-size.height * nextScale, size.height * nextScale)
                                        } else {
                                            panX = 0f
                                            panY = 0f
                                        }
                                    }
                                }
                                .pointerInput(ds, canvasSize) {
                                    detectTapGestures { tap ->
                                        if (canvasSize.width == 0 || canvasSize.height == 0) return@detectTapGestures
                                        val pad = 18f
                                        val w = canvasSize.width.toFloat() - pad * 2f
                                        val h = canvasSize.height.toFloat() - pad * 2f
                                        val lonSpan = (ds.maxLon - ds.minLon).toFloat()
                                        val latSpan = (ds.maxLat - ds.minLat).toFloat()
                                        val fitScale = minOf(w / lonSpan, h / latSpan)
                                        val baseOffX = (canvasSize.width - lonSpan * fitScale) / 2f
                                        val baseOffY = (canvasSize.height - latSpan * fitScale) / 2f
                                        val cx = canvasSize.width / 2f
                                        val cy = canvasSize.height / 2f

                                        val ux = ((tap.x - panX - cx) / scale) + cx
                                        val uy = ((tap.y - panY - cy) / scale) + cy
                                        val lon = ds.minLon + ((ux - baseOffX) / fitScale)
                                        val lat = ds.maxLat - ((uy - baseOffY) / fitScale)

                                        val hit = UpDistrictMapData.hitTest(ds, lon, lat)
                                        if (hit != null) {
                                            selected = hit
                                            showSheet = true
                                        }
                                    }
                                }
                        ) {
                            val pad = 18f
                            val w = size.width - pad * 2f
                            val h = size.height - pad * 2f
                            val lonSpan = (ds.maxLon - ds.minLon).toFloat()
                            val latSpan = (ds.maxLat - ds.minLat).toFloat()
                            val fitScale = minOf(w / lonSpan, h / latSpan)
                            val baseOffX = (size.width - lonSpan * fitScale) / 2f
                            val baseOffY = (size.height - latSpan * fitScale) / 2f
                            val cx = size.width / 2f
                            val cy = size.height / 2f

                            fun project(lon: Double, lat: Double): Offset {
                                val bx = baseOffX + ((lon - ds.minLon).toFloat() * fitScale)
                                val by = baseOffY + ((ds.maxLat - lat).toFloat() * fitScale)
                                return Offset(
                                    (bx - cx) * scale + cx + panX,
                                    (by - cy) * scale + cy + panY
                                )
                            }

                            for (d in ds.districts) {
                                val isSel = d.code == selected?.code
                                for (ring in d.polygons) {
                                    val path = Path()
                                    ring.forEachIndexed { idx, pt ->
                                        val p = project(pt.lon, pt.lat)
                                        if (idx == 0) path.moveTo(p.x, p.y)
                                        else path.lineTo(p.x, p.y)
                                    }
                                    path.close()
                                    drawPath(
                                        path = path,
                                        color = if (isSel) selectedFill else baseFill
                                    )
                                    drawPath(
                                        path = path,
                                        color = if (isSel) Color.White else borderColor,
                                        style = Stroke(width = if (isSel) 2.6f else 1.1f)
                                    )
                                }
                            }
                            selected?.let { sel ->
                                val c = project(sel.centerLon, sel.centerLat)
                                drawCircle(color = Color.White, radius = 6f, center = c)
                                drawCircle(color = primary, radius = 3.5f, center = c)
                            }
                        }

                        // Compact zoom controls
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(onClick = { scale = (scale * 1.4f).coerceAtMost(5f) }) {
                                Text("+", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = {
                                scale = (scale / 1.4f).coerceAtLeast(1f)
                                if (scale == 1f) { panX = 0f; panY = 0f }
                            }) {
                                Text("−", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { scale = 1f; panX = 0f; panY = 0f }) {
                                Text("रीसेट", fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }

            Text(
                "मानचित्र डेटा: DataMeet Maps (CC BY 2.5 India) • ऑफ़लाइन GeoJSON (75 जिले)",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
    }

    val sel = selected
    if (showSheet && sel != null) {
        val bhDistrict = remember(sel) { matchBhulekhDistrict(sel) }
        val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            containerColor = Color.Transparent,
            scrimColor = g.scrim,
            tonalElevation = 0.dp,
            shape = sheetShape,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(sheetShape)
                    .background(Brush.verticalGradient(listOf(g.dialogTop, g.dialogBottom)), sheetShape)
                    .border(1.2.dp, Brush.linearGradient(listOf(g.dialogBorderTop, g.dialogBorderBottom)), sheetShape)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { GlassDragHandle() }
                Text(
                    "${sel.nameHi} (${sel.nameEn})",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = primary
                )
                Text("इस जिले की सेवा सीधे खोलें:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    onClick = { showSheet = false; onOpenWeather(sel.nameEn) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("मौसम (7-दिन पूर्वानुमान)") }
                Button(
                    onClick = { showSheet = false; onOpenKhatauni(bhDistrict) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("खतौनी / खसरा देखें") }
                OutlinedButton(
                    onClick = { showSheet = false; onOpenOfficers(bhDistrict) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("राजस्व अधिकारी संपर्क") }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showSheet = false; onOpenCircleRate() },
                        modifier = Modifier.weight(1f)
                    ) { Text("सर्कल रेट") }
                    OutlinedButton(
                        onClick = { showSheet = false; onOpenRegistry(bhDistrict) },
                        modifier = Modifier.weight(1f)
                    ) { Text("रजिस्ट्री") }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
