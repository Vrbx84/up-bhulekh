package com.upbhulekh.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.EcourtsApi
import com.upbhulekh.app.data.EcourtsCaptchaException
import com.upbhulekh.app.data.EcourtsCaseResult
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch

/**
 * Hybrid eCourts District Court CNR Status screen.
 * Uses verified rotating `app_token` + `SERVICES_SESSID` cookie jar + Securimage captcha
 * with 1-tap fallback to the official portal inside [WebScreen].
 */
@Composable
fun EcourtsScreen(
    onBack: () -> Unit,
    onOpenWeb: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val session = remember { EcourtsApi.Session() }

    var cnr by remember { mutableStateOf("") }
    var captchaText by remember { mutableStateOf("") }
    var captchaBytes by remember { mutableStateOf<ByteArray?>(null) }

    var loading by remember { mutableStateOf(false) }
    var loadingText by remember { mutableStateOf("कैप्चा लोड हो रहा है...") }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<EcourtsCaseResult?>(null) }
    var cachedSavedAtMs by remember { mutableStateOf<Long?>(null) }
    val cachedMatch = remember(cnr, result) {
        if (cnr.length == 16) EcourtsApi.loadCachedByCnr(cnr) else null
    }

    var captchaJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun loadCaptcha(freshSession: Boolean) {
        captchaJob?.cancel()
        captchaJob = scope.launch {
            loading = true
            loadingText = "eCourts कैप्चा लोड हो रहा है..."
            error = null
            captchaText = ""
            try {
                captchaBytes = if (freshSession) {
                    session.startAndLoadCaptcha()
                } else {
                    session.refreshCaptcha()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "कैप्चा लोड नहीं हुआ: ${e.message ?: "कृपया वेबसाइट पर खोलें।"}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadCaptcha(freshSession = true) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("eCourts ज़िला न्यायालय (CNR)", onBack) }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "16 अक्षर/अंक का CNR नंबर डालें (स्पेस या डैश अपने-आप हट जाएंगे)।",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = cnr,
                        onValueChange = { cnr = EcourtsApi.normalizeCnr(it).take(16) },
                        label = { Text("16-अंकीय CNR नंबर") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    CaptchaField(
                        imageBytes = captchaBytes,
                        value = captchaText,
                        onValueChange = { captchaText = it.take(8) },
                        onRefresh = { loadCaptcha(freshSession = false) }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !loading && captchaBytes != null && cnr.length == 16 && captchaText.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    loading = true
                                    loadingText = "केस स्थिति लोड हो रही है..."
                                    error = null
                                    result = null
                                    cachedSavedAtMs = null
                                    try {
                                        val (res, freshCap) = session.searchByCnr(cnr, captchaText)
                                        result = res
                                        captchaText = ""
                                        if (freshCap != null) captchaBytes = freshCap
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (e: EcourtsCaptchaException) {
                                        error = e.message
                                        captchaText = ""
                                        runCatching { session.refreshCaptcha() }
                                            .onSuccess { captchaBytes = it }
                                    } catch (e: Exception) {
                                        error = e.message ?: "डेटा लोड नहीं हुआ। कृपया वेबसाइट पर देखें।"
                                        captchaText = ""
                                        runCatching { session.startAndLoadCaptcha() }
                                            .onSuccess { captchaBytes = it }
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("केस स्थिति देखें", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = {
                            onOpenWeb("eCourts ज़िला न्यायालय", EcourtsApi.BASE_URL)
                        }) {
                            Text("वेबसाइट")
                        }
                    }
                    if (cachedMatch != null) {
                        OutlinedButton(
                            onClick = {
                                result = cachedMatch.first
                                cachedSavedAtMs = cachedMatch.second
                                error = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("सेव परिणाम देखें")
                        }
                    }
                }
            }

            if (loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(loadingText, fontSize = 13.sp)
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }

            result?.let { res ->
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (res.notFound) "केस नहीं मिला" else "केस विवरण",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        cachedSavedAtMs?.let { savedAt ->
                            OfflineCachePill(savedAtMs = savedAt)
                        }
                        if (res.pairs.isNotEmpty()) {
                            res.pairs.forEach { (k, v) ->
                                Text("$k: $v", fontSize = 13.sp)
                            }
                        } else {
                            Text(res.fullText.ifBlank { "कोई विवरण नहीं मिला।" }, fontSize = 13.sp)
                        }
                    }
                }
            }

            Text(
                "नोट: पक्षकार नाम / केस संख्या / FIR खोजने के लिए ऊपर 'वेबसाइट' बटन दबाकर आधिकारिक पोर्टल खोलें। " +
                    "डेटा स्रोत: services.ecourts.gov.in",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
