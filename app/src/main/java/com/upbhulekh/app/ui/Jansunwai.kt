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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.JansunwaiApi
import com.upbhulekh.app.data.JansunwaiResult
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch

/**
 * Native Jansunwai / IGRS Complaint Tracker screen.
 */
@Composable
fun JansunwaiScreen(
    onBack: () -> Unit,
    onOpenWeb: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val session = remember { JansunwaiApi.Session() }

    var complaintCode by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var captchaText by remember { mutableStateOf("") }
    var captchaBytes by remember { mutableStateOf<ByteArray?>(null) }

    var loading by remember { mutableStateOf(false) }
    var loadingText by remember { mutableStateOf("कैप्चा लोड हो रहा है...") }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<JansunwaiResult?>(null) }
    var cachedSavedAtMs by remember { mutableStateOf<Long?>(null) }
    val cachedMatch = remember(complaintCode, mobile, result) {
        JansunwaiApi.loadCachedComplaint(complaintCode, mobile)
    }

    var captchaJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun loadCaptcha(freshSession: Boolean) {
        captchaJob?.cancel()
        captchaJob = scope.launch {
            loading = true
            loadingText = "पोर्टल कैप्चा लोड हो रहा है..."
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
                error = "कैप्चा लोड नहीं हुआ: ${e.message ?: "नेटवर्क त्रुटि"}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadCaptcha(freshSession = true) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("जनसुनवाई / IGRS स्थिति", onBack) }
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
                    OutlinedTextField(
                        value = complaintCode,
                        onValueChange = { complaintCode = it.filter { ch -> ch.isDigit() } },
                        label = { Text("शिकायत संख्या") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it.filter { ch -> ch.isDigit() }.take(10) },
                        label = { Text("मोबाइल नंबर (10 अंक)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    CaptchaField(
                        imageBytes = captchaBytes,
                        value = captchaText,
                        onValueChange = { captchaText = it.take(6) },
                        onRefresh = { loadCaptcha(freshSession = false) }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !loading && captchaBytes != null &&
                                complaintCode.isNotBlank() && mobile.length == 10 && captchaText.trim().length == 6,
                            onClick = {
                                scope.launch {
                                    loading = true
                                    loadingText = "शिकायत स्थिति लोड हो रही है..."
                                    error = null
                                    result = null
                                    cachedSavedAtMs = null
                                    try {
                                        result = session.trackComplaint(
                                            complaintCode = complaintCode,
                                            mobile = mobile,
                                            captcha = captchaText
                                        )
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        error = e.message ?: "डेटा लोड नहीं हुआ।"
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
                            Text("स्थिति देखें", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = {
                            onOpenWeb("जनसुनवाई / IGRS", JansunwaiApi.TRACKER_URL)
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
                            Text("सेव स्थिति देखें")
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
                            "शिकायत विवरण",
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
            Spacer(Modifier.height(16.dp))
        }
    }
}
