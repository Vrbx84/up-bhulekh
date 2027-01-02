package com.upbhulekh.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.CaptchaWrongException
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.IgrsApi
import com.upbhulekh.app.data.IgrsVillage
import com.upbhulekh.app.data.PortalServerException
import com.upbhulekh.app.data.RegistryRow
import com.upbhulekh.app.data.SroOffice
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar

private val REGISTRY_LABELS = listOf(
    "क्र.", "वर्ष", "पंजी सं.", "पक्षकार का नाम", "पक्षकार का पता",
    "सम्पत्ति का विवरण", "खसरा/गाटा संख्या", "पंजीकरण तिथि", "लेखपत्र का विवरण"
)

/** Captcha image + input row, shared by registry and circle-rate screens. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CaptchaField(
    imageBytes: ByteArray?,
    value: String,
    onValueChange: (String) -> Unit,
    onRefresh: () -> Unit
) {
    val bringIntoView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.bringIntoViewRequester(bringIntoView),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("नीचे दिख रहा कैप्चा डालें (पोर्टल की सुरक्षा जांच)", fontSize = 15.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            val bitmap = remember(imageBytes) {
                imageBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            }
            if (bitmap != null) {
                Image(
                    bitmap.asImageBitmap(), contentDescription = "कैप्चा",
                    modifier = Modifier.width(160.dp).height(56.dp)
                )
            } else {
                Text("कैप्चा लोड हो रहा है...", fontSize = 15.sp)
            }
            Spacer(Modifier.width(12.dp))
            OutlinedButton(onClick = onRefresh) { Text("नया कैप्चा") }
        }
        OutlinedTextField(
            value = value, onValueChange = onValueChange,
            label = { Text("कैप्चा") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().onFocusEvent { state ->
                // Keyboard khulte hi captcha image + box upar scroll
                // ho jaye, taaki type karte waqt dikhta rahe.
                if (state.isFocused) scope.launch { bringIntoView.bringIntoView() }
            }
        )
    }
}

// Successful registry lists are cached per village+year+address so a
// repeat view needs no captcha (portal gaon-search is often down).
private fun registryCacheKey(d: String, s: String, v: String, y: String, a: String) =
    "$d|$s|$v|$y|$a"

private fun loadRegistryCache(
    context: Context, key: String
): Pair<Long, List<RegistryRow>>? {
    return try {
    val raw = context.getSharedPreferences("registry_cache", Context.MODE_PRIVATE)
        .getString(key, null) ?: return null
    val obj = JSONObject(raw)
    val rowsJson = obj.getJSONArray("rows")
    val rows = (0 until rowsJson.length()).map { i ->
        val cells = rowsJson.getJSONArray(i)
        RegistryRow((0 until cells.length()).map { cells.getString(it) })
    }
    obj.getLong("time") to rows
    } catch (e: Exception) {
        null
    }
}

private fun saveRegistryCache(context: Context, key: String, rows: List<RegistryRow>) {
    try {
        val rowsJson = JSONArray()
        for (row in rows) rowsJson.put(JSONArray(row.cells))
        val obj = JSONObject().put("time", System.currentTimeMillis()).put("rows", rowsJson)
        context.getSharedPreferences("registry_cache", Context.MODE_PRIVATE)
            .edit().putString(key, obj.toString()).apply()
    } catch (e: Exception) {
        // Cache is best-effort only.
    }
}

/**
 * जमीन की रजिस्ट्री देखें — native screen over the IGRSUP public index
 * search (fehrist). District/SRO/village lists come live from the
 * portal; the user solves the portal captcha in-app.
 */
