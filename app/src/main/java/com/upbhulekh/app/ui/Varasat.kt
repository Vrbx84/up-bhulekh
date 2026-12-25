package com.upbhulekh.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.VarasatApi
import com.upbhulekh.app.data.VarasatApplication
import com.upbhulekh.app.data.VarasatFullDetail
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.GlassDialog
import kotlinx.coroutines.launch

/**
 * वरासत स्थिति — native screen over rccms.up.gov.in/varasat_api
 * (no captcha required on the portal).
 */
@Composable
fun VarasatScreen(onBack: () -> Unit, onOpenWeb: (String, String) -> Unit) {
    val scope = rememberCoroutineScope()
    var caseNo by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var loadingText by remember { mutableStateOf("खोज रहे हैं...") }
    var error by remember { mutableStateOf<String?>(null) }
    var searched by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<VarasatApplication>>(emptyList()) }
    var detail by remember { mutableStateOf<VarasatFullDetail?>(null) }

    fun doSearch() {
        val q = caseNo.trim()
        if (q.isEmpty() || loading) return
        loading = true
        loadingText = "वरासत आवेदन खोज रहे हैं..."
        error = null
        searched = false
        results = emptyList()
        scope.launch {
            try {
                results = VarasatApi.searchApplications(q)
                searched = true
            } catch (e: Exception) {
                error = "आवेदन की जानकारी नहीं मिली। कृपया नेटवर्क जांचें या वेबसाइट पर खोलकर देखें।"
            } finally {
                loading = false
            }
        }
    }

    fun openDetail(app: VarasatApplication) {
        if (loading) return
        loading = true
        loadingText = "पूरा विवरण ला रहे हैं..."
        error = null
        scope.launch {
            try {
                detail = VarasatApi.fetchFullDetail(app)
            } catch (e: Exception) {
                detail = VarasatFullDetail(app, emptyList(), emptyList())
                error = "गाटा/वारिस विवरण पूरा लोड नहीं हो सका — आवेदन का सारांश दिखाया गया है।"
            } finally {
                loading = false
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("वरासत स्थिति", onBack) }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "उत्तराधिकार / वरासत आवेदन संख्या डालकर स्थिति और वारिस/गाटा विवरण सीधे ऐप में देखें।",
                fontSize = 15.sp
            )
            OutlinedTextField(
                value = caseNo,
                onValueChange = { caseNo = it },
                label = { Text("आवेदन संख्या (Application No.)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { doSearch() }),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { doSearch() },
                    enabled = caseNo.isNotBlank() && !loading,
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp)
                ) { Text("आवेदन खोजें", fontSize = 16.sp) }
                OutlinedButton(
                    onClick = {
                        caseNo = ""
                        results = emptyList()
                        searched = false
                        error = null
                    },
                    enabled = !loading,
                    modifier = Modifier.heightIn(min = 50.dp)
                ) { Text("रिसेट") }
            }

            if (loading) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(loadingText, fontSize = 15.sp)
                    }
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
            }

            if (searched && results.isEmpty()) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("कोई रिकॉर्ड नहीं मिला", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "कृपया आवेदन संख्या दोबारा जांचें और फिर खोजें।",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            results.forEachIndexed { index, app ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { openDetail(app) }
                ) {
                    Column(
                        Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "${index + 1}. आवेदन संख्या: ${app.caseNo.ifBlank { "-" }}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        if (app.applicantName.isNotBlank()) {
                            Text("आवेदक: ${app.applicantName}", fontSize = 14.sp)
                        }
                        if (app.applicantFatherName.isNotBlank()) {
                            val lbl = app.applicantRelationType.ifBlank { "पिता/पति" }
                            Text("$lbl: ${app.applicantFatherName}", fontSize = 14.sp)
                        }
                        if (app.deceasedName.isNotBlank()) {
                            Text("मृतक खातेदार: ${app.deceasedName}", fontSize = 14.sp)
                        }
                        if (app.village.isNotBlank() || app.tehsil.isNotBlank()) {
                            Text(
                                "ग्राम: ${app.village.ifBlank { "-" }}, तहसील: ${app.tehsil.ifBlank { "-" }}",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (app.statusText.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "स्थिति: ${app.statusText}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = { openDetail(app) }) {
                            Text("विवरण देखें")
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { onOpenWeb("वरासत स्थिति", VarasatApi.PORTAL_URL) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("वेबसाइट पर खोलकर देखें") }

            Text(
                "स्रोत: rccms.up.gov.in (राजस्व परिषद्, उ० प्र०)। इस सेवा में कैप्चा नहीं लगता।",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    detail?.let { full ->
        VarasatDetailDialog(full = full, onDismiss = { detail = null })
    }
}

@Composable
private fun VarasatDetailDialog(full: VarasatFullDetail, onDismiss: () -> Unit) {
    val a = full.application
    GlassDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "वरासत रिपोर्ट: ${a.caseNo.ifBlank { "-" }}",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        buttons = {
            TextButton(onClick = onDismiss) { Text("बंद करें") }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionTitle("भाग-1: आवेदन का सारांश")
            DetailRow("जनपद", a.district)
            DetailRow("तहसील", a.tehsil)
            DetailRow("राजस्व ग्राम", a.village)
            DetailRow("लेखपाल हल्का", a.lekhpalName)
            DetailRow("आवेदन तिथि", a.entryDate)
            DetailRow("आवेदक का नाम", a.applicantName)
            DetailRow(a.applicantRelationType.ifBlank { "पिता/पति/संरक्षक" }, a.applicantFatherName)
            DetailRow("मोबाइल", a.applicantMobile)
            DetailRow("पता", a.applicantAddress)
            DetailRow("आवेदन स्थिति", a.statusText)

            HorizontalDivider()
            SectionTitle("भाग-2: मृतक / खातेदार का विवरण")
            val basis = listOf(a.gender, a.khatedarType, a.deceasedName)
                .filter { it.isNotBlank() }.joinToString(" - ")
            DetailRow("उत्तराधिकार आधार", basis)
            DetailRow(a.khatedarDateLabel.ifBlank { "तिथि" }, a.deathDate)
            DetailRow(a.khatedarFatherLabel.ifBlank { "पिता/पति" }, a.deceasedFatherName)
            DetailRow("सम्पत्ति स्रोत", a.propertySource)
            val dAddr = listOf(
                if (a.deceasedMandal.isNotBlank()) "मण्डल: ${a.deceasedMandal}" else "",
                if (a.deceasedDistrict.isNotBlank()) "जनपद: ${a.deceasedDistrict}" else "",
                if (a.deceasedTehsil.isNotBlank()) "तहसील: ${a.deceasedTehsil}" else "",
                a.deceasedAddress
            ).filter { it.isNotBlank() }.joinToString(", ")
            DetailRow("पता", dAddr)

            HorizontalDivider()
            SectionTitle("भाग-3: भू-खण्ड / गाटा विवरण (${full.gatas.size})")
            if (full.gatas.isEmpty()) {
                Text("गाटा विवरण उपलब्ध नहीं।", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                full.gatas.forEachIndexed { idx, g ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${idx + 1}. गाटा: ${g.gataNo.ifBlank { "-" }} | खाता: ${g.khataNo.ifBlank { "-" }}",
                                fontWeight = FontWeight.Bold, fontSize = 13.sp
                            )
                            DetailRow("ग्राम/कोड", "${g.villageName}/${g.villageCode}")
                            DetailRow("खातेदार", g.partyName)
                            DetailRow("पिता/पति", g.fatherName)
                            DetailRow("यूनीक कोड", g.gataUniqueNo)
                            DetailRow("कुल क्षेत्रफल (हे०)", g.gataArea)
                            DetailRow("हिस्सा (हे०)", g.gataShare)
                        }
                    }
                }
            }

            HorizontalDivider()
            SectionTitle("भाग-4: वारिसों का विवरण (${full.waris.size})")
            if (full.waris.isEmpty()) {
                Text("वारिस विवरण उपलब्ध नहीं।", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                full.waris.forEachIndexed { idx, w ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${idx + 1}. ${w.name.ifBlank { "-" }} (${w.relation.ifBlank { "-" }})",
                                fontWeight = FontWeight.Bold, fontSize = 13.sp
                            )
                            DetailRow(w.guardianType.ifBlank { "पिता/पति" }, w.fatherName)
                            DetailRow("उम्र", w.age)
                            DetailRow("पता", w.address)
                            DetailRow("सहमत/असहमत", w.status)
                            if (w.witnessDetail.isNotBlank()) {
                                DetailRow("गवाह", w.witnessDetail)
                            }
                        }
                    }
                }
            }

            if (a.lekhpalStatus.isNotBlank() || a.riStatus.isNotBlank() || a.rejectReason.isNotBlank()) {
                HorizontalDivider()
                SectionTitle("जांच आख्या")
                DetailRow("लेखपाल जांच आख्या", a.lekhpalStatus)
                DetailRow("राजस्व निरीक्षक आख्या", a.riStatus)
                if (a.rejectId == "1") {
                    DetailRow("आदेश दिनांक", a.rejectDate)
                    DetailRow("आदेश संख्या", a.rejectCaseNo)
                } else if (a.rejectId == "2") {
                    DetailRow("पूर्व प्रार्थना पत्र दिनांक", a.rejectDate)
                    DetailRow("पूर्व प्रार्थना पत्र संख्या", a.rejectCaseNo)
                } else {
                    DetailRow("आदेश संख्या", a.rejectCaseNo)
                }
                DetailRow("टिप्पणी", a.rejectReason)
                DetailRow("विवाद कारण", a.disputeReason)
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            "$label: ",
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
        Text(
            value,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
