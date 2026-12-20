package com.upbhulekh.app.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.CaptchaWrongException
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.IgrsApi
import com.upbhulekh.app.data.IgrsVillage
import com.upbhulekh.app.data.RegistryRow
import com.upbhulekh.app.data.SroOffice
import kotlinx.coroutines.launch
import java.util.Calendar

private val REGISTRY_LABELS = listOf(
    "क्र.", "वर्ष", "पंजी सं.", "पक्षकार का नाम", "पक्षकार का पता",
    "सम्पत्ति का विवरण", "खसरा/गाटा संख्या", "पंजीकरण तिथि", "लेखपत्र का विवरण"
)

/** Captcha image + input row, shared by registry and circle-rate screens. */
@Composable
fun CaptchaField(
    imageBytes: ByteArray?,
    value: String,
    onValueChange: (String) -> Unit,
    onRefresh: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * जमीन की रजिस्ट्री देखें — native screen over the IGRSUP public index
 * search (fehrist). District/SRO/village lists come live from the
 * portal; the user solves the portal captcha in-app.
 */
@Composable
fun RegistryScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var district by remember { mutableStateOf<District?>(null) }
    var sros by remember { mutableStateOf<List<SroOffice>>(emptyList()) }
    var sro by remember { mutableStateOf<SroOffice?>(null) }
    var villages by remember { mutableStateOf<List<IgrsVillage>>(emptyList()) }
    var village by remember { mutableStateOf<IgrsVillage?>(null) }
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    var year by remember { mutableStateOf(currentYear.toString()) }
    var address by remember { mutableStateOf("") }
    var picker by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<RegistryRow>?>(null) }
    var nameFilter by remember { mutableStateOf("") }

    var session by remember { mutableStateOf<IgrsApi.Session?>(null) }
    var captchaImage by remember { mutableStateOf<ByteArray?>(null) }
    var captcha by remember { mutableStateOf("") }

    fun refreshCaptcha() {
        captcha = ""
        captchaImage = null
        scope.launch {
            try {
                val s = IgrsApi.registrySession()
                captchaImage = s.start()
                session = s
            } catch (e: Exception) {
                error = "कैप्चा नहीं मिला। सर्वर धीमा है, 'नया कैप्चा' दबाकर फिर कोशिश करें।"
            }
        }
    }
    LaunchedEffect(Unit) { refreshCaptcha() }

    Scaffold(topBar = { AppBar("जमीन की रजिस्ट्री देखें", onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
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
            CaptchaField(captchaImage, captcha, { captcha = it }) { refreshCaptcha() }
            if (loading) Text("खोज हो रही है...", fontSize = 15.sp)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
            Button(
                onClick = {
                    val d = district; val s = sro; val v = village; val sess = session
                    if (d == null || s == null || v == null || sess == null) return@Button
                    loading = true; error = null; results = null
                    scope.launch {
                        try {
                            results = sess.searchRegistry(
                                districtCode = d.code,
                                sroCode = s.code,
                                villageCode = v.code,
                                address = address.ifBlank { v.name },
                                year = year,
                                captcha = captcha
                            )
                            if (results.isNullOrEmpty()) {
                                error = "इस वर्ष/ग्राम के लिए कोई रजिस्ट्री नहीं मिली। " +
                                    "वर्ष बदलकर या गाटा डालकर फिर देखें।"
                            }
                        } catch (e: CaptchaWrongException) {
                            error = "कैप्चा गलत हो गया। नया कैप्चा डालकर फिर खोजें।"
                        } catch (e: Exception) {
                            error = "डेटा नहीं मिला। सर्वर धीमा है, फिर से कोशिश करें।"
                        } finally {
                            loading = false
                            refreshCaptcha()
                        }
                    }
                },
                enabled = district != null && sro != null && village != null &&
                    captcha.isNotBlank() && !loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) { Text("खोजें", fontSize = 17.sp) }

            results?.let { list ->
                if (list.isNotEmpty()) {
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
                            Card(Modifier.fillMaxWidth()) {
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
            Text(
                "नोट: यह सूची IGRSUP पोर्टल से लाइव आती है (5 दिसंबर 2017 के बाद " +
                    "पंजीकृत विलेख)। पक्की जानकारी के लिए उप निबंधक कार्यालय से " +
                    "प्रमाणित प्रति लें।",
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
        ) { village = it; picker = null }
        "year" -> PickerDialog(
            "वर्ष चुनें",
            (2017..currentYear).reversed().map { it.toString() },
            { it },
            onDismiss = { picker = null }
        ) { year = it; picker = null }
    }
}
