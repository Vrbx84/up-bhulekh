package com.upbhulekh.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.District
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * आय/जाति/निवास status: eDistrict portal requires a human captcha, so the
 * status itself cannot be fetched natively. The user types the SRN /
 * application number here and we open the portal status page with it
 * pre-filled — only the captcha remains for the user to type there.
 */
@Composable
fun EdistrictStatusScreen(onBack: () -> Unit, onOpenWeb: (String, String) -> Unit) {
    var srn by remember { mutableStateOf("") }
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
                "अपना आवेदन संख्या / SRN डालें। पोर्टल पर सिर्फ कैप्चा भरना बाकी रहेगा।",
                fontSize = 16.sp
            )
            OutlinedTextField(
                value = srn, onValueChange = { srn = it },
                label = { Text("आवेदन संख्या / SRN") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val encoded = URLEncoder.encode(srn.trim(), "UTF-8")
                    onOpenWeb(
                        "आवेदन स्थिति",
                        "https://edistrict.up.gov.in/edistrict/showStatushome.aspx?application_no=$encoded"
                    )
                },
                enabled = srn.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) { Text("स्थिति देखें", fontSize = 17.sp) }
            OutlinedButton(
                onClick = { onOpenWeb("ई-डिस्ट्रिक्ट", "https://edistrict.up.gov.in/") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("ई-डिस्ट्रिक्ट पोर्टल खोलें") }
            Text(
                "नोट: स्थिति देखने के लिए पोर्टल कैप्चा मांगता है, इसलिए यह जानकारी " +
                    "app के अंदर सीधे नहीं आ सकती।",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** District NIC website slug, e.g. Pratapgarh -> pratapgarh.nic.in */
private fun districtNicSlug(district: District): String = when (district.english) {
    "Mahrajganj" -> "maharajganj"
    "Gautam Buddha Nagar" -> "gbnagar"
    else -> district.english.lowercase().filter { it in 'a'..'z' }
}

/**
 * राजस्व अधिकारी संपर्क: there is no single statewide directory; each
 * district NIC website publishes its own contact directory (DM, ADM,
 * SDM, Tehsildar with official numbers). Pick a district here and the
 * directory opens in-app. State-level help contacts are shown natively.
 */
@Composable
fun OfficerContactsScreen(onBack: () -> Unit, onOpenWeb: (String, String) -> Unit) {
    val context = LocalContext.current
    var district by remember { mutableStateOf<District?>(null) }
    var showPicker by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("राजस्व अधिकारी संपर्क सूची", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "जिला चुनें — उस जिले के अधिकारियों (DM, ADM, SDM, तहसीलदार) " +
                    "की संपर्क सूची खुलेगी।",
                fontSize = 16.sp
            )
            SelectField("जिला (Jila)", district?.hindi ?: "जिला चुनें") { showPicker = true }
            Button(
                onClick = {
                    val d = district ?: return@Button
                    onOpenWeb(
                        "अधिकारी संपर्क - ${d.hindi}",
                        "https://${districtNicSlug(d)}.nic.in/contact-directory/"
                    )
                },
                enabled = district != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) { Text("संपर्क सूची खोलें", fontSize = 17.sp) }

            Spacer(Modifier.height(8.dp))
            Text("राज्य स्तर की सहायता", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("भूलेख कंप्यूटर सेल, राजस्व परिषद, लखनऊ", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("फोन: 0522-2217144", fontSize = 15.sp)
                    OutlinedButton(onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:05222217144"))
                        )
                    }) { Text("फोन करें") }
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("वाद (RCCMS) सहायता", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("ईमेल: rccms-up@gov.in", fontSize = 15.sp)
                    OutlinedButton(onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:rccms-up@gov.in"))
                        )
                    }) { Text("ईमेल भेजें") }
                }
            }
            Text(
                "नोट: अधिकारियों के नंबर तबादले से बदलते रहते हैं, इसलिए सूची " +
                    "जिले की सरकारी वेबसाइट से ही खुलती है।",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showPicker) {
        PickerDialog(
            "जिला चुनें", BhulekhApi.districts,
            { "${it.hindi} (${it.english})" },
            onDismiss = { showPicker = false }
        ) {
            district = it; showPicker = false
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
fun CircleRateScreen(onBack: () -> Unit, onOpenWeb: (String, String, String?) -> Unit) {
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

    // Captcha is fetched after district+SRO are chosen, in a session
    // primed the way the portal primes it (district AJAX call first).
    fun refreshCaptcha() {
        val d = district
        captcha = ""
        captchaImage = null
        session = null
        if (d == null || sro == null) return
        scope.launch {
            try {
                val s = com.upbhulekh.app.data.IgrsApi.circleRateSession()
                captchaImage = s.startCircleRate(d.code)
                session = s
            } catch (e: Exception) {
                error = "कैप्चा नहीं मिला। 'नया कैप्चा' दबाकर फिर कोशिश करें।"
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
            ) { if (sros.isNotEmpty()) picker = "sro" }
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
                    loading = true; error = null; docs = null
                    scope.launch {
                        try {
                            val found = sess.circleRateDocs(d.code, s.code, captcha)
                            docs = found
                            if (found.isNotEmpty()) {
                                cachedAt = null
                                saveRateCache(context, "${d.code}|${s.code}", found)
                            }
                            if (found.isEmpty()) {
                                error = "सूची के PDF लिंक नहीं मिले। नीचे वाले बटन से " +
                                    "पोर्टल पेज खोलकर देखें।"
                            }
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
                            refreshCaptcha()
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
                                                val uri = KhatauniPdf.saveToDownloads(
                                                    context, fileName
                                                ) { out -> out.write(bytes) }
                                                KhatauniPdf.openPdf(context, uri)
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