@Composable
fun RegistryScreen(
    initialDistrict: District? = null,
    onBack: () -> Unit,
    onOpenWeb: (String, String, String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var district by remember { mutableStateOf<District?>(initialDistrict) }
    var sros by remember { mutableStateOf<List<SroOffice>>(emptyList()) }
    var sro by remember { mutableStateOf<SroOffice?>(null) }
    var villages by remember { mutableStateOf<List<IgrsVillage>>(emptyList()) }
    var village by remember { mutableStateOf<IgrsVillage?>(null) }
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    var year by remember { mutableStateOf(currentYear.toString()) }
    var address by remember { mutableStateOf("") }
    var picker by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<RegistryRow>?>(null) }
    var cachedAt by remember { mutableStateOf<Long?>(null) }
    var portalDown by remember { mutableStateOf(false) }
    var nameFilter by remember { mutableStateOf("") }

    var session by remember { mutableStateOf<IgrsApi.Session?>(null) }
    var captchaImage by remember { mutableStateOf<ByteArray?>(null) }
    var captcha by remember { mutableStateOf("") }

    LaunchedEffect(initialDistrict) {
        val d = initialDistrict ?: return@LaunchedEffect
        if (sros.isEmpty()) {
            loading = true
            error = null
            try {
                sros = IgrsApi.sroList(d.code)
            } catch (_: Exception) {
                error = "SRO सूची नहीं मिली।"
            } finally {
                loading = false
            }
        }
    }

    // The portal builds its session step by step (district -> SRO ->
    // village) and only then shows a captcha, so fetch the captcha
    // after the village is chosen, with the full session flow.
    fun showCachedIfAny() {
        val d = district; val s = sro; val v = village ?: return
        if (d == null || s == null) return
        val key = registryCacheKey(d.code, s.code, v.code, year, address.ifBlank { v.name })
        loadRegistryCache(context, key)?.let { (time, rows) ->
            if (rows.isNotEmpty()) {
                results = rows
                cachedAt = time
            }
        }
    }

    fun refreshCaptcha(loadCache: Boolean = true, preserveError: Boolean = false) {
        val d = district; val sroSel = sro
        captcha = ""
        captchaImage = null
        session = null
        if (d == null || sroSel == null || village == null) return
        if (loadCache) showCachedIfAny()
        scope.launch {
            try {
                val s = IgrsApi.registrySession()
                captchaImage = s.startRegistry(d.code, sroSel.code, address)
                session = s
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!preserveError || error.isNullOrBlank()) {
                    error = "कैप्चा नहीं मिला। सर्वर धीमा है, 'नया कैप्चा' दबाकर फिर कोशिश करें।"
                }
            }
        }
    }

    fun openWebFallback() {
                    // Fallback: open the portal page in WebView with the
                    // chosen district/SRO/village/year/address pre-filled
                    // step by step (the portal reloads after each choice);
                    // only the captcha remains for the user to type there.
                    val d = district; val s = sro; val v = village
                    // Field ids verified against the live portal page
                    // (districtCode, tehsilCode3, villageCode3 name=
                    // gaonCode1, yearCode, enteredCaptcha, textarea
                    // name=propNEWAddress). Each step checks the
                    // option actually exists after the portal reload;
                    // if a list came back empty (portal race between
                    // its setDistrict AJAX and form submit), redo the
                    // previous step instead of getting stuck.
                    val addrJs = address.ifBlank { v?.name ?: "" }
                        .replace("\\", "\\\\").replace("'", "\\'")
                    val js = if (d == null || s == null || v == null) null else """
                        (function(){
                          var step=sessionStorage.getItem('regStep')||'0';
                          function setVal(id,val){var e=document.getElementById(id);
                            if(e){e.value=val;} return e;}
                          function hasOpt(id,val){var e=document.getElementById(id);
                            if(!e) return false;
                            for(var i=0;i<e.options.length;i++){
                              if(e.options[i].value==val) return true;}
                            return false;}
                          if(step=='0'){
                            var dist=setVal('districtCode','${d.code}');
                            if(dist){sessionStorage.setItem('regStep','1');
                              dist.dispatchEvent(new Event('change',{bubbles:true}));}
                          } else if(step=='1'){
                            if(hasOpt('tehsilCode3','${s.code}')){
                              var teh=setVal('tehsilCode3','${s.code}');
                              sessionStorage.setItem('regStep','2');
                              teh.dispatchEvent(new Event('change',{bubbles:true}));
                            } else {
                              sessionStorage.setItem('regStep','0');
                              var dist2=setVal('districtCode','${d.code}');
                              if(dist2){dist2.dispatchEvent(
                                new Event('change',{bubbles:true}));}
                            }
                          } else {
                            if(hasOpt('villageCode3','${v.code}')){
                              setVal('villageCode3','${v.code}');
                              setVal('yearCode','$year');
                              var addr=document.getElementsByName('propNEWAddress')[0];
                              if(addr){addr.value='$addrJs';}
                              sessionStorage.removeItem('regStep');
                              var cap=document.getElementById('enteredCaptcha');
                              if(cap){cap.scrollIntoView(); cap.focus();}
                            } else {
                              sessionStorage.setItem('regStep','1');
                              var teh2=setVal('tehsilCode3','${s.code}');
                              if(teh2){teh2.dispatchEvent(
                                new Event('change',{bubbles:true}));}
                            }
                          }
                        })();
                    """.trimIndent()
                    onOpenWeb(
                        "जमीन की रजिस्ट्री (वेबसाइट)",
                        "https://igrsup.gov.in/igrsup/fehristNEWOderedGaonList",
                        js
                    )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("जमीन की रजिस्ट्री देखें", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "जिला, SRO और ग्राम चुनें — उस ग्राम की रजिस्ट्री सूची (पंजीकरण " +
                    "अनुक्रमणिका) यहीं दिखेगी।",
                fontSize = 15.sp
            )
            SelectField("जिला (Jila)", district?.hindi ?: "जिला चुनें") { picker = "district" }
            SelectField("SRO चुनें", sro?.name ?: "SRO चुनें", enabled = district != null) {
                if (sros.isNotEmpty()) picker = "sro"
            }
            SelectField("ग्राम चुनें", village?.name ?: "ग्राम चुनें", enabled = sro != null) {
                if (villages.isNotEmpty()) picker = "village"
            }
            SelectField("वर्ष चुनें", year) { picker = "year" }
            OutlinedTextField(
                value = address, onValueChange = { address = it },
                label = { Text("गाटा/पता (खाली छोड़ने पर ग्राम का नाम जाएगा)") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            if (village == null) {
                Text(
                    "पहले जिला, SRO और ग्राम चुनें — फिर कैप्चा आएगा।",
                    fontSize = 15.sp
                )
            } else {
                CaptchaField(captchaImage, captcha, { captcha = it }) { refreshCaptcha() }
            }
            if (loading) Text(
                "खोज हो रही है... पोर्टल के सर्वर से जुड़ने में कुछ कोशिशें " +
                    "लग सकती हैं (कोशिश: $attempt)। कैप्चा एक ही बार डालना है।",
                fontSize = 15.sp
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
            Button(
                onClick = {
                    val d = district; val s = sro; val v = village; val sess = session
                    if (d == null || s == null || v == null || sess == null) return@Button
                    loading = true; error = null; portalDown = false
                    scope.launch {
                        try {
                            results = sess.searchRegistry(
                                districtCode = d.code,
                                sroCode = s.code,
                                villageCode = v.code,
                                address = address.ifBlank { v.name },
                                year = year,
                                captcha = captcha,
                                onAttempt = { attempt = it }
                            )
                            if (results.isNullOrEmpty()) {
                                error = "इस वर्ष/ग्राम के लिए कोई रजिस्ट्री नहीं मिली। " +
                                    "वर्ष बदलकर या गाटा डालकर फिर देखें।"
                            } else {
                                cachedAt = null
                                saveRegistryCache(
                                    context,
                                    registryCacheKey(
                                        d.code, s.code, v.code, year,
                                        address.ifBlank { v.name }
                                    ),
                                    results!!
                                )
                            }
                        } catch (e: CaptchaWrongException) {
                            error = "कैप्चा गलत हो गया। नया कैप्चा डालकर फिर खोजें।"
                        } catch (e: PortalServerException) {
                            portalDown = true
                            error = "कैप्चा सही था — गलती आपकी नहीं है। IGRSUP " +
                                "पोर्टल का ग्राम-खोज वाला सर्वर अभी बंद/खराब है, " +
                                "इसलिए सूची नहीं आ रही। कुछ देर बाद फिर कोशिश " +
                                "करें, या नीचे बड़े बटन से वेबसाइट पर खोलकर खुद " +
                                "देख लें (वहाँ भी यही error आएगा)।"
                        } catch (e: Exception) {
                            error = "डेटा नहीं मिला। सर्वर धीमा है, फिर से कोशिश करें।"
                        } finally {
                            loading = false
                            refreshCaptcha(loadCache = false, preserveError = true)
                        }
                    }
                },
                enabled = district != null && sro != null && village != null &&
                    captcha.isNotBlank() && !loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) { Text("खोजें", fontSize = 17.sp) }

            results?.let { list ->
                if (list.isNotEmpty()) {
                    cachedAt?.let { time ->
                        val date = SimpleDateFormat("d MMM yyyy", Locale("hi", "IN"))
                            .format(Date(time))
                        Text(
                            "यह $date को सेव की गई पुरानी सूची है। ताज़ा सूची " +
                                "के लिए कैप्चा डालकर फिर खोजें।",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "रजिस्ट्री सूची (कुल: ${list.size})",
                        fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = nameFilter, onValueChange = { nameFilter = it },
                        label = { Text("पक्षकार का नाम खोजें...") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val filtered = if (nameFilter.isBlank()) list
                    else list.filter { row ->
                        row.cells.any { it.contains(nameFilter.trim(), ignoreCase = true) }
                    }
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 520.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered) { row ->
                            GlassCard(Modifier.fillMaxWidth()) {
                                Column(
                                    Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    row.cells.forEachIndexed { index, cell ->
                                        if (cell.isNotBlank() && cell != "चयन करे") {
                                            val label = REGISTRY_LABELS.getOrNull(index)
                                            Text(
                                                if (label != null) "$label: $cell" else cell,
                                                fontSize = 15.sp,
                                                fontWeight = if (index == 3) FontWeight.Bold
                                                else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (portalDown) {
                Button(
                    onClick = { openWebFallback() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text("वेबसाइट पर खोलकर देखें", fontSize = 17.sp) }
            } else {
                OutlinedButton(
                    onClick = { openWebFallback() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("वेबसाइट पर खोलकर देखें") }
            }
            Text(
                "नोट: यह सूची IGRSUP पोर्टल से लाइव आती है (5 दिसंबर 2017 के बाद " +
                    "पंजीकृत विलेख)। कैप्चा पोर्टल की सुरक्षा जांच है, इसलिए " +
                    "सरकारी पोर्टल से सूची लेने में कैप्चा डालना पड़ता है। " +
                    "पक्की जानकारी के लिए उप निबंधक कार्यालय से प्रमाणित प्रति लें।",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    when (picker) {
        "district" -> PickerDialog(
            "जिला चुनें", BhulekhApi.districts,
            { "${it.hindi} (${it.english})" },
            onDismiss = { picker = null }
        ) { picked ->
            district = picked; sro = null; village = null
            session = null; captchaImage = null; captcha = ""
            sros = emptyList(); villages = emptyList(); picker = null
            loading = true; error = null
            scope.launch {
                try {
                    sros = IgrsApi.sroList(picked.code)
                } catch (e: Exception) {
                    error = "SRO सूची नहीं मिली। फिर से कोशिश करें।"
                } finally {
                    loading = false
                }
            }
        }
        "sro" -> PickerDialog(
            "SRO चुनें", sros, { it.name }, onDismiss = { picker = null }
        ) { picked ->
            sro = picked; village = null; villages = emptyList(); picker = null
            session = null; captchaImage = null; captcha = ""
            val d = district
            if (d != null) {
                loading = true; error = null
                scope.launch {
                    try {
                        villages = IgrsApi.villageList(d.code, picked.code)
                    } catch (e: Exception) {
                        error = "ग्राम सूची नहीं मिली। फिर से कोशिश करें।"
                    } finally {
                        loading = false
                    }
                }
            }
        }
        "village" -> PickerDialog(
            "ग्राम चुनें", villages, { it.name }, onDismiss = { picker = null }
        ) { village = it; picker = null; refreshCaptcha() }
        "year" -> PickerDialog(
            "वर्ष चुनें",
            (2017..currentYear).reversed().map { it.toString() },
            { it },
            onDismiss = { picker = null }
        ) { year = it; picker = null }
    }
}
