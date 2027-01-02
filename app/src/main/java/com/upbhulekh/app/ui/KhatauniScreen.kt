package com.upbhulekh.app.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.HindiMatcher
import com.upbhulekh.app.data.Owner
import com.upbhulekh.app.data.RecordRow
import com.upbhulekh.app.data.RorDetail
import com.upbhulekh.app.data.ShareSummary
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.Village
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.GlassDialog
import com.upbhulekh.app.ui.theme.GlassDragHandle
import com.upbhulekh.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

internal fun saveRecent(context: Context, preset: Preset) {
    val json = JSONObject()
        .put("dc", preset.district.code).put("dh", preset.district.hindi).put("de", preset.district.english)
        .put("tc", preset.tehsil.code).put("th", preset.tehsil.hindi).put("te", preset.tehsil.english)
        .put("vc", preset.village.code).put("vh", preset.village.hindi).put("ve", preset.village.english)
        .put("vp", preset.village.pargana)
    context.getSharedPreferences("bhulekh", Context.MODE_PRIVATE)
        .edit().putString("recent", json.toString()).apply()
}

internal fun loadRecent(context: Context): Preset? = try {
    val text = context.getSharedPreferences("bhulekh", Context.MODE_PRIVATE).getString("recent", null)
    if (text == null) null else {
        val o = JSONObject(text)
        Preset(
            District(o.getString("dc"), o.getString("dh"), o.getString("de")),
            Tehsil(o.getString("tc"), o.getString("th"), o.getString("te")),
            Village(o.getString("vc"), o.getString("vh"), o.getString("ve"), o.getString("vp"))
        )
    }
} catch (_: Exception) {
    null
}

// ---- "opened" tick marks (persisted per village) ----

private fun ownerKey(owner: Owner): String = "${owner.name}\u0001${owner.father}"

private fun loadOpened(context: Context, villageCode: String): Set<String> =
    context.getSharedPreferences("bhulekh", Context.MODE_PRIVATE)
        .getStringSet("opened_$villageCode", emptySet())?.toSet() ?: emptySet()

private fun saveOpened(context: Context, villageCode: String, opened: Set<String>) {
    context.getSharedPreferences("bhulekh", Context.MODE_PRIVATE)
        .edit().putStringSet("opened_$villageCode", opened).apply()
}

private enum class SearchMode(val hindi: String) {
    GATA("गाटा/खसरा द्वारा खोजें"),
    KHATA("खाता संख्या द्वारा खोजें"),
    NAME("खातेदार के नाम द्वारा खोजें")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KhatauniScreen(
    preset: Preset?,
    khasraMode: Boolean = false,
    initialDistrict: District? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tts = rememberHindiTts()

    var district by remember { mutableStateOf(preset?.district ?: initialDistrict) }
    var tehsil by remember { mutableStateOf(preset?.tehsil) }
    var village by remember { mutableStateOf(preset?.village) }
    var tehsils by remember { mutableStateOf<List<Tehsil>>(emptyList()) }
    var villages by remember { mutableStateOf<List<Village>>(emptyList()) }
    var step by remember { mutableStateOf(if (preset != null) 2 else 1) }

    var picker by remember { mutableStateOf<String?>(null) } // district/tehsil/village
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var fasli by remember { mutableStateOf("") }
    var wholeVillage by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(SearchMode.GATA) }
    var input by remember { mutableStateOf("") }

    var records by remember { mutableStateOf<List<RecordRow>?>(null) }
    var owners by remember { mutableStateOf<List<Owner>?>(null) }
    var nameFilter by remember { mutableStateOf("") }
    var fatherFilter by remember { mutableStateOf("") }

    var openedOwners by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pdfBusyKey by remember { mutableStateOf<String?>(null) }
    var pdfProgress by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    var sheetOwner by remember { mutableStateOf<Owner?>(null) }
    var sheetRecords by remember { mutableStateOf<List<RecordRow>?>(null) }
    var ror by remember { mutableStateOf<RorDetail?>(null) }
    var rorRecord by remember { mutableStateOf<RecordRow?>(null) }

