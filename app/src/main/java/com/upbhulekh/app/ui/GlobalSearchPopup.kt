package com.upbhulekh.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.AppStore
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.FavoriteOwner
import com.upbhulekh.app.data.FavoriteVillage
import com.upbhulekh.app.data.HindiMatcher
import com.upbhulekh.app.data.Owner
import com.upbhulekh.app.data.RecordRow
import com.upbhulekh.app.data.RegistryRow
import com.upbhulekh.app.data.RorDetail
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.Village
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.GlassDialog
import com.upbhulekh.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class OwnerMatch(val owner: Owner, val score: Int)

/**
 * Liquid-glass global search popup:
 *  - District -> Tehsil -> Village left blank by default (user selects).
 *  - Search field label is plain "नाम खोजें" (no examples).
 *  - English <-> Hindi fuzzy matching via [HindiMatcher].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalSearchPopup(
    initialQuery: String = "",
    initialDistrict: District? = null,
    initialTehsil: Tehsil? = null,
    initialVillage: Village? = null,
    onDismiss: () -> Unit,
    onOpenOfficialWeb: (String, String, String?) -> Unit,
    onOpenNaksha: (String?, String?, String?, String?) -> Unit,
    onOpenVaadGata: (String?, String?, String?, String?, String?) -> Unit,
    onOpenVaadParty: (String?) -> Unit,
    onOpenRegistry: (District?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val g = LocalGlassPalette.current

    var district by remember { mutableStateOf(initialDistrict) }
    var tehsil by remember { mutableStateOf(initialTehsil) }
    var village by remember { mutableStateOf(initialVillage) }
    var tehsils by remember { mutableStateOf<List<Tehsil>>(emptyList()) }
    var villages by remember { mutableStateOf<List<Village>>(emptyList()) }
    var fasli by remember { mutableStateOf("") }

    var query by remember { mutableStateOf(initialQuery) }
    var picker by remember { mutableStateOf<String?>(null) }

    var villageOwners by remember { mutableStateOf<List<Owner>>(emptyList()) }
    var loadedOwnersVillageCode by remember { mutableStateOf("") }

    var ownerHits by remember { mutableStateOf<List<OwnerMatch>>(emptyList()) }
    var directHits by remember { mutableStateOf<List<RecordRow>>(emptyList()) }
    var registryHits by remember { mutableStateOf<List<RegistryRow>>(emptyList()) }

    val expandedKeys = remember { mutableStateMapOf<String, Boolean>() }
    val ownerRowsCache = remember { mutableStateMapOf<String, List<RecordRow>>() }
    val rorCache = remember { mutableStateMapOf<String, RorDetail>() }
    val loadingOwnerKeys = remember { mutableStateMapOf<String, Boolean>() }
    val ownerErrors = remember { mutableStateMapOf<String, String>() }

    var favVillageIds by remember { mutableStateOf(AppStore.loadFavoriteVillages(context).map { it.id }.toSet()) }
    var favOwnerIds by remember { mutableStateOf(AppStore.loadFavoriteOwners(context).map { it.id }.toSet()) }
    var monitoredIds by remember { mutableStateOf(AppStore.loadMonitored(context).map { it.id }.toSet()) }

    var loadingLocation by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var hasSearched by remember { mutableStateOf(false) }
    var busyKey by remember { mutableStateOf<String?>(null) }

    fun oKey(o: Owner) = "${village?.code.orEmpty()}\u0001${o.name}\u0001${o.father}"
    fun clearLocationCaches() {
        ownerRowsCache.clear()
        ownerErrors.clear()
        expandedKeys.clear()
        rorCache.clear()
        loadingOwnerKeys.clear()
    }
    fun refreshPins() {
        favVillageIds = AppStore.loadFavoriteVillages(context).map { it.id }.toSet()
        favOwnerIds = AppStore.loadFavoriteOwners(context).map { it.id }.toSet()
        monitoredIds = AppStore.loadMonitored(context).map { it.id }.toSet()
    }

    fun totalAreaForRows(rows: List<RecordRow>): Double {
        val seen = mutableSetOf<String>()
        var sum = 0.0
        for (r in rows) {
            if (seen.add("${r.khata}|${r.khasra}|${r.uniqueCode}")) {
                sum += r.area.trim().toDoubleOrNull() ?: 0.0
            }
        }
        return sum
    }

    fun loadRor(r: RecordRow) {
        val d = district ?: return
        val t = tehsil ?: return
        val v = village ?: return
        val rKey = "${r.khata}|${r.uniqueCode}"
        if (rorCache.containsKey(rKey)) return
        scope.launch {
            runCatching {
                BhulekhApi.rorDetail(d.code, t.code, v.code, r.khata, r.uniqueCode)
            }.onSuccess {
                if (village?.code == v.code) rorCache[rKey] = it
            }
        }
    }

    fun expandAndLoadOwner(owner: Owner) {
        val key = oKey(owner)
        expandedKeys[key] = true
        ownerErrors.remove(key)
        if (ownerRowsCache.containsKey(key)) return
        val d = district ?: return
        val t = tehsil ?: return
        val v = village ?: return
        loadingOwnerKeys[key] = true
        scope.launch {
            try {
                val rows = BhulekhApi.ownerRecords(d.code, v.code, owner.name)
                if (village?.code != v.code) return@launch
                ownerRowsCache[key] = rows
                val seen = mutableSetOf<String>()
                for (r in rows) {
                    val rKey = "${r.khata}|${r.uniqueCode}"
                    if (!seen.add(rKey) || rorCache.containsKey(rKey)) continue
                    runCatching {
                        BhulekhApi.rorDetail(d.code, t.code, v.code, r.khata, r.uniqueCode)
                    }.onSuccess {
                        if (village?.code == v.code) rorCache[rKey] = it
                    }
                }
            } catch (_: Exception) {
                ownerErrors[key] = "विवरण लोड नहीं हुआ।"
            } finally {
                loadingOwnerKeys.remove(key)
            }
        }
    }

    fun runSearch() {
        val q = query.trim()
        if (q.isEmpty()) {
            errorText = "नाम दर्ज करें।"
            return
        }
        scope.launch {
            searching = true
            errorText = null
            hasSearched = true
            ownerHits = emptyList()
            directHits = emptyList()
            expandedKeys.clear()
            statusText = "खोजा जा रहा है..."

            registryHits = withContext(Dispatchers.IO) {
                AppStore.searchCachedRegistry(context, q)
            }

            val d = district
            val t = tehsil
            val v = village
            if (d == null || t == null || v == null) {
                searching = false
                errorText = "जिला, तहसील और ग्राम चुनें।"
                return@launch
            }

            try {
                if (HindiMatcher.isNumericQuery(q)) {
                    statusText = "गाटा और खाता खोजा जा रहा है..."
                    val norm = HindiMatcher.normalizeRaw(q)
                    val combined = coroutineScope {
                        val gDef = async { runCatching { BhulekhApi.searchByGata(d.code, v.code, norm) }.getOrDefault(emptyList()) }
                        val kDef = async { runCatching { BhulekhApi.searchByKhata(d.code, v.code, norm) }.getOrDefault(emptyList()) }
                        val seen = mutableSetOf<String>()
                        (gDef.await() + kDef.await()).filter {
                            seen.add("${it.khata}|${it.khasra}|${it.uniqueCode}|${it.name.orEmpty()}")
                        }
                    }
                    directHits = combined
                    searching = false
                    combined.take(3).forEach { loadRor(it) }
                    return@launch
                }

                if (loadedOwnersVillageCode != v.code || villageOwners.isEmpty()) {
                    statusText = "${v.hindi} के खातेदार लोड हो रहे हैं..."
                    villageOwners = BhulekhApi.allOwners(d.code, v.code)
                    loadedOwnersVillageCode = v.code
                }

                val scored = villageOwners.mapNotNull { o ->
                    val s = HindiMatcher.matchScore(q, o.name, o.father)
                    if (s > 0) OwnerMatch(o, s) else null
                }.sortedByDescending { it.score }

                if (scored.isEmpty() && HindiMatcher.containsDevanagari(q)) {
                    val liveRows = runCatching { BhulekhApi.searchByName(d.code, v.code, q) }.getOrDefault(emptyList())
                    if (liveRows.isNotEmpty()) {
                        directHits = liveRows
                        searching = false
                        liveRows.take(3).forEach { loadRor(it) }
                        return@launch
                    }
                }

                ownerHits = scored
                searching = false
                if (scored.isNotEmpty()) {
                    expandAndLoadOwner(scored.first().owner)
                }
            } catch (_: Exception) {
                searching = false
                errorText = "खोज नहीं हो सकी। कृपया फिर से कोशिश करें।"
            }
        }
    }

    LaunchedEffect(initialDistrict, initialTehsil, initialVillage) {
        val d = initialDistrict
        val t = initialTehsil
        val v = initialVillage
        if (d != null && t != null && v != null) {
            runCatching { tehsils = BhulekhApi.tehsils(d.code) }
            runCatching { villages = BhulekhApi.villages(d.code, t.code) }
            runCatching { fasli = BhulekhApi.currentFasli(v.code, d.code) }
            if (initialQuery.isNotBlank()) runSearch()
        }
    }

    fun openOfficialPortal(record: RecordRow? = null) {
        val parts = listOfNotNull(
            district?.hindi,
            tehsil?.hindi,
            village?.hindi,
            record?.let { "खाता ${it.khata}" }
        )
        if (record != null) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("khata", record.khata))
            Toast.makeText(context, "खाता ${record.khata} कॉपी हो गया", Toast.LENGTH_SHORT).show()
        }
        val banner = if (parts.isEmpty()) null else parts.joinToString(" • ")
        onDismiss()
        onOpenOfficialWeb(
            banner?.let { "UP भूलेख ($it)" } ?: "UP भूलेख (ओरिजिनल पोर्टल)",
            "https://upbhulekh.gov.in/",
            null
        )
    }

    fun saveCombinedPdf(owner: Owner) {
        val d = district ?: return
        val t = tehsil ?: return
        val v = village ?: return
        val key = oKey(owner)
        val rows = ownerRowsCache[key] ?: return
        if (rows.isEmpty()) return
        scope.launch {
            busyKey = "all|$key"
            try {
                val map = mutableMapOf<String, RorDetail>()
                for (r in rows) {
                    val rk = "${r.khata}|${r.uniqueCode}"
                    val det = rorCache[rk] ?: runCatching {
                        BhulekhApi.rorDetail(d.code, t.code, v.code, r.khata, r.uniqueCode)
                    }.getOrNull()
                    if (det != null) {
                        rorCache[rk] = det
                        map[rk] = det
                    }
                }
                val uri = withContext(Dispatchers.IO) {
                    KhatauniPdf.saveToDownloads(context, KhatauniPdf.fileName(v, owner)) { out ->
                        KhatauniPdf.writePdf(out, d, t, v, fasli, owner, rows, map, context = context)
                    }
                }
                Toast.makeText(context, "PDF Downloads में सेव हुई", Toast.LENGTH_SHORT).show()
                KhatauniPdf.openPdf(context, uri)
            } catch (_: Exception) {
                errorText = "PDF नहीं बन सकी।"
            } finally {
                busyKey = null
            }
        }
    }

    fun saveOriginalPdf(r: RecordRow) {
        val d = district ?: return
        val t = tehsil ?: return
        val v = village ?: return
        val rk = "${r.khata}|${r.uniqueCode}"
        scope.launch {
            busyKey = "orig|$rk"
            try {
                val det = rorCache[rk] ?: BhulekhApi.rorDetail(d.code, t.code, v.code, r.khata, r.uniqueCode)
                rorCache[rk] = det
                val uri = withContext(Dispatchers.IO) {
                    KhatauniPdf.saveToDownloads(context, OriginalKhatauniPdf.fileName(v, r.khata)) { out ->
                        OriginalKhatauniPdf.writePdf(out, d, t, v, fasli, r, det, context = context)
                    }
                }
                Toast.makeText(context, "मूल PDF Downloads में सेव हुई", Toast.LENGTH_SHORT).show()
                KhatauniPdf.openPdf(context, uri)
            } catch (_: Exception) {
                errorText = "मूल PDF नहीं बन सकी।"
            } finally {
                busyKey = null
            }
        }
    }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("नाम खोजें", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { openOfficialPortal(null) }) { Text("पोर्टल", fontSize = 12.sp) }
                TextButton(onClick = onDismiss) { Text("बंद", fontSize = 13.sp) }
            }
        }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .imePadding()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectField(
                label = "जिला",
                value = district?.let { "${it.hindi} (${it.english})" } ?: "जिला चुनें"
            ) { picker = "district" }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    SelectField(
                        label = "तहसील",
                        value = tehsil?.hindi ?: "तहसील चुनें",
                        enabled = tehsils.isNotEmpty()
                    ) { picker = "tehsil" }
                }
                Box(Modifier.weight(1f)) {
                    SelectField(
                        label = "ग्राम",
                        value = village?.hindi ?: "ग्राम चुनें",
                        enabled = villages.isNotEmpty()
                    ) { picker = "village" }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("नाम खोजें") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val voiceLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { res ->
                if (res.resultCode == Activity.RESULT_OK) {
                    val spoken = res.data
                        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                        ?.firstOrNull()
                        ?.trim()
                    if (!spoken.isNullOrEmpty()) {
                        query = spoken
                        runSearch()
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { runSearch() },
                    enabled = !searching && !loadingLocation,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (searching) "खोज रहे हैं..." else "खोजें", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "नाम, गाँव या सेवा बोलें")
                        }
                        try {
                            voiceLauncher.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "इस फ़ोन में वॉइस सर्च उपलब्ध नहीं है।", Toast.LENGTH_SHORT).show()
                        } catch (_: Exception) {
                            Toast.makeText(context, "वॉइस सर्च शुरू नहीं हो सका।", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.semantics { contentDescription = "बोलकर खोजें" }
                ) { Text("माइक", fontSize = 12.5.sp) }
                val d = district; val t = tehsil; val v = village
                if (d != null && t != null && v != null) {
                    val vPinned = favVillageIds.contains("${d.code}|${t.code}|${v.code}")
                    OutlinedButton(onClick = {
                        val added = AppStore.toggleFavoriteVillage(context, FavoriteVillage(d, t, v))
                        refreshPins()
                        Toast.makeText(context, if (added) "ग्राम पिन हुआ" else "पिन हटाया", Toast.LENGTH_SHORT).show()
                    }) { Text(if (vPinned) "★" else "☆", fontSize = 16.sp) }
                }
            }

            val dCur = district; val tCur = tehsil; val vCur = village
            if (dCur != null && tCur != null && vCur != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (fasli.isNotBlank()) {
                        Text(
                            "फसली: $fasli",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp, end = 6.dp)
                        )
                    }
                    OutlinedButton(
                        enabled = busyKey == null,
                        onClick = {
                            scope.launch {
                                busyKey = "csv_v"
                                try {
                                    if (loadedOwnersVillageCode != vCur.code || villageOwners.isEmpty()) {
                                        villageOwners = BhulekhApi.allOwners(dCur.code, vCur.code)
                                        loadedOwnersVillageCode = vCur.code
                                    }
                                    withContext(Dispatchers.IO) {
                                        CsvExport.saveVillageOwnersCsv(context, dCur, tCur, vCur, villageOwners)
                                    }
                                    Toast.makeText(context, "ग्राम CSV Downloads में सेव हुई", Toast.LENGTH_SHORT).show()
                                } catch (_: Exception) {
                                    errorText = "CSV सेव नहीं हो सकी।"
                                } finally {
                                    busyKey = null
                                }
                            }
                        }
                    ) { Text(if (busyKey == "csv_v") "CSV..." else "Excel/CSV", fontSize = 11.sp) }
                    OutlinedButton(onClick = { onDismiss(); onOpenRegistry(dCur) }) {
                        Text("रजिस्ट्री", fontSize = 11.sp)
                    }
                }
            }

            if (loadingLocation || searching) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(statusText.ifBlank { "लोड हो रहा है..." }, fontSize = 13.sp)
                }
            }

            errorText?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }

            if (ownerHits.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "परिणाम (${ownerHits.size})",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onDismiss(); onOpenVaadParty(query.trim()) }) {
                        Text("वाद खोजें", fontSize = 12.sp)
                    }
                }
                for (hit in ownerHits.take(30)) {
                    val o = hit.owner
                    val key = oKey(o)
                    val expanded = expandedKeys[key] == true
                    val loadingOwner = loadingOwnerKeys[key] == true
                    val rows = ownerRowsCache[key]
                    val pinned = village != null && favOwnerIds.contains("${village!!.code}|${o.name}|${o.father}")

                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { if (expanded) expandedKeys[key] = false else expandAndLoadOwner(o) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(o.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    if (o.father.isNotBlank()) {
                                        Text("पिता/पति: ${o.father}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                TextButton(onClick = {
                                    val d = district ?: return@TextButton
                                    val t = tehsil ?: return@TextButton
                                    val v = village ?: return@TextButton
                                    val added = AppStore.toggleFavoriteOwner(context, FavoriteOwner(d, t, v, o.name, o.father))
                                    refreshPins()
                                    Toast.makeText(context, if (added) "पिन किया गया" else "पिन हटाया", Toast.LENGTH_SHORT).show()
                                }) { Text(if (pinned) "★" else "☆", fontSize = 16.sp) }
                                Text(if (expanded) "▲" else "▼", fontSize = 12.sp)
                            }

                            if (!rows.isNullOrEmpty()) {
                                val totalHa = totalAreaForRows(rows)
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                        .padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        "कुल भूमि (${rows.size}): %.6f हे. • %.3f बीघा • %.2f बिस्वा • %.3f एकड़"
                                            .format(totalHa, totalHa * 3.95369, totalHa * 3.95369 * 20, totalHa * 2.47105),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        OutlinedButton(enabled = busyKey == null, onClick = { saveCombinedPdf(o) }) {
                                            Text(
                                                if (busyKey == "all|$key") "PDF..." else "सभी खाते PDF",
                                                fontSize = 11.sp,
                                                color = Color(0xFFC62828),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        OutlinedButton(
                                            enabled = busyKey == null,
                                            onClick = {
                                                val d = district ?: return@OutlinedButton
                                                val t = tehsil ?: return@OutlinedButton
                                                val v = village ?: return@OutlinedButton
                                                scope.launch {
                                                    busyKey = "csv|$key"
                                                    try {
                                                        withContext(Dispatchers.IO) {
                                                            CsvExport.saveOwnerDetailsCsv(context, d, t, v, fasli, o.name, rows, rorCache)
                                                        }
                                                        Toast.makeText(context, "CSV Downloads में सेव हुई", Toast.LENGTH_SHORT).show()
                                                    } catch (_: Exception) {
                                                        errorText = "CSV सेव नहीं हो सकी।"
                                                    } finally {
                                                        busyKey = null
                                                    }
                                                }
                                            }
                                        ) { Text("CSV", fontSize = 11.sp) }
                                        TextButton(onClick = { onDismiss(); onOpenVaadParty(o.name) }) {
                                            Text("वाद", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }

                            if (expanded) {
                                HorizontalDivider(color = g.cardBorderTop.copy(alpha = 0.3f))
                                when {
                                    loadingOwner && rows == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text("विवरण लोड हो रहा है...", fontSize = 12.sp)
                                    }
                                    ownerErrors[key] != null -> Text(ownerErrors[key]!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                    rows != null && rows.isEmpty() -> Text("कोई रिकॉर्ड नहीं मिला।", fontSize = 12.sp)
                                    rows != null -> rows.forEach { r ->
                                        val rk = "${r.khata}|${r.uniqueCode}"
                                        val det = rorCache[rk]
                                        val isMon = village != null && monitoredIds.contains("${village!!.code}|${r.khata}|${r.uniqueCode}")
                                        Column(
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(0.8.dp, g.cardBorderTop.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                                .padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text("खाता: ${r.khata} • गाटा: ${r.khasra} • ${r.area} हे.", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                OutlinedButton(enabled = busyKey == null, onClick = { saveOriginalPdf(r) }) {
                                                    Text(
                                                        if (busyKey == "orig|$rk") "PDF..." else "मूल PDF",
                                                        fontSize = 11.sp,
                                                        color = Color(0xFFC62828),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                OutlinedButton(onClick = { openOfficialPortal(r) }) { Text("पोर्टल", fontSize = 11.sp) }
                                                OutlinedButton(onClick = {
                                                    onDismiss(); onOpenNaksha(district?.hindi, tehsil?.hindi, village?.hindi, r.khasra)
                                                }) { Text("नक्शा", fontSize = 11.sp) }
                                                OutlinedButton(onClick = {
                                                    onDismiss(); onOpenVaadGata(district?.hindi, tehsil?.hindi, village?.pargana, village?.hindi, r.khasra)
                                                }) { Text("वाद", fontSize = 11.sp) }
                                                OutlinedButton(onClick = {
                                                    val d = district ?: return@OutlinedButton
                                                    val t = tehsil ?: return@OutlinedButton
                                                    val v = village ?: return@OutlinedButton
                                                    val id = "${v.code}|${r.khata}|${r.uniqueCode}"
                                                    if (isMon) {
                                                        AppStore.removeMonitored(context, id)
                                                        refreshPins()
                                                        Toast.makeText(context, "मॉनिटर से हटाया", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        scope.launch {
                                                            val live = det ?: runCatching {
                                                                BhulekhApi.rorDetail(d.code, t.code, v.code, r.khata, r.uniqueCode)
                                                            }.getOrNull() ?: run {
                                                                Toast.makeText(context, "मॉनिटर जोड़ने के लिए खतौनी विवरण लोड नहीं हुआ।", Toast.LENGTH_SHORT).show()
                                                                return@launch
                                                            }
                                                            rorCache[rk] = live
                                                            AppStore.addOrUpdateMonitored(context, d, t, v, r.khata, r.uniqueCode, o.name, live)
                                                            refreshPins()
                                                            Toast.makeText(context, "मॉनिटर में जुड़ गया", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                }) { Text(if (isMon) "मॉनिटर ✓" else "मॉनिटर", fontSize = 11.sp) }
                                            }
                                            if (det == null) {
                                                TextButton(onClick = { loadRor(r) }) { Text("पूरा विवरण लोड करें", fontSize = 11.sp) }
                                            } else {
                                                RorInlineSummary(det)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (directHits.isNotEmpty()) {
                Text("खतौनी रिकॉर्ड (${directHits.size})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                directHits.forEach { r ->
                    val rk = "${r.khata}|${r.uniqueCode}"
                    val det = rorCache[rk]
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!r.name.isNullOrBlank()) {
                                Text(
                                    "${r.name}${if (!r.father.isNullOrBlank()) " / ${r.father}" else ""}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Text("खाता: ${r.khata} • गाटा: ${r.khasra} • ${r.area} हे.", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(enabled = busyKey == null, onClick = { saveOriginalPdf(r) }) {
                                    Text("मूल PDF", fontSize = 11.sp, color = Color(0xFFC62828), fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(onClick = { openOfficialPortal(r) }) { Text("पोर्टल", fontSize = 11.sp) }
                                OutlinedButton(onClick = {
                                    onDismiss(); onOpenNaksha(district?.hindi, tehsil?.hindi, village?.hindi, r.khasra)
                                }) { Text("नक्शा", fontSize = 11.sp) }
                                OutlinedButton(onClick = {
                                    onDismiss(); onOpenVaadGata(district?.hindi, tehsil?.hindi, village?.pargana, village?.hindi, r.khasra)
                                }) { Text("वाद", fontSize = 11.sp) }
                            }
                            if (det == null) {
                                TextButton(onClick = { loadRor(r) }) { Text("पूरा विवरण लोड करें", fontSize = 11.sp) }
                            } else {
                                RorInlineSummary(det)
                            }
                        }
                    }
                }
            }

            if (registryHits.isNotEmpty()) {
                Text("कैश्ड रजिस्ट्री (${registryHits.size})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                registryHits.take(15).forEach { row ->
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                        Text(row.cells.filter { it.isNotBlank() }.joinToString(" • "), fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                    }
                }
            }

            if (hasSearched && !searching && errorText == null && ownerHits.isEmpty() && directHits.isEmpty() && registryHits.isEmpty()) {
                Text("कोई रिकॉर्ड नहीं मिला।", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
    }

    when (picker) {
        "district" -> PickerDialog(
            title = "जिला चुनें",
            items = BhulekhApi.districts,
            label = { "${it.hindi} (${it.english})" },
            onDismiss = { picker = null },
            onPick = { picked ->
                picker = null
                district = picked; tehsil = null; village = null
                tehsils = emptyList(); villages = emptyList()
                villageOwners = emptyList(); loadedOwnersVillageCode = ""
                ownerHits = emptyList(); directHits = emptyList(); hasSearched = false; fasli = ""
                clearLocationCaches()
                scope.launch {
                    loadingLocation = true; statusText = "तहसील सूची लोड हो रही है..."
                    runCatching { tehsils = BhulekhApi.tehsils(picked.code) }
                        .onFailure { errorText = "तहसील सूची नहीं मिली।" }
                    loadingLocation = false
                }
            }
        )
        "tehsil" -> PickerDialog(
            title = "तहसील चुनें",
            items = tehsils,
            label = { if (it.english.isBlank()) it.hindi else "${it.hindi} (${it.english})" },
            onDismiss = { picker = null },
            onPick = { picked ->
                val d = district ?: return@PickerDialog
                picker = null
                tehsil = picked; village = null; villages = emptyList()
                villageOwners = emptyList(); loadedOwnersVillageCode = ""
                ownerHits = emptyList(); directHits = emptyList(); hasSearched = false; fasli = ""
                clearLocationCaches()
                scope.launch {
                    loadingLocation = true; statusText = "ग्राम सूची लोड हो रही है..."
                    runCatching { villages = BhulekhApi.villages(d.code, picked.code) }
                        .onFailure { errorText = "ग्राम सूची नहीं मिली।" }
                    loadingLocation = false
                }
            }
        )
        "village" -> PickerDialog(
            title = "ग्राम चुनें",
            items = villages,
            label = { "${it.hindi}${if (it.english.isNotBlank()) " (${it.english})" else ""}${if (it.pargana.isNotBlank()) " • ${it.pargana}" else ""}" },
            onDismiss = { picker = null },
            onPick = { picked ->
                val d = district ?: return@PickerDialog
                picker = null
                village = picked
                villageOwners = emptyList(); loadedOwnersVillageCode = ""
                ownerHits = emptyList(); directHits = emptyList(); hasSearched = false
                clearLocationCaches()
                BhulekhApi.prefetchOwners(d.code, picked.code)
                scope.launch { fasli = BhulekhApi.currentFasli(picked.code, d.code) }
            }
        )
    }
}

@Composable
private fun RorInlineSummary(det: RorDetail) {
    val totalHa = AppStore.totalAreaOf(det)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            "कुल: %.6f हे. (%.3f बीघा)%s".format(
                totalHa, totalHa * 3.95369,
                if (det.revenuePayable.isNotBlank()) " • भू-राजस्व: ₹${det.revenuePayable}" else ""
            ),
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        if (det.landTypes.isNotEmpty()) {
            Text("श्रेणी: ${det.landTypes.joinToString(" | ")}", fontSize = 11.sp)
        }
        if (det.khasraDetails.isNotEmpty()) {
            Text(
                "गाटा (${det.khasraDetails.size}): " + det.khasraDetails.joinToString(", ") { "${it.khasra} (${it.area})" },
                fontSize = 11.sp
            )
        }
        if (det.owners.isNotEmpty()) {
            Text("सह-खातेदार (${det.owners.size}):", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            det.owners.take(8).forEach { o ->
                Text(
                    "• ${o.name} / ${o.father}" +
                        (if (o.hissa.isNotBlank()) " • ${o.hissa} हे." else "") +
                        (if (o.share.isNotBlank() && o.share != "-") " • अंश: ${o.share}" else ""),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (det.owners.size > 8) {
                Text("... और ${det.owners.size - 8} खातेदार (मूल PDF में देखें)", fontSize = 10.5.sp)
            }
        }
        if (det.chargeTexts.isNotEmpty()) {
            Text("बंधक (18.1): ${det.chargeTexts.joinToString(" | ")}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
        }
        if (det.pendingCaseTexts.isNotEmpty()) {
            Text("विचाराधीन वाद (17): ${det.pendingCaseTexts.joinToString(" | ")}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
        }
        if (det.remarks.isNotEmpty()) {
            Text("आदेश (${det.remarks.size}):", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            det.remarks.take(5).forEach {
                Text("• $it", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
