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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.IfscApi
import com.upbhulekh.app.data.IfscInfo
import com.upbhulekh.app.data.OfflineSqliteDb
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch

@Composable
fun IfscScreen(
    initialQuery: String = "",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialQuery) }
    var upOnly by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var sourceLabel by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<IfscInfo>>(emptyList()) }

    fun runOfflineSearch() {
        val q = query.trim()
        if (q.length < 2) {
            error = "कम से कम 2 अक्षर या 11 अंकों का IFSC कोड दर्ज करें।"
            return
        }
        scope.launch {
            loading = true
            searched = true
            error = null
            sourceLabel = if (!OfflineSqliteDb.isIfscUnpacked(context)) {
                "पहली बार ऑफलाइन DB तैयार हो रहा है..."
            } else null
            try {
                val found = OfflineSqliteDb.searchIfsc(context, q, upOnly = upOnly, limit = 60)
                results = found
                sourceLabel = "ऑफ़लाइन SQLite + FTS5 (${found.size} परिणाम)"
            } catch (e: Exception) {
                results = emptyList()
                sourceLabel = null
                error = "ऑफ़लाइन खोज विफल: ${e.message ?: "कृपया 'ताज़ा चेक करें' दबाएं।"}"
            } finally {
                loading = false
            }
        }
    }

    fun runLiveCheck() {
        val clean = query.trim().uppercase()
        if (clean.length != 11 || clean.any { it.isWhitespace() }) {
            error = "ऑनलाइन ताज़ा जांच के लिए सही 11 अंकों का IFSC कोड दर्ज करें।"
            return
        }
        scope.launch {
            loading = true
            searched = true
            error = null
            try {
                val live = IfscApi.lookup(clean)
                results = listOf(live)
                sourceLabel = "लाइव API (ifsc.razorpay.com)"
            } catch (e: Exception) {
                error = e.message ?: "ऑनलाइन जानकारी लोड नहीं हुई।"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) runOfflineSearch()
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("बैंक IFSC / शाखा खोज", onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("IFSC कोड, बैंक, शाखा, शहर या जिला") },
                            placeholder = { Text("जैसे: SBIN0000157 या SBI Pratapgarh") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = upOnly,
                                onClick = { upOnly = true },
                                label = { Text("केवल UP (16,337+)", fontSize = 12.sp) }
                            )
                            FilterChip(
                                selected = !upOnly,
                                onClick = { upOnly = false },
                                label = { Text("संपूर्ण भारत (1.83L+)", fontSize = 12.sp) }
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = query.trim().length >= 2 && !loading,
                                onClick = { runOfflineSearch() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (loading) "खोज जारी..." else "ऑफ़लाइन खोजें", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                enabled = query.trim().length == 11 && !loading,
                                onClick = { runLiveCheck() }
                            ) {
                                Text("ताज़ा चेक करें", fontSize = 12.5.sp)
                            }
                        }
                        Text(
                            "स्रोत: RBI / NPCI via razorpay/ifsc (MIT) • ऑनलाइन रिफ्रेश: ifsc.razorpay.com",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (loading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            sourceLabel ?: "IFSC विवरण लोड हो रहा है...",
                            fontSize = 13.sp
                        )
                    }
                }
            }

            if (!loading && sourceLabel != null && error == null) {
                item {
                    Text(
                        sourceLabel!!,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            error?.let { msg ->
                item { Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            }

            if (searched && !loading && error == null && results.isEmpty()) {
                item {
                    Text(
                        "कोई शाखा परिणाम नहीं मिला। 'संपूर्ण भारत' चुनकर देखें या 11 अंकों का कोड डालकर 'ताज़ा चेक करें' दबाएं।",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }

            items(results, key = { it.ifsc }) { info ->
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            info.bank,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text("शाखा: ${info.branch}", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                        Text("IFSC: ${info.ifsc}", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        if (info.micr.isNotBlank()) Text("MICR: ${info.micr}", fontSize = 13.sp)
                        if (info.address.isNotBlank()) Text("पता: ${info.address}", fontSize = 13.sp)
                        Text(
                            listOf(info.city, info.district, info.state).filter { it.isNotBlank() }.distinct().joinToString(", "),
                            fontSize = 13.sp
                        )
                        if (info.contact.isNotBlank()) Text("संपर्क: ${info.contact}", fontSize = 13.sp)
                        val modes = buildList {
                            if (info.upi) add("UPI ✓")
                            if (info.imps) add("IMPS ✓")
                            if (info.neft) add("NEFT ✓")
                            if (info.rtgs) add("RTGS ✓")
                        }.joinToString("  •  ")
                        if (modes.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                modes,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}
