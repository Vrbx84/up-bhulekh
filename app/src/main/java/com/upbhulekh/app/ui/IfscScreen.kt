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
import com.upbhulekh.app.data.IfscApi
import com.upbhulekh.app.data.IfscInfo
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch

@Composable
fun IfscScreen(
    initialQuery: String = "",
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf(initialQuery.uppercase().take(11)) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<IfscInfo?>(null) }

    fun runLookup() {
        val clean = code.trim().uppercase()
        if (clean.length != 11) return
        scope.launch {
            loading = true
            error = null
            result = null
            try {
                result = IfscApi.lookup(clean)
            } catch (e: Exception) {
                error = e.message ?: "जानकारी लोड नहीं हुई।"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(initialQuery) {
        if (initialQuery.trim().length == 11) runLookup()
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("बैंक IFSC / शाखा खोज", onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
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
                        value = code,
                        onValueChange = { if (it.length <= 11) code = it.uppercase() },
                        label = { Text("11 अंकों का IFSC कोड") },
                        placeholder = { Text("जैसे: SBIN0000157") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = code.trim().length == 11 && !loading,
                        onClick = { runLookup() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (loading) "खोज जारी..." else "शाखा विवरण देखें", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "स्रोत: RBI / NPCI via ifsc.razorpay.com (MIT) • ऑनलाइन खोज",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("IFSC विवरण लोड हो रहा है...", fontSize = 13.sp)
                }
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }

            result?.let { info ->
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            info.bank,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text("शाखा: ${info.branch}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("IFSC: ${info.ifsc}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        if (info.micr.isNotBlank()) Text("MICR: ${info.micr}", fontSize = 13.5.sp)
                        if (info.address.isNotBlank()) Text("पता: ${info.address}", fontSize = 13.5.sp)
                        Text(
                            listOf(info.city, info.district, info.state).filter { it.isNotBlank() }.distinct().joinToString(", "),
                            fontSize = 13.5.sp
                        )
                        if (info.contact.isNotBlank()) Text("संपर्क: ${info.contact}", fontSize = 13.5.sp)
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
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
