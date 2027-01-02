package com.upbhulekh.app.ui

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.EdistrictStatusHelper
import com.upbhulekh.app.data.HindiMatcher
import com.upbhulekh.app.data.OfficerDirectoryApi
import com.upbhulekh.app.data.OfficerDirectoryResult
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * आय/जाति/निवास status helper screen.
 * Distinguishes SRN (Application Status) from Certificate Number (Verification),
 * shows the 8 standard Hindi application stages, Janhit Guarantee Act 2011 SLA,
 * helpline 0522-2304706, and opens the official status page in WebScreen.
 * (Live OkHttp scraping stays deferred because edistrict.up.gov.in timed out
 * during probe; never fabricate undocumented form endpoints.)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EdistrictStatusScreen(onBack: () -> Unit, onOpenWeb: (String, String) -> Unit) {
    val context = LocalContext.current
    var srn by remember { mutableStateOf("") }
    var recentSrns by remember { mutableStateOf(EdistrictStatusHelper.recentSrns()) }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("आय/जाति/निवास (Status)", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "आवेदन संख्या / SRN (Service Request Number) डालें — यह प्रमाण-पत्र संख्या (Certificate Verification) से अलग होता है।",
                fontSize = 14.5.sp
            )
            OutlinedTextField(
                value = srn, onValueChange = { srn = it },
                label = { Text("आवेदन संख्या / SRN") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (recentSrns.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "हाल में देखे गए SRN:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        recentSrns.forEach { recent ->
                            SuggestionChip(
                                onClick = { srn = recent },
                                label = { Text(recent, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }
            Button(
                onClick = {
                    val clean = EdistrictStatusHelper.normalizeSrn(srn)
                    EdistrictStatusHelper.recordViewedSrn(clean)
                    recentSrns = EdistrictStatusHelper.recentSrns()
                    val encoded = URLEncoder.encode(clean, "UTF-8")
                    onOpenWeb(
                        "आवेदन स्थिति",
                        "${EdistrictStatusHelper.STATUS_PAGE_URL}?application_no=$encoded"
                    )
                },
                enabled = srn.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) { Text("स्थिति देखें (पोर्टल पर)", fontSize = 16.sp) }
            OutlinedButton(
                onClick = { onOpenWeb("ई-डिस्ट्रिक्ट", EdistrictStatusHelper.PORTAL_URL) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("ई-डिस्ट्रिक्ट पोर्टल खोलें") }

            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "आवेदन स्थिति के 8 मानक चरण",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    EdistrictStatusHelper.standardStages.forEach { st ->
                        Text(
                            "• ${st.hindiLabel} (${st.englishKey}) — ${st.descriptionHi}",
                            fontSize = 12.5.sp
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        EdistrictStatusHelper.SLA_NOTE_HI,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("UP eDistrict हेल्पलाइन", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    Text("फोन: ${EdistrictStatusHelper.HELPLINE_DISPLAY}", fontSize = 14.sp)
                    OutlinedButton(onClick = {
                        safeDial(context, EdistrictStatusHelper.HELPLINE_NUMBER)
                    }) { Text("हेल्पलाइन पर कॉल करें") }
                }
            }

            Text(
                "नोट: edistrict.up.gov.in का लाइव फॉर्म रिस्पॉन्स जांच के समय अनुपलब्ध रहा, इसलिए स्थिति अभी सुरक्षित रूप से इन-ऐप वेबसाइट पर खुलती है।",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * राजस्व अधिकारी संपर्क — NATIVE S3WaaS WordPress table scraper (`*.nic.in`)
 * with offline SharedPreferences cache, live search filter, 1-tap Call/Email,
 * and WebScreen fallback for districts whose directory uses custom layouts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficerContactsScreen(
    initialDistrict: District? = null,
    onBack: () -> Unit,
    onOpenWeb: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var district by remember { mutableStateOf<District?>(initialDistrict) }
    var showPicker by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<OfficerDirectoryResult?>(null) }
    var filterQuery by remember { mutableStateOf("") }

    fun loadDirectory(d: District) {
        val slug = OfficerDirectoryApi.districtSlug(d)
        val cached = OfficerDirectoryApi.loadCache(context, slug)
        if (cached != null) result = cached
        scope.launch {
            loading = true
            error = null
            try {
                val live = OfficerDirectoryApi.fetchDirectory(d)
                if (live.officers.isNotEmpty()) {
                    result = live
                    OfficerDirectoryApi.saveCache(context, live)
                } else if (cached == null) {
                    result = live
                    error = "इस जिले की तालिका स्वतः नहीं पढ़ी जा सकी — नीचे 'वेबसाइट पर खोलें' दबाएं।"
                }
            } catch (_: Exception) {
                if (cached == null) {
                    error = "संपर्क सूची लोड नहीं हुई। कृपया 'वेबसाइट पर खोलें' दबाएं।"
                }
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(initialDistrict) {
        if (initialDistrict != null) {
            district = initialDistrict
            loadDirectory(initialDistrict)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("राजस्व अधिकारी संपर्क सूची", onBack) }
    ) { padding ->
        GlassPullToRefreshBox(
            isRefreshing = loading,
            onRefresh = { district?.let { loadDirectory(it) } },
            canRefresh = district != null,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
        Column(
            Modifier.fillMaxSize().imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "जिला चुनें — उस जिले के अधिकारियों (DM, ADM, SDM, तहसीलदार) की संपर्क सूची ऐप के अंदर ही खुलेगी।",
                fontSize = 14.5.sp
            )
            SelectField("जिला (Jila)", district?.hindi ?: "जिला चुनें") { showPicker = true }

            val d = district
            if (d != null) {
                val fallbackUrl = result?.sourceUrl?.takeIf { it.isNotBlank() }
                    ?: "https://${OfficerDirectoryApi.districtSlug(d)}.nic.in/contact-directory/"
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !loading,
                        onClick = { loadDirectory(d) },
                        modifier = Modifier.weight(1f)
                    ) { Text(if (loading) "लोड..." else "ताज़ा करें") }
                    OutlinedButton(onClick = {
                        onOpenWeb("अधिकारी संपर्क - ${d.hindi}", fallbackUrl)
                    }) { Text("वेबसाइट") }
                }
            }

            if (loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("जिला NIC पोर्टल से संपर्क सूची लोड हो रही है...", fontSize = 13.sp)
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }

            result?.let { dir ->
                if (dir.officers.isNotEmpty()) {
                    val dateNote = if (dir.fromCache && dir.fetchedAtMs > 0L) {
                        val dt = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(dir.fetchedAtMs))
                        " • ऑफलाइन कैश ($dt)"
                    } else ""
                    Text(
                        "अधिकारी (${dir.officers.size})$dateNote",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (dir.fromCache && dir.fetchedAtMs > 0L) {
                        OfflineCachePill(dir.fetchedAtMs)
                    }
                    OutlinedTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        label = { Text("नाम / पद खोजें") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val filtered = if (filterQuery.isBlank()) dir.officers else dir.officers.filter { o ->
                        HindiMatcher.matches(filterQuery.trim(), "${o.name} ${o.designation} ${o.address}")
                    }
                    filtered.take(100).forEach { o ->
                        GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(o.name, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                                if (o.designation.isNotBlank()) {
                                    Text(o.designation, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.primary)
                                }
                                if (o.address.isNotBlank()) {
                                    Text(o.address, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    o.phones.take(3).forEach { ph ->
                                        OutlinedButton(onClick = { safeDial(context, ph) }) {
                                            Text("कॉल: $ph", fontSize = 11.5.sp)
                                        }
                                    }
                                    if (o.email.isNotBlank()) {
                                        OutlinedButton(onClick = { safeEmail(context, o.email) }) {
                                            Text("ईमेल", fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        Text("कोई अधिकारी नहीं मिला।", fontSize = 13.sp)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text("राज्य स्तर की सहायता", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("भूलेख कंप्यूटर सेल, राजस्व परिषद, लखनऊ", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("फोन: 0522-2217144", fontSize = 15.sp)
                    OutlinedButton(onClick = {
                        safeDial(context, "05222217144")
                    }) { Text("फोन करें") }
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("वाद (RCCMS) सहायता", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("ईमेल: rccms-up@gov.in", fontSize = 15.sp)
                    OutlinedButton(onClick = {
                        safeEmail(context, "rccms-up@gov.in")
                    }) { Text("ईमेल भेजें") }
                }
            }
            Text(
                "नोट: अधिकारियों के नंबर तबादले से बदलते रहते हैं — ताज़ा विवरण के लिए 'ताज़ा करें' या 'वेबसाइट' बटन दबाएं।",
                fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        }
    }

    if (showPicker) {
        PickerDialog(
            "जिला चुनें", BhulekhApi.districts,
            { "${it.hindi} (${it.english})" },
            onDismiss = { showPicker = false }
        ) { picked ->
            district = picked
            showPicker = false
            filterQuery = ""
            result = null
            error = null
            loadDirectory(picked)
        }
    }
}


// Successful circle-rate lists are cached per district|SRO so a repeat
// view needs no captcha; the PDF download itself needs none either.
private fun loadRateCache(
    context: Context, key: String
): Pair<Long, List<com.upbhulekh.app.data.RateDoc>>? {
    return try {
        val raw = context.getSharedPreferences("circle_rate_cache", Context.MODE_PRIVATE)
            .getString(key, null) ?: return null
        val obj = JSONObject(raw)
        val arr = obj.getJSONArray("docs")
        val docs = (0 until arr.length()).map { i ->
            val d = arr.getJSONObject(i)
            com.upbhulekh.app.data.RateDoc(
                label = d.optString("label"),
                districtCode = d.optString("districtCode"),
                sroCode = d.optString("sroCode"),
                fromDate = d.optString("fromDate"),
                toDate = d.optString("toDate"),
                url = d.optString("url")
            )
        }
        if (docs.isEmpty()) null else obj.getLong("time") to docs
    } catch (e: Exception) {
        null
    }
}

private fun saveRateCache(
    context: Context, key: String, docs: List<com.upbhulekh.app.data.RateDoc>
) {
    try {
        val arr = JSONArray()
        for (d in docs) {
            arr.put(
                JSONObject()
                    .put("label", d.label)
                    .put("districtCode", d.districtCode)
                    .put("sroCode", d.sroCode)
                    .put("fromDate", d.fromDate)
                    .put("toDate", d.toDate)
                    .put("url", d.url)
            )
        }
        val obj = JSONObject().put("time", System.currentTimeMillis()).put("docs", arr)
        context.getSharedPreferences("circle_rate_cache", Context.MODE_PRIVATE)
            .edit().putString(key, obj.toString()).apply()
    } catch (e: Exception) {
        // Cache is best-effort only.
    }
}

/**
 * मूल्यांकन सूची (सर्कल रेट): district/SRO picked natively, portal
 * captcha solved in-app, uploaded rate lists shown as अवधि cards;
 * "प्रति देखें" downloads that list's PDF in-app (the portal's
 * प्रति देखें is a hidden-form POST, not a PDF link) and opens it.
 * Successful lists are cached per district|SRO.
 */
@Composable
fun CircleRateScreen(
    onBack: () -> Unit,
    onOpenWeb: (String, String, String?) -> Unit,
    onOpenPdf: ((String, Uri) -> Unit)? = null
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var district by remember { mutableStateOf<District?>(null) }
    var sros by remember { mutableStateOf<List<com.upbhulekh.app.data.SroOffice>>(emptyList()) }
    var sro by remember { mutableStateOf<com.upbhulekh.app.data.SroOffice?>(null) }
    var picker by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var docs by remember { mutableStateOf<List<com.upbhulekh.app.data.RateDoc>?>(null) }
    var cachedAt by remember { mutableStateOf<Long?>(null) }
    var downloading by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    var session by remember { mutableStateOf<com.upbhulekh.app.data.IgrsApi.Session?>(null) }
    var captchaImage by remember { mutableStateOf<ByteArray?>(null) }
    var captcha by remember { mutableStateOf("") }

    var captchaJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // Captcha is fetched after district+SRO are chosen, in a session
    // primed the way the portal primes it (district AJAX call first).
    fun refreshCaptcha(preserveError: Boolean = false) {
        captchaJob?.cancel()
        val d = district
        captcha = ""
        captchaImage = null
        session = null
        if (d == null || sro == null) return
        captchaJob = scope.launch {
            try {
                val s = com.upbhulekh.app.data.IgrsApi.circleRateSession()
                captchaImage = s.startCircleRate(d.code)
                session = s
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!preserveError || error.isNullOrBlank()) {
                    error = "कैप्चा नहीं मिला। 'नया कैप्चा' दबाकर फिर कोशिश करें।"
                }
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("मूल्यांकन सूची (सर्कल रेट)", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("जिला और SRO (उप निबंधक कार्यालय) चुनें।", fontSize = 16.sp)
            SelectField("जिला (Jila)", district?.hindi ?: "जिला चुनें") { picker = "district" }
            SelectField(
                "SRO चुनें", sro?.name ?: "SRO चुनें", enabled = district != null
            ) {
                if (sros.isNotEmpty()) picker = "sro"
                else if (!loading) district?.let { d ->
                    loading = true; error = null
                    scope.launch {
                        try {
                            sros = com.upbhulekh.app.data.IgrsApi.sroList(d.code)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            error = "SRO सूची नहीं मिली। फिर से कोशिश करें।"
                        } finally {
                            loading = false
                        }
                    }
                }
            }
            if (sro == null) {
                Text("पहले जिला और SRO चुनें — फिर कैप्चा आएगा।", fontSize = 15.sp)
            } else {
                CaptchaField(captchaImage, captcha, { captcha = it }) { refreshCaptcha() }
            }
            if (loading) Text("लोड हो रहा है... पोर्टल सर्वर से जुड़ने में कुछ कोशिशें लग सकती हैं।", fontSize = 15.sp)
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp)
            }
            Button(
                onClick = {
                    val d = district; val s = sro; val sess = session
                    if (d == null || s == null || sess == null) return@Button
                    loading = true; error = null
                    scope.launch {
                        try {
                            val found = sess.circleRateDocs(d.code, s.code, captcha)
                            if (found.isNotEmpty()) {
                                docs = found
                                cachedAt = null
                                saveRateCache(context, "${d.code}|${s.code}", found)
                            } else {
                                docs = found
                                error = "सूची के PDF लिंक नहीं मिले। नीचे वाले बटन से " +
                                    "पोर्टल पेज खोलकर देखें।"
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: com.upbhulekh.app.data.CaptchaWrongException) {
                            error = "कैप्चा गलत हो गया। नया कैप्चा डालकर फिर देखें।"
                        } catch (e: com.upbhulekh.app.data.PortalServerException) {
                            error = "कैप्चा सही था, पर पोर्टल सर्वर अभी जवाब " +
                                "नहीं दे रहा है। थोड़ी देर बाद फिर कोशिश करें, " +
                                "या नीचे पोर्टल पेज खोलें।"
                        } catch (e: Exception) {
                            error = "डेटा नहीं मिला। सर्वर धीमा है, फिर से कोशिश करें।"
                        } finally {
                            loading = false
                            refreshCaptcha(preserveError = true)
                        }
                    }
                },
                enabled = district != null && sro != null && captcha.isNotBlank() && !loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) { Text("मूल्यांकन सूची देखें", fontSize = 17.sp) }

            docs?.let { list ->
                if (list.isNotEmpty()) {
                    Text(
                        "मूल्यांकन सूची (कुल: ${list.size}) — सबसे ऊपर वर्तमान सूची है, " +
                            "नीचे पुरानी सूचियाँ भी हैं।",
                        fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                    cachedAt?.let { time ->
                        val whenText = SimpleDateFormat("dd-MM-yyyy", Locale.US)
                            .format(Date(time))
                        Text(
                            "यह $whenText को सेव की गई सूची है। ताज़ा सूची के लिए " +
                                "कैप्चा डालकर फिर देखें।",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    for (doc in list) {
                        val docKey = "${doc.districtCode}|${doc.sroCode}|" +
                            "${doc.fromDate}|${doc.url}"
                        GlassCard(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(doc.label, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                OutlinedButton(
                                    onClick = {
                                        downloading = docKey; error = null
                                        scope.launch {
                                            try {
                                                val (bytes, fileName) =
                                                    com.upbhulekh.app.data.IgrsApi
                                                        .downloadRateDoc(doc)
                                                val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                    KhatauniPdf.saveToDownloads(
                                                        context, fileName
                                                    ) { out -> out.write(bytes) }
                                                }
                                                if (onOpenPdf != null) onOpenPdf(doc.label, uri)
                                                else KhatauniPdf.openPdf(context, uri)
                                            } catch (e: kotlinx.coroutines.CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                error = "PDF डाउनलोड नहीं हो पाया। " +
                                                    "सर्वर धीमा है, फिर से कोशिश करें।"
                                            } finally {
                                                downloading = null
                                            }
                                        }
                                    },
                                    enabled = downloading == null
                                ) {
                                    Text(
                                        if (downloading == docKey) {
                                            "PDF डाउनलोड हो रहा है..."
                                        } else {
                                            "प्रति देखें / PDF खोलें"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val d = district
                    val js = if (d == null) null else """
                        (function(){
                          var sel=document.getElementById('districtCode');
                          if(sel){ sel.value='${d.code}';
                            sel.dispatchEvent(new Event('change',{bubbles:true}));
                            if(typeof getSroList==='function'){
                              getSroList('districtCode','sroOfficeCode','districtCodeMsg');
                            }
                          }
                        })();
                    """.trimIndent()
                    onOpenWeb(
                        "मूल्यांकन सूची (सर्कल रेट)",
                        "https://igrsup.gov.in/igrsup/getUploadedRateList",
                        js
                    )
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("पोर्टल पेज खोलें") }
            Text(
                "नोट: दर सूची SRO कार्यालय के हिसाब से PDF में होती है, " +
                    "IGRSUP पोर्टल से लाइव आती है।",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    when (picker) {
        "district" -> PickerDialog(
            "जिला चुनें", BhulekhApi.districts,
            { "${it.hindi} (${it.english})" },
            onDismiss = { picker = null }
        ) { picked ->
            district = picked; sro = null; sros = emptyList(); picker = null
            docs = null; cachedAt = null
            session = null; captchaImage = null; captcha = ""
            loading = true; error = null
            scope.launch {
                try {
                    sros = com.upbhulekh.app.data.IgrsApi.sroList(picked.code)
                } catch (e: Exception) {
                    error = "SRO सूची नहीं मिली। फिर से कोशिश करें।"
                } finally {
                    loading = false
                }
            }
        }
        "sro" -> PickerDialog(
            "SRO चुनें", sros, { it.name },
            onDismiss = { picker = null }
        ) { picked ->
            sro = picked; picker = null
            val d = district
            val cached = if (d == null) null
                else loadRateCache(context, "${d.code}|${picked.code}")
            docs = cached?.second
            cachedAt = cached?.first
            refreshCaptcha()
        }
    }
}
