package com.upbhulekh.app.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.HindiMatcher
import com.upbhulekh.app.data.VaadApi
import com.upbhulekh.app.data.VaadDetail
import com.upbhulekh.app.data.VaadOption
import com.upbhulekh.app.data.VaadResult
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.GlassDialog
import kotlinx.coroutines.launch

private val VAAD_MODES = listOf(
    VaadApi.MODE_CASE to "वाद संख्या द्वारा",
    VaadApi.MODE_GATA to "गाटा द्वारा",
    VaadApi.MODE_PARTY to "नाम द्वारा (वादी/प्रतिवादी)"
)

/**
 * वाद स्थिति — native screen over vaad.up.gov.in (no captcha there).
 * Three modes: कंप्यूटरीकृत वाद संख्या, गाटा द्वारा
 * (जिला→तहसील→परगना→ग्राम→गाटा), and वादी/प्रतिवादी नाम द्वारा.
 * Result rows open the full case detail in-app.
 */
@Composable
fun VaadScreen(
    initialMode: Int,
    initialGata: String? = null,
    initialPartyName: String? = null,
    initialDistrictName: String? = null,
    initialTehsilName: String? = null,
    initialParganaName: String? = null,
    initialVillageName: String? = null,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(initialMode) }
    var loading by remember { mutableStateOf(false) }
    var loadingText by remember { mutableStateOf("लोड हो रहा है...") }
    var error by remember { mutableStateOf<String?>(null) }
    var retryAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var result by remember { mutableStateOf<VaadResult?>(null) }
    var detail by remember { mutableStateOf<VaadDetail?>(null) }
    var picker by remember { mutableStateOf<String?>(null) }

    // One portal session per mode (own cookie jar + viewstate chain).
    val caseSession = remember { VaadApi.Session() }
    val gataSession = remember { VaadApi.Session() }
    val partySession = remember { VaadApi.Session() }

    // --- case-number mode ---
    var caseNo by remember { mutableStateOf("") }

    // --- gata mode ---
    var gDistricts by remember { mutableStateOf<List<VaadOption>>(emptyList()) }
    var gTehsils by remember { mutableStateOf<List<VaadOption>>(emptyList()) }
    var gParganas by remember { mutableStateOf<List<VaadOption>>(emptyList()) }
    var gVillages by remember { mutableStateOf<List<VaadOption>>(emptyList()) }
    var gDistrict by remember { mutableStateOf<VaadOption?>(null) }
    var gTehsil by remember { mutableStateOf<VaadOption?>(null) }
    var gPargana by remember { mutableStateOf<VaadOption?>(null) }
    var gVillage by remember { mutableStateOf<VaadOption?>(null) }
    var gataNo by remember { mutableStateOf(initialGata.orEmpty()) }

    // --- party mode ---
    var pLevel by remember { mutableStateOf("3") } // तहसील स्तर
    var pMandals by remember { mutableStateOf<List<VaadOption>>(emptyList()) }
    var pDistricts by remember { mutableStateOf<List<VaadOption>>(emptyList()) }
    var pTehsils by remember { mutableStateOf<List<VaadOption>>(emptyList()) }
    var pCourts by remember { mutableStateOf<List<VaadOption>>(emptyList()) }
    var pMandal by remember { mutableStateOf<VaadOption?>(null) }
    var pDistrict by remember { mutableStateOf<VaadOption?>(null) }
    var pTehsil by remember { mutableStateOf<VaadOption?>(null) }
    var pCourt by remember { mutableStateOf<VaadOption?>(null) }
    var petType by remember { mutableStateOf("P") } // P=वादी, R=प्रतिवादी
    var pYears by remember { mutableStateOf<List<VaadOption>>(emptyList()) }
    var pYear by remember { mutableStateOf(VaadOption("0", "सभी वर्ष")) }
    var partyName by remember { mutableStateOf(initialPartyName.orEmpty()) }

    fun run(
        text: String = "लोड हो रहा है...",
        retry: (() -> Unit)? = null,
        block: suspend () -> Unit
    ) {
        scope.launch {
            loading = true; loadingText = text; error = null; retryAction = null
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "डेटा नहीं मिला। वाद पोर्टल धीमा है, कृपया फिर से कोशिश करें।"
                retryAction = retry
            } finally {
                loading = false
            }
        }
    }

    fun matchOption(options: List<VaadOption>, query: String?): VaadOption? {
        val q = query?.trim().orEmpty()
        if (q.isEmpty()) return null
        return options.mapNotNull { opt ->
            val s = HindiMatcher.matchScore(q, opt.label)
            if (s > 0) opt to s else null
        }.maxByOrNull { it.second }?.first
    }

    fun gataPick(level: Int, option: VaadOption) {
        when (level) {
            0 -> {
                gDistrict = option; gTehsil = null; gPargana = null; gVillage = null
                gTehsils = emptyList(); gParganas = emptyList(); gVillages = emptyList()
                run("तहसील सूची लोड हो रही है...", retry = { gataPick(0, option) }) {
                    gTehsils = gataSession.gataCascade(0, option.value)
                }
            }
            1 -> {
                gTehsil = option; gPargana = null; gVillage = null
                gParganas = emptyList(); gVillages = emptyList()
                run("परगना सूची लोड हो रही है...", retry = { gataPick(1, option) }) {
                    gParganas = gataSession.gataCascade(1, option.value)
                    // Single pargana: pick it and load villages straight away.
                    if (gParganas.size == 1) {
                        gPargana = gParganas[0]
                        gVillages = gataSession.gataCascade(2, gParganas[0].value)
                    }
                }
            }
            2 -> {
                gPargana = option; gVillage = null; gVillages = emptyList()
                run("ग्राम सूची लोड हो रही है...", retry = { gataPick(2, option) }) {
                    gVillages = gataSession.gataCascade(2, option.value)
                }
            }
            else -> {
                gVillage = option
                gataSession.setGataVillage(option.value)
            }
        }
    }

    fun partyPick(level: Int, option: VaadOption) {
        when (level) {
            0 -> {
                pMandal = option; pDistrict = null; pTehsil = null; pCourt = null
                pDistricts = emptyList(); pTehsils = emptyList(); pCourts = emptyList()
                run("जनपद सूची लोड हो रही है...", retry = { partyPick(0, option) }) {
                    pDistricts = partySession.partyCascade(0, option.value)
                }
            }
            1 -> {
                pDistrict = option; pTehsil = null; pCourt = null
                pTehsils = emptyList(); pCourts = emptyList()
                run("तहसील सूची लोड हो रही है...", retry = { partyPick(1, option) }) {
                    pTehsils = partySession.partyCascade(1, option.value)
                }
            }
            2 -> {
                pTehsil = option; pCourt = null; pCourts = emptyList()
                run("न्यायालय सूची लोड हो रही है...", retry = { partyPick(2, option) }) {
                    pCourts = partySession.partyCascade(2, option.value)
                    if (pCourts.size == 1) {
                        pCourt = pCourts[0]
                        partySession.setPartyCourt(pCourts[0].value)
                    }
                }
            }
            else -> {
                pCourt = option
                partySession.setPartyCourt(option.value)
            }
        }
    }

    // Load the first dropdown list when a mode is first opened.
    // Pre-select navigation params when supplied (e.g. from Global Search),
    // otherwise fall back cleanly to Pratapgarh/Prayagraj if available.
    fun loadGataDistricts() {
        run("जिला सूची लोड हो रही है...", retry = { loadGataDistricts() }) {
            gDistricts = gataSession.startGata()
            if (gDistrict != null) return@run
            val targetDist = matchOption(gDistricts, initialDistrictName)
                ?: if (initialDistrictName.isNullOrBlank()) {
                    gDistricts.firstOrNull {
                        it.label.contains("प्रतापगढ") || it.label.contains("प्रतापगढ़")
                    }
                } else null
            if (targetDist != null) {
                gDistrict = targetDist
                gTehsils = gataSession.gataCascade(0, targetDist.value)
                val targetTeh = matchOption(gTehsils, initialTehsilName)
                if (targetTeh != null) {
                    gTehsil = targetTeh
                    gParganas = gataSession.gataCascade(1, targetTeh.value)
                    val targetPar = matchOption(gParganas, initialParganaName)
                        ?: if (gParganas.size == 1) gParganas[0] else null
                    if (targetPar != null) {
                        gPargana = targetPar
                        gVillages = gataSession.gataCascade(2, targetPar.value)
                        val targetVil = matchOption(gVillages, initialVillageName)
                        if (targetVil != null) {
                            gVillage = targetVil
                            gataSession.setGataVillage(targetVil.value)
                        }
                    }
                }
            }
        }
    }
    fun loadPartyMandals(level: String = pLevel, autoSelectDefault: Boolean = true) {
        run("मण्डल सूची लोड हो रही है...", retry = { loadPartyMandals(level, autoSelectDefault) }) {
            val (mandals, years) = partySession.startParty(level)
            pMandals = mandals
            if (years.isNotEmpty()) pYears = years
            if (!autoSelectDefault || pMandal != null || level != "3") return@run
            val prayagraj = mandals.firstOrNull { it.label.contains("प्रयागराज") }
            if (prayagraj != null) {
                pMandal = prayagraj
                pDistricts = partySession.partyCascade(0, prayagraj.value)
                val targetDist = matchOption(pDistricts, initialDistrictName)
                    ?: if (initialDistrictName.isNullOrBlank()) {
                        pDistricts.firstOrNull {
                            it.label.contains("प्रतापगढ") || it.label.contains("प्रतापगढ़")
                        }
                    } else null
                if (targetDist != null) {
                    pDistrict = targetDist
                    pTehsils = partySession.partyCascade(1, targetDist.value)
                }
            }
        }
    }
    LaunchedEffect(mode) {
        when (mode) {
            VaadApi.MODE_GATA -> if (gDistricts.isEmpty()) loadGataDistricts()
            VaadApi.MODE_PARTY -> if (pMandals.isEmpty()) loadPartyMandals()
        }
    }


    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("वाद स्थिति देखें", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp)
                .imePadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for ((value, label) in VAAD_MODES) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable {
                        mode = value; result = null; detail = null; error = null; retryAction = null
                    }
                ) {
                    RadioButton(mode == value, {
                        mode = value; result = null; detail = null; error = null; retryAction = null
                    })
                    Text(label, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }

            when (mode) {
                VaadApi.MODE_CASE -> {
                    Text(
                        "कंप्यूटरीकृत वाद संख्या डालें — वाद की स्थिति यहीं दिखेगी।",
                        fontSize = 15.sp
                    )
                    OutlinedTextField(
                        value = caseNo, onValueChange = { caseNo = it },
                        label = { Text("वाद संख्या (Case Number)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            result = null
                            run("वाद खोजा जा रहा है...") {
                                result = caseSession.searchByCaseNo(caseNo)
                            }
                        },
                        enabled = caseNo.isNotBlank() && !loading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("वाद देखें", fontSize = 17.sp) }
                }

                VaadApi.MODE_GATA -> {
                    Text(
                        "जिला, तहसील, परगना, ग्राम चुनकर गाटा संख्या डालें — " +
                            "उस गाटे से जुड़े वाद दिखेंगे।",
                        fontSize = 15.sp
                    )
                    SelectField("जिला (Jila)", gDistrict?.label ?: "जिला चुनें") {
                        if (gDistricts.isNotEmpty()) picker = "gDistrict"
                    }
                    SelectField(
                        "तहसील (Tehsil)",
                        gTehsil?.label ?: when {
                            gDistrict == null -> "तहसील चुनें"
                            loading -> "तहसील सूची लोड हो रही है..."
                            gTehsils.isEmpty() -> "सूची नहीं आई — फिर कोशिश करें"
                            else -> "तहसील चुनें"
                        },
                        enabled = gDistrict != null
                    ) {
                        if (gTehsils.isNotEmpty()) picker = "gTehsil"
                        else if (!loading) gDistrict?.let { gataPick(0, it) }
                    }
                    SelectField(
                        "परगना (Pargana)",
                        gPargana?.label ?: when {
                            gTehsil == null -> "परगना चुनें"
                            loading -> "परगना सूची लोड हो रही है..."
                            gParganas.isEmpty() -> "सूची नहीं आई — फिर कोशिश करें"
                            else -> "परगना चुनें"
                        },
                        enabled = gTehsil != null
                    ) {
                        if (gParganas.isNotEmpty()) picker = "gPargana"
                        else if (!loading) gTehsil?.let { gataPick(1, it) }
                    }
                    SelectField(
                        "ग्राम (Gram)",
                        gVillage?.label ?: when {
                            gPargana == null -> "ग्राम चुनें"
                            loading -> "ग्राम सूची लोड हो रही है..."
                            gVillages.isEmpty() -> "सूची नहीं आई — फिर कोशिश करें"
                            else -> "ग्राम चुनें"
                        },
                        enabled = gPargana != null
                    ) {
                        if (gVillages.isNotEmpty()) picker = "gVillage"
                        else if (!loading) gPargana?.let { gataPick(2, it) }
                    }
                    OutlinedTextField(
                        value = gataNo, onValueChange = { gataNo = it },
                        label = { Text("गाटा संख्या") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            result = null
                            run("वाद खोजा जा रहा है...") {
                                result = gataSession.searchByGata(gataNo)
                            }
                        },
                        enabled = gVillage != null && gataNo.isNotBlank() && !loading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("वाद खोजें", fontSize = 17.sp) }
                }

                else -> { // MODE_PARTY
                    Text(
                        "स्तर के अनुसार मण्डल/जनपद/तहसील और न्यायालय चुनकर वादी/प्रतिवादी का नाम डालें।",
                        fontSize = 15.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (level in VaadApi.PARTY_LEVELS) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable {
                                    if (pLevel != level.value && !loading) {
                                        pLevel = level.value
                                        pMandal = null; pDistrict = null
                                        pTehsil = null; pCourt = null
                                        pDistricts = emptyList()
                                        pTehsils = emptyList(); pCourts = emptyList()
                                        run("मण्डल सूची लोड हो रही है...", retry = { loadPartyMandals(level.value, autoSelectDefault = false) }) {
                                            pMandals = partySession.partyLevelChange(level.value)
                                        }
                                    }
                                }
                            ) {
                                RadioButton(pLevel == level.value, null)
                                Text(level.label, fontSize = 15.sp)
                            }
                        }
                    }
                    SelectField("मण्डल", pMandal?.label ?: "मण्डल चुनें") {
                        if (pMandals.isNotEmpty()) picker = "pMandal"
                    }
                    if (pLevel != "1") {
                        SelectField(
                            "जनपद (जिला)",
                            pDistrict?.label ?: when {
                                pMandal == null -> "जनपद चुनें"
                                loading -> "जनपद सूची लोड हो रही है..."
                                pDistricts.isEmpty() -> "सूची नहीं आई — फिर कोशिश करें"
                                else -> "जनपद चुनें"
                            },
                            enabled = pMandal != null
                        ) {
                            if (pDistricts.isNotEmpty()) picker = "pDistrict"
                            else if (!loading) pMandal?.let { partyPick(0, it) }
                        }
                    }
                    if (pLevel == "3") {
                        SelectField(
                            "तहसील",
                            pTehsil?.label ?: when {
                                pDistrict == null -> "तहसील चुनें"
                                loading -> "तहसील सूची लोड हो रही है..."
                                pTehsils.isEmpty() -> "सूची नहीं आई — फिर कोशिश करें"
                                else -> "तहसील चुनें"
                            },
                            enabled = pDistrict != null
                        ) {
                            if (pTehsils.isNotEmpty()) picker = "pTehsil"
                            else if (!loading) pDistrict?.let { partyPick(1, it) }
                        }
                        SelectField(
                            "न्यायालय",
                            pCourt?.label ?: when {
                                pTehsil == null -> "न्यायालय चुनें"
                                loading -> "न्यायालय सूची लोड हो रही है..."
                                pCourts.isEmpty() -> "सूची नहीं आई — फिर कोशिश करें"
                                else -> "न्यायालय चुनें"
                            },
                            enabled = pTehsil != null
                        ) {
                            if (pCourts.isNotEmpty()) picker = "pCourt"
                            else if (!loading) pTehsil?.let { partyPick(2, it) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { petType = "P" }
                        ) {
                            RadioButton(petType == "P", { petType = "P" })
                            Text("वादी", fontSize = 16.sp)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { petType = "R" }
                        ) {
                            RadioButton(petType == "R", { petType = "R" })
                            Text("प्रतिवादी", fontSize = 16.sp)
                        }
                    }
                    SelectField("वाद वर्ष", pYear.label) {
                        if (pYears.isNotEmpty()) picker = "pYear"
                    }
                    OutlinedTextField(
                        value = partyName, onValueChange = { partyName = it },
                        label = { Text("नाम दर्ज करें (हिंदी)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val partyReady = when (pLevel) {
                        "1" -> pMandal != null
                        "2" -> pDistrict != null
                        else -> pTehsil != null && (pCourts.isEmpty() || pCourt != null)
                    }
                    Button(
                        onClick = {
                            result = null
                            run("वाद खोजा जा रहा है...") {
                                result = partySession.searchByParty(
                                    petType, pYear.value, partyName
                                )
                            }
                        },
                        enabled = partyReady && partyName.isNotBlank() && !loading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("वाद खोजें", fontSize = 17.sp) }
                }
            }

            if (loading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator()
                    Text(loadingText, fontSize = 15.sp)
                }
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp)
                retryAction?.let { retry ->
                    Button(
                        onClick = { retry() },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("फिर कोशिश करें", fontSize = 17.sp) }
                }
            }

            result?.let { res ->
                res.totalText?.let {
                    Text(it, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                if (res.rows.isEmpty()) {
                    res.message?.let { msg ->
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text(msg, Modifier.padding(14.dp), fontSize = 16.sp)
                        }
                    }
                } else {
                    Text(
                        "परिणाम (कुल: ${res.rows.size})",
                        fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                    for (row in res.rows.take(100)) {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                row.cells.forEachIndexed { index, cell ->
                                    if (cell.isNotBlank()) {
                                        val label = res.headers.getOrNull(index)
                                        Text(
                                            if (!label.isNullOrBlank()) "$label: $cell" else cell,
                                            fontSize = 15.sp,
                                            fontWeight = if (index == 0) FontWeight.Bold
                                            else FontWeight.Normal
                                        )
                                    }
                                }
                                if (row.detailUrl != null) {
                                    Button(
                                        onClick = {
                                            val session = when (mode) {
                                                VaadApi.MODE_CASE -> caseSession
                                                VaadApi.MODE_GATA -> gataSession
                                                else -> partySession
                                            }
                                            run("वाद विवरण लोड हो रहा है...") {
                                                detail = session.caseDetail(row.detailUrl)
                                            }
                                        },
                                        enabled = !loading,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) { Text("पूरा विवरण देखें", fontSize = 16.sp) }
                                }
                            }
                        }
                    }
                    if (res.rows.size > 100) {
                        Text(
                            "पहले 100 वाद दिखाए गए हैं (कुल ${res.rows.size})।",
                            fontSize = 13.sp
                        )
                    } else {
                        // all rows shown
                    }
                }
            }

            Text(
                "नोट: वाद जानकारी vaad.up.gov.in (RCCMS) पोर्टल से लाइव आती है, " +
                    "केवल जानकारी हेतु। पक्की जानकारी न्यायालय से लें।",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    when (picker) {
        "gDistrict" -> PickerDialog(
            "जिला चुनें", gDistricts, { it.label }, onDismiss = { picker = null }
        ) { picker = null; gataPick(0, it) }
        "gTehsil" -> PickerDialog(
            "तहसील चुनें", gTehsils, { it.label }, onDismiss = { picker = null }
        ) { picker = null; gataPick(1, it) }
        "gPargana" -> PickerDialog(
            "परगना चुनें", gParganas, { it.label }, onDismiss = { picker = null }
        ) { picker = null; gataPick(2, it) }
        "gVillage" -> PickerDialog(
            "ग्राम चुनें", gVillages, { it.label }, onDismiss = { picker = null }
        ) { picker = null; gataPick(3, it) }
        "pMandal" -> PickerDialog(
            "मण्डल चुनें", pMandals, { it.label }, onDismiss = { picker = null }
        ) { picker = null; partyPick(0, it) }
        "pDistrict" -> PickerDialog(
            "जनपद चुनें", pDistricts, { it.label }, onDismiss = { picker = null }
        ) { picker = null; partyPick(1, it) }
        "pTehsil" -> PickerDialog(
            "तहसील चुनें", pTehsils, { it.label }, onDismiss = { picker = null }
        ) { picker = null; partyPick(2, it) }
        "pCourt" -> PickerDialog(
            "न्यायालय चुनें", pCourts, { it.label }, onDismiss = { picker = null }
        ) { picker = null; partyPick(3, it) }
        "pYear" -> PickerDialog(
            "वाद वर्ष चुनें", pYears, { it.label }, onDismiss = { picker = null }
        ) { pYear = it; picker = null }
    }

    detail?.let { d ->
        GlassDialog(
            onDismissRequest = { detail = null },
            title = { Text("वाद विवरण", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            buttons = {
                TextButton(onClick = { detail = null }) { Text("बंद करें") }
            }
        ) {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (d.pairs.size >= 3) {
                    for ((label, value) in d.pairs) {
                        Column {
                            Text(
                                label, fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text(d.text.ifBlank { "विवरण नहीं मिला।" }, fontSize = 15.sp)
                }
            }
        }
    }
}
