package com.upbhulekh.app.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.HindiMatcher
import com.upbhulekh.app.data.NakshaApi
import com.upbhulekh.app.data.NakshaPlace
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch

/**
 * भू-नक्शा — native screen over the upbhunaksha.gov.in public API.
 * जिला → तहसील → ग्राम → गाटा नंबर: shows the plot map image and the
 * plot info (खाता, क्षेत्रफल, खातेदार) in-app, no website needed.
 */
@Composable
fun NakshaScreen(
    initialDistrictName: String? = null,
    initialTehsilName: String? = null,
    initialVillageName: String? = null,
    initialGata: String? = null,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val session = remember { NakshaApi.Session() }

    var districts by remember { mutableStateOf<List<NakshaPlace>>(emptyList()) }
    var tehsils by remember { mutableStateOf<List<NakshaPlace>>(emptyList()) }
    var villages by remember { mutableStateOf<List<NakshaPlace>>(emptyList()) }
    var district by remember { mutableStateOf<NakshaPlace?>(null) }
    var tehsil by remember { mutableStateOf<NakshaPlace?>(null) }
    var village by remember { mutableStateOf<NakshaPlace?>(null) }
    var gataNo by remember { mutableStateOf(initialGata.orEmpty()) }
    var picker by remember { mutableStateOf<String?>(null) }

    var loading by remember { mutableStateOf(false) }
    var loadingText by remember { mutableStateOf("लोड हो रहा है...") }
    var error by remember { mutableStateOf<String?>(null) }
    var plotInfo by remember { mutableStateOf<String?>(null) }
    var mapImage by remember { mutableStateOf<ByteArray?>(null) }
    var searched by remember { mutableStateOf(false) }

    fun run(text: String = "लोड हो रहा है...", block: suspend () -> Unit) {
        scope.launch {
            loading = true; loadingText = text; error = null
            try {
                block()
            } catch (e: Exception) {
                error = "डेटा नहीं मिला। भू-नक्शा सर्वर धीमा है, कृपया फिर से कोशिश करें।"
            } finally {
                loading = false
            }
        }
    }

    fun bestNakshaMatch(list: List<NakshaPlace>, target: String?): NakshaPlace? {
        val q = target?.trim().orEmpty()
        if (q.isEmpty()) return null
        return list.maxByOrNull { HindiMatcher.matchScore(q, it.name, it.nameEn) }
            ?.takeIf { HindiMatcher.matchScore(q, it.name, it.nameEn) >= 65 }
    }

    LaunchedEffect(Unit) {
        if (districts.isEmpty()) {
            run("जिला सूची लोड हो रही है...") {
                districts = session.levelValues(1, "")
                val d = bestNakshaMatch(districts, initialDistrictName)
                if (d != null) {
                    district = d
                    tehsils = session.levelValues(2, d.code)
                    val t = bestNakshaMatch(tehsils, initialTehsilName)
                    if (t != null) {
                        tehsil = t
                        villages = session.levelValues(3, "${d.code},${t.code}")
                        val v = bestNakshaMatch(villages, initialVillageName)
                        if (v != null) {
                            village = v
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("भू-नक्शा (गाटा नक्शा)", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp)
                .imePadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "जिला, तहसील और ग्राम चुनकर गाटा संख्या डालें — गाटे का " +
                    "नक्शा और जानकारी यहीं दिखेगी।",
                fontSize = 15.sp
            )
            SelectField("जिला (Jila)", district?.name ?: "जिला चुनें") {
                if (districts.isNotEmpty()) picker = "district"
                else run("जिला सूची लोड हो रही है...") {
                    districts = session.levelValues(1, ""); picker = "district"
                }
            }
            SelectField(
                "तहसील (Tehsil)", tehsil?.name ?: "तहसील चुनें",
                enabled = district != null
            ) {
                if (tehsils.isNotEmpty()) picker = "tehsil"
                else if (!loading) district?.let { d ->
                    run("तहसील सूची लोड हो रही है...") {
                        tehsils = session.levelValues(2, d.code); picker = "tehsil"
                    }
                }
            }
            SelectField(
                "ग्राम (Gram)", village?.name ?: "ग्राम चुनें",
                enabled = tehsil != null
            ) {
                if (villages.isNotEmpty()) picker = "village"
                else if (!loading) {
                    val d = district; val t = tehsil
                    if (d != null && t != null) run("ग्राम सूची लोड हो रही है...") {
                        villages = session.levelValues(3, "${d.code},${t.code}"); picker = "village"
                    }
                }
            }
            OutlinedTextField(
                value = gataNo, onValueChange = { gataNo = it },
                label = { Text("गाटा संख्या") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth()
            )
            var lastSearchedGata by remember { mutableStateOf("") }
            Button(
                onClick = {
                    val d = district; val t = tehsil; val v = village
                    if (d == null || t == null || v == null) return@Button
                    val gisCode = d.code + t.code + v.code
                    val queryGata = gataNo.trim()
                    plotInfo = null; mapImage = null; searched = false
                    run("नक्शा लोड हो रहा है...") {
                        // Info first (fast text), then the map image; a
                        // missing image should not hide the info.
                        val infoRes = runCatching { session.plotInfo(gisCode, queryGata) }
                        val imgRes = runCatching { session.plotImageBase64(gisCode, queryGata) }
                        plotInfo = infoRes.getOrNull()
                        val base64 = imgRes.getOrNull()
                        mapImage = base64?.let {
                            runCatching { Base64.decode(it, Base64.DEFAULT) }.getOrNull()
                        }
                        lastSearchedGata = queryGata
                        searched = true
                        if (plotInfo.isNullOrBlank() && mapImage == null) {
                            error = if (infoRes.isFailure && imgRes.isFailure) {
                                "भू-नक्शा सर्वर से संपर्क नहीं हो पाया। कृपया कुछ देर बाद फिर कोशिश करें।"
                            } else {
                                "इस गाटे का नक्शा/जानकारी नहीं मिली। गाटा संख्या जांचकर फिर कोशिश करें।"
                            }
                        }
                    }
                },
                enabled = village != null && gataNo.isNotBlank() && !loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) { Text("नक्शा देखें", fontSize = 17.sp) }

            if (loading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Text("  $loadingText", fontSize = 15.sp)
                }
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp)
            }

            val bitmap = remember(mapImage) {
                mapImage?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() }
            }
            if (bitmap != null) {
                Text(
                    "गाटा ${lastSearchedGata.ifBlank { gataNo }} का नक्शा — ${village?.name ?: ""}",
                    fontSize = 17.sp, fontWeight = FontWeight.Bold
                )
                GlassCard(Modifier.fillMaxWidth()) {
                    Image(
                        bitmap.asImageBitmap(),
                        contentDescription = "गाटा नक्शा",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth().padding(8.dp)
                    )
                }
            } else if (searched && !loading) {
                Text("इस गाटे का नक्शा चित्र नहीं मिला।", fontSize = 15.sp)
            }

            plotInfo?.takeIf { it.isNotBlank() }?.let { info ->
                Text("गाटा जानकारी", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (line in info.lines().map { it.trim() }.filter { it.isNotEmpty() }) {
                            Text(line, fontSize = 16.sp)
                        }
                    }
                }
            }

            Text(
                "नोट: नक्शा व जानकारी upbhunaksha.gov.in पोर्टल से लाइव आती है, " +
                    "केवल जानकारी हेतु। सीमांकन हेतु राजस्व विभाग से संपर्क करें।",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    when (picker) {
        "district" -> PickerDialog(
            "जिला चुनें", districts,
            { if (it.nameEn.isNotBlank()) "${it.name} (${it.nameEn})" else it.name },
            onDismiss = { picker = null }
        ) { picked ->
            district = picked; tehsil = null; village = null
            tehsils = emptyList(); villages = emptyList(); picker = null
            run("तहसील सूची लोड हो रही है...") {
                tehsils = session.levelValues(2, picked.code)
            }
        }
        "tehsil" -> PickerDialog(
            "तहसील चुनें", tehsils,
            { if (it.nameEn.isNotBlank()) "${it.name} (${it.nameEn})" else it.name },
            onDismiss = { picker = null }
        ) { picked ->
            tehsil = picked; village = null; villages = emptyList(); picker = null
            val d = district
            if (d != null) run("ग्राम सूची लोड हो रही है...") {
                villages = session.levelValues(3, "${d.code},${picked.code}")
            }
        }
        "village" -> PickerDialog(
            "ग्राम चुनें", villages,
            { if (it.nameEn.isNotBlank()) "${it.name} (${it.nameEn})" else it.name },
            onDismiss = { picker = null }
        ) { village = it; picker = null }
    }
}