    fun run(block: suspend () -> Unit) {
        scope.launch {
            loading = true; error = null
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "डेटा नहीं मिला। सर्वर धीमा है, कृपया फिर से कोशिश करें।"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(initialDistrict) {
        if (preset == null && initialDistrict != null) {
            loading = true
            try {
                tehsils = BhulekhApi.tehsils(initialDistrict.code)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "तहसील सूची लोड नहीं हुई। कृपया फिर कोशिश करें।"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(village) {
        val d = district; val v = village
        fasli = ""
        if (d != null && v != null) {
            // Start the slow whole-village owner fetch now, in the
            // background, so it is ready when the user asks for it.
            BhulekhApi.prefetchOwners(d.code, v.code)
            fasli = BhulekhApi.currentFasli(v.code, d.code)
        }
    }

    LaunchedEffect(village?.code) {
        openedOwners = village?.let { loadOpened(context, it.code) } ?: emptySet()
    }

    fun markOpened(owner: Owner) {
        val v = village ?: return
        val key = ownerKey(owner)
        if (key !in openedOwners) {
            openedOwners = openedOwners + key
            saveOpened(context, v.code, openedOwners)
        }
    }

    /**
     * Per-khata PDF in the original official portal format. Separate from
     * [downloadPdf] (easy-format combined PDF), which is unchanged.
     * [knownDetail] avoids refetching when the detail dialog is already open.
     */
    fun downloadOriginalPdf(
        owner: Owner?,
        record: RecordRow,
        knownDetail: RorDetail? = null
    ) {
        val d = district; val t = tehsil; val v = village
        if (d == null || t == null || v == null || pdfBusyKey != null) return
        pdfBusyKey = "original|${record.khata}|${record.uniqueCode}"
        pdfProgress = "मूल प्रारूप PDF बन रहा है..."
        scope.launch {
            try {
                val detail = knownDetail ?: BhulekhApi.rorDetail(
                    d.code, t.code, v.code, record.khata, record.uniqueCode
                )
                val uri = withContext(Dispatchers.IO) {
                    KhatauniPdf.saveToDownloads(
                        context, OriginalKhatauniPdf.fileName(v, record.khata)
                    ) { out ->
                        OriginalKhatauniPdf.writePdf(out, d, t, v, fasli, record, detail, context = context)
                    }
                }
                if (owner != null) markOpened(owner)
                pdfBusyKey = null
                pdfProgress = null
                val result = snackbarHostState.showSnackbar(
                    message = "PDF Downloads mein save ho gaya",
                    actionLabel = "खोलें",
                    withDismissAction = true
                )
                if (result == SnackbarResult.ActionPerformed) {
                    KhatauniPdf.openPdf(context, uri)
                }
            } catch (_: Exception) {
                pdfBusyKey = null
                pdfProgress = null
                snackbarHostState.showSnackbar(
                    message = "PDF नहीं बन सका। सर्वर धीमा है, फिर से कोशिश करें।",
                    withDismissAction = true
                )
            } finally {
                pdfBusyKey = null
                pdfProgress = null
            }
        }
    }

    fun downloadPdf(owner: Owner) {
        val d = district; val t = tehsil; val v = village
        if (d == null || t == null || v == null || pdfBusyKey != null) return
        pdfBusyKey = ownerKey(owner)
        pdfProgress = "PDF बन रहा है..."
        scope.launch {
            try {
                val ownerRecordList = BhulekhApi.ownerRecords(d.code, v.code, owner.name)
                if (ownerRecordList.isEmpty()) throw IllegalStateException("कोई रिकॉर्ड नहीं मिला")
                val distinct = ownerRecordList.distinctBy { "${it.khata}|${it.uniqueCode}" }
                // Fetch khata details in parallel (max 4 at a time); each
                // portal call takes ~2s+, so serial fetching was very slow.
                val doneCount = AtomicInteger(0)
                pdfProgress = "PDF बन रहा है... खाता 0/${distinct.size}"
                val semaphore = Semaphore(4)
                val details: Map<String, RorDetail> = coroutineScope {
                    distinct.map { record ->
                        async {
                            semaphore.withPermit {
                                val detail = try {
                                    BhulekhApi.rorDetail(
                                        d.code, t.code, v.code, record.khata, record.uniqueCode
                                    )
                                } catch (_: Exception) {
                                    // Summary row still goes into the PDF.
                                    null
                                }
                                pdfProgress =
                                    "PDF बन रहा है... खाता ${doneCount.incrementAndGet()}/${distinct.size}"
                                if (detail != null) "${record.khata}|${record.uniqueCode}" to detail
                                else null
                            }
                        }
                    }.awaitAll().filterNotNull().toMap()
                }
                val uri = withContext(Dispatchers.IO) {
                    KhatauniPdf.saveToDownloads(context, KhatauniPdf.fileName(v, owner)) { out ->
                        KhatauniPdf.writePdf(out, d, t, v, fasli, owner, ownerRecordList, details, context = context)
                    }
                }
                markOpened(owner)
                pdfBusyKey = null
                pdfProgress = null
                val result = snackbarHostState.showSnackbar(
                    message = "PDF Downloads mein save ho gaya",
                    actionLabel = "खोलें",
                    withDismissAction = true
                )
                if (result == SnackbarResult.ActionPerformed) {
                    KhatauniPdf.openPdf(context, uri)
                }
            } catch (_: Exception) {
                pdfBusyKey = null
                pdfProgress = null
                snackbarHostState.showSnackbar(
                    message = "PDF नहीं बन सका। सर्वर धीमा है, फिर से कोशिश करें।",
                    withDismissAction = true
                )
            } finally {
                pdfBusyKey = null
                pdfProgress = null
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar(if (khasraMode) "खसरा देखें" else "खतौनी (Real Time)", onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.fillMaxSize().padding(16.dp).imePadding().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step == 1) {
                    SelectField("जिला (Jila)", district?.hindi ?: "जिला चुनें") { picker = "district" }
                    SelectField(
                        "तहसील (Tehsil)", tehsil?.hindi ?: "तहसील चुनें",
                        enabled = district != null
                    ) {
                        val d = district ?: return@SelectField
                        if (tehsils.isEmpty()) run { tehsils = BhulekhApi.tehsils(d.code); picker = "tehsil" }
                        else picker = "tehsil"
                    }
                    SelectField(
                        "ग्राम (Gram)", village?.hindi ?: "ग्राम चुनें",
                        enabled = tehsil != null
                    ) {
                        val d = district ?: return@SelectField
                        val t = tehsil ?: return@SelectField
                        if (villages.isEmpty()) run {
                            villages = BhulekhApi.villages(d.code, t.code); picker = "village"
                        } else picker = "village"
                    }
                    Button(
                        onClick = {
                            val d = district; val t = tehsil; val v = village
                            if (d != null && t != null && v != null) {
                                saveRecent(context, Preset(d, t, v))
                                step = 2
                            }
                        },
                        enabled = district != null && tehsil != null && village != null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("आगे बढ़ें (Next)", fontSize = 17.sp) }
                } else {
                    val d = district; val t = tehsil; val v = village
                    if (d != null && t != null && v != null) {
                        Text(
                            "${v.hindi} (${t.hindi})", fontSize = 20.sp, fontWeight = FontWeight.Bold
                        )
                        Text("जिला: ${d.hindi} • ग्राम कोड: ${v.code}", fontSize = 14.sp)
                        TextButton(onClick = {
                            step = 1; records = null; owners = null; error = null
                            wholeVillage = false; input = ""; fasli = ""
                            sheetOwner = null; sheetRecords = null; ror = null; rorRecord = null
                        }) {
                            Text("← ग्राम बदलें")
                        }

                        if (khasraMode) {
                            Text(
                                "गाटा/खसरा संख्या डालें — उस गाटे का खाता, खातेदार और क्षेत्रफल दिखेगा।",
                                fontSize = 15.sp
                            )
                        }
                        if (!khasraMode) SelectField(
                            "फसली वर्ष",
                            if (fasli.isNotBlank()) "वर्तमान फसली ($fasli)" else "वर्तमान फसली"
                        ) { /* only current fasli in app */ }

                        if (!khasraMode) Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(wholeVillage, { wholeVillage = it })
                            Text("पूरे ग्राम का विवरण", fontSize = 16.sp)
                        }

                        if (!wholeVillage) {
                            if (!khasraMode) for (m in SearchMode.values()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        if (mode != m) { mode = m; input = ""; records = null; error = null }
                                    }
                                ) {
                                    RadioButton(mode == m, {
                                        if (mode != m) { mode = m; input = ""; records = null; error = null }
                                    })
                                    Text(m.hindi, fontSize = 16.sp)
                                }
                            }
                            OutlinedTextField(
                                value = input, onValueChange = { input = it },
                                label = {
                                    Text(
                                        when (mode) {
                                            SearchMode.GATA -> "गाटा/खसरा संख्या दर्ज करें..."
                                            SearchMode.KHATA -> "खाता संख्या दर्ज करें..."
                                            SearchMode.NAME -> "खातेदार का नाम दर्ज करें (हिंदी)..."
                                        }
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = if (mode == SearchMode.KHATA) KeyboardType.Number
                                    else KeyboardType.Text
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Button(
                            onClick = {
                                records = null; owners = null
                                run {
                                    if (wholeVillage) {
                                        owners = BhulekhApi.allOwners(d.code, v.code)
                                    } else {
                                        records = when (mode) {
                                            SearchMode.GATA -> BhulekhApi.searchByGata(d.code, v.code, input)
                                            SearchMode.KHATA -> BhulekhApi.searchByKhata(d.code, v.code, input)
                                            SearchMode.NAME -> BhulekhApi.searchByName(d.code, v.code, input)
                                        }
                                    }
                                }
                            },
                            enabled = wholeVillage || input.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) { Text("खोजें", fontSize = 17.sp) }

                        owners?.let { list ->
                            Text(
                                "ग्राम के समस्त खातेदार (कुल: ${list.size})",
                                fontSize = 17.sp, fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    nameFilter, { nameFilter = it },
                                    label = { Text("नाम खोजें...") }, singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    fatherFilter, { fatherFilter = it },
                                    label = { Text("पिता खोजें...") }, singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            val filtered = list.filter {
                                (nameFilter.isBlank() || HindiMatcher.matches(nameFilter.trim(), it.name, it.father)) &&
                                    (fatherFilter.isBlank() || HindiMatcher.matches(fatherFilter.trim(), it.father))
                            }
                            Text("दिख रहे हैं: ${filtered.size}", fontSize = 13.sp)
                            LazyColumn(
                                Modifier.fillMaxWidth().heightIn(max = 560.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(filtered) { _, owner ->
                                    GlassCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp)
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(owner.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                                Text("पिता/पति: ${owner.father}", fontSize = 14.sp)
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            OutlinedButton(
                                                onClick = { downloadPdf(owner) },
                                                enabled = pdfBusyKey == null,
                                                modifier = Modifier.heightIn(min = 44.dp)
                                            ) {
                                                Text(
                                                    "PDF",
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFC62828)
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            val isOpened = ownerKey(owner) in openedOwners
                                            Button(
                                                onClick = {
                                                    markOpened(owner)
                                                    sheetOwner = owner; sheetRecords = null
                                                    run {
                                                        val recs =
                                                            BhulekhApi.ownerRecords(d.code, v.code, owner.name)
                                                        sheetRecords = recs
                                                        // Prefetch khata details in the
                                                        // background so देखें/PDF open fast.
                                                        scope.launch {
                                                            for (rec in recs.distinctBy {
                                                                "${it.khata}|${it.uniqueCode}"
                                                            }.take(6)) {
                                                                runCatching {
                                                                    BhulekhApi.rorDetail(
                                                                        d.code, t.code, v.code,
                                                                        rec.khata, rec.uniqueCode
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                                colors = if (isOpened) {
                                                    ButtonDefaults.buttonColors(
                                                        containerColor = Color(0xFFDFF5E1),
                                                        contentColor = Color(0xFF1B7A2E)
                                                    )
                                                } else {
                                                    ButtonDefaults.buttonColors(
                                                        containerColor = Color(0xFFE3F0FC),
                                                        contentColor = Color(0xFF1565C0)
                                                    )
                                                },
                                                modifier = Modifier.width(60.dp).heightIn(min = 44.dp)
                                            ) {
                                                Text(
                                                    if (isOpened) "✓" else "+",
                                                    fontSize = 20.sp, fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        records?.let { list ->
                            if (list.isEmpty()) {
                                Text("कोई डेटा नहीं मिला (No Data Found)", fontSize = 16.sp)
                            } else {
                                Text(
                                    "परिणाम (कुल रिकॉर्ड: ${list.size})",
                                    fontSize = 17.sp, fontWeight = FontWeight.Bold
                                )
                                for (record in list) {
                                    RecordCard(record) {
                                        rorRecord = record
                                        run {
                                            ror = BhulekhApi.rorDetail(
                                                d.code, t.code, v.code, record.khata, record.uniqueCode
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp)
                }
                Text(
                    DISCLAIMER, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(24.dp))
            }

            if (loading || pdfBusyKey != null) {
                LoadingOverlay(pdfProgress)
            }
        }
    }

    when (picker) {
        "district" -> PickerDialog(
            "जिला चुनें", BhulekhApi.districts,
            { "${it.hindi} (${it.english})" },
            onDismiss = { picker = null }
        ) {
            district = it; tehsil = null; village = null
            tehsils = emptyList(); villages = emptyList(); picker = null
            BhulekhApi.prefetchTehsils(it.code)
        }
        "tehsil" -> PickerDialog(
            "तहसील चुनें", tehsils,
            { "${it.hindi} (${it.english})" },
            onDismiss = { picker = null }
        ) {
            tehsil = it; village = null; villages = emptyList(); picker = null
            district?.let { d -> BhulekhApi.prefetchVillages(d.code, it.code) }
        }
        "village" -> PickerDialog(
            "ग्राम चुनें", villages,
            { "${it.hindi} (${it.english})" },
            onDismiss = { picker = null }
        ) {
            village = it; picker = null
        }
    }

    val owner = sheetOwner
    if (owner != null) {
        val g = LocalGlassPalette.current
        val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ModalBottomSheet(
            onDismissRequest = { sheetOwner = null },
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
                    .background(
                        Brush.verticalGradient(listOf(g.dialogTop, g.dialogBottom)),
                        sheetShape
                    )
                    .border(
                        width = 1.25.dp,
                        brush = Brush.linearGradient(
                            listOf(g.dialogBorderTop, g.dialogBorderBottom)
                        ),
                        shape = sheetShape
                    )
                    .padding(horizontal = 16.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    GlassDragHandle()
                }
                Text(
                    "खातेदार विवरण: ${owner.name}",
                    fontSize = 18.sp, fontWeight = FontWeight.Bold
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "पिता/पति: ${owner.father}", fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { downloadPdf(owner) },
                        enabled = pdfBusyKey == null
                    ) {
                        Text("PDF डाउनलोड", fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                    }
                }
                val list = sheetRecords
                if (list == null) {
                    CircularProgressIndicator()
                } else {
                    Text("कुल रिकॉर्ड: ${list.size}", fontSize = 15.sp)
                    val d = district; val t = tehsil; val v = village
                    for (record in list) {
                        RecordCard(
                            record,
                            onOriginalPdf = { downloadOriginalPdf(owner, record) },
                            originalPdfBusy =
                                pdfBusyKey == "original|${record.khata}|${record.uniqueCode}",
                            originalPdfEnabled = pdfBusyKey == null
                        ) {
                            if (d != null && t != null && v != null) {
                                markOpened(owner)
                                sheetOwner = null
                                rorRecord = record
                                run {
                                    ror = BhulekhApi.rorDetail(
                                        d.code, t.code, v.code, record.khata, record.uniqueCode
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    ror?.let { detail ->
        GlassDialog(
            onDismissRequest = { ror = null },
            title = { Text("खतौनी विवरण - खाता ${detail.khata}", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            buttons = {
                val record = rorRecord
                if (record != null) {
                    val dName = district?.hindi.orEmpty()
                    val tName = tehsil?.hindi.orEmpty()
                    val vName = village?.hindi.orEmpty()
                    val summary = ShareSummary.formatKhatauni(vName, tName, dName, detail)
                    SpeakButton(text = summary, tts = tts)
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = {
                            safeShareText(context, summary, "खतौनी सारांश शेयर करें")
                        }
                    ) {
                        Text("शेयर", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = {
                            ror = null
                            downloadOriginalPdf(null, record, knownDetail = detail)
                        },
                        enabled = pdfBusyKey == null
                    ) {
                        Text(
                            if (pdfBusyKey == "original|${record.khata}|${record.uniqueCode}")
                                "बन रहा है..." else "मूल PDF",
                            fontWeight = FontWeight.Bold, color = Color(0xFFC62828)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                TextButton(onClick = { ror = null }) { Text("बंद करें") }
            }
        ) {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("यूनीक कोड: ${detail.uniqueCode}", fontSize = 13.sp)
                if (detail.landTypes.isNotEmpty()) {
                    Text("भूमि का प्रकार", fontWeight = FontWeight.Bold)
                    detail.landTypes.forEach { Text(it, fontSize = 14.sp) }
                }
                if (detail.khasras.isNotEmpty()) {
                    Text("गाटा/खसरा व क्षेत्रफल", fontWeight = FontWeight.Bold)
                    detail.khasras.forEach { (khasra, area) ->
                        Text("गाटा $khasra — $area हेक्टेयर", fontSize = 15.sp)
                    }
                }
                if (detail.owners.isNotEmpty()) {
                    Text("खातेदार", fontWeight = FontWeight.Bold)
                    detail.owners.forEach { o ->
                        Column {
                            Text(
                                "${o.name}, पिता/पति: ${o.father}",
                                fontSize = 15.sp, fontWeight = FontWeight.Bold
                            )
                            Text(
                                "पता: ${o.address}" +
                                    (if (o.share.isNotBlank() && o.share != "-") " • अंश: ${o.share}" else "") +
                                    (if (o.hissa.isNotBlank()) " • क्षेत्रफल: ${o.hissa} हे." else ""),
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                if (detail.revenuePayable.isNotBlank()) {
                    Text("भू-राजस्व देय: ₹${detail.revenuePayable}", fontSize = 15.sp)
                }
                if (detail.remarks.isNotEmpty()) {
                    Text("टिप्पणी / आदेश", fontWeight = FontWeight.Bold)
                    detail.remarks.forEach { Text(it, fontSize = 14.sp) }
                }
                Text(DISCLAIMER, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
