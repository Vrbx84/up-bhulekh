package com.upbhulekh.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.upbhulekh.app.data.AppStore
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.KhatauniMonitorWorker
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.Village
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MonitorDashboardScreen(
    onBack: () -> Unit,
    onOpenSearch: (String, District, Tehsil, Village) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var favVillages by remember { mutableStateOf(AppStore.loadFavoriteVillages(context)) }
    var favOwners by remember { mutableStateOf(AppStore.loadFavoriteOwners(context)) }
    var monitored by remember { mutableStateOf(AppStore.loadMonitored(context)) }
    var checking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var alertPrefs by remember { mutableStateOf(KhatauniMonitorWorker.loadPrefs(context)) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val next = alertPrefs.copy(enabled = granted)
        alertPrefs = next
        KhatauniMonitorWorker.saveAndApply(context, next)
        Toast.makeText(
            context,
            if (granted) "बैकग्राउंड बदलाव अलर्ट चालू हो गया।" else "नोटिफिकेशन अनुमति नहीं मिली।",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun updateAlertPrefs(next: com.upbhulekh.app.data.MonitorAlertPrefs) {
        if (next.enabled && !alertPrefs.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                alertPrefs = next.copy(enabled = false)
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        alertPrefs = next
        KhatauniMonitorWorker.saveAndApply(context, next)
    }

    fun reload() {
        favVillages = AppStore.loadFavoriteVillages(context)
        favOwners = AppStore.loadFavoriteOwners(context)
        monitored = AppStore.loadMonitored(context)
    }

    fun checkAll() {
        if (checking || monitored.isEmpty()) return
        val snapshot = monitored
        scope.launch {
            checking = true
            status = "लाइव पोर्टल से बदलाव चेक हो रहे हैं..."
            var changed = 0
            var failed = 0
            val freshById = mutableMapOf<String, com.upbhulekh.app.data.MonitoredKhata>()
            snapshot.forEachIndexed { idx, m ->
                if (idx > 0) kotlinx.coroutines.delay(400)
                val live = runCatching {
                    BhulekhApi.rorDetail(
                        m.district.code, m.tehsil.code, m.village.code,
                        m.khata, m.uniqueCode, forceRefresh = true
                    )
                }.getOrNull()
                if (live == null) {
                    failed++
                } else {
                    val diffs = AppStore.diffMonitored(m, live)
                    if (diffs.isNotEmpty()) changed++
                    freshById[m.id] = m.copy(
                        totalArea = AppStore.totalAreaOf(live),
                        ownerCount = live.owners.size,
                        khasraCount = live.khasraDetails.size,
                        chargeCount = live.chargeTexts.size,
                        pendingCaseCount = live.pendingCaseTexts.size,
                        remarkCount = live.remarks.size,
                        snapshotSignature = AppStore.signatureOf(live),
                        checkedAtMs = System.currentTimeMillis(),
                        lastChanges = diffs
                    )
                }
            }
            val latest = AppStore.loadMonitored(context)
            val merged = latest.map { current -> freshById[current.id] ?: current }
            AppStore.saveMonitored(context, merged)
            monitored = merged
            checking = false
            status = when {
                failed == snapshot.size -> "सर्वर से संपर्क नहीं हो पाया — कृपया इंटरनेट जांचकर फिर कोशिश करें।"
                changed > 0 && failed > 0 -> "अलर्ट: $changed खाते में बदलाव मिला ($failed खाते चेक नहीं हो सके)।"
                changed > 0 -> "अलर्ट: $changed खाते में बदलाव मिला!"
                failed > 0 -> "जांच पूरी — $failed खाते चेक नहीं हो सके, शेष में कोई बदलाव नहीं।"
                else -> "जांच पूरी — कोई नया बदलाव नहीं मिला।"
            }
        }
    }

    val fmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("पिन व खतौनी मॉनिटर", onBack) }
    ) { padding ->
        GlassPullToRefreshBox(
            isRefreshing = checking,
            onRefresh = {
                reload()
                if (!checking && monitored.isNotEmpty()) checkAll()
            },
            canRefresh = true,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "खतौनी बदलाव मॉनिटर (${monitored.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Button(enabled = !checking && monitored.isNotEmpty(), onClick = { checkAll() }) {
                    Text(if (checking) "जांच..." else "सभी चेक करें", fontSize = 12.sp)
                }
            }

            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("बैकग्राउंड बदलाव अलर्ट", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                            Text(
                                if (alertPrefs.enabled) "चालू • बदलाव मिलने पर सूचना आएगी" else "बंद (डिफ़ॉल्ट)",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = alertPrefs.enabled,
                            onCheckedChange = { on -> updateAlertPrefs(alertPrefs.copy(enabled = on)) }
                        )
                    }
                    if (alertPrefs.enabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !alertPrefs.weekly,
                                onClick = { updateAlertPrefs(alertPrefs.copy(weekly = false)) },
                                label = { Text("रोज़ाना (Daily)") }
                            )
                            FilterChip(
                                selected = alertPrefs.weekly,
                                onClick = { updateAlertPrefs(alertPrefs.copy(weekly = true)) },
                                label = { Text("साप्ताहिक (Weekly)") }
                            )
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Wi-Fi केवल", fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Switch(
                                checked = alertPrefs.wifiOnly,
                                onCheckedChange = { wifi -> updateAlertPrefs(alertPrefs.copy(wifiOnly = wifi)) }
                            )
                        }
                    }
                }
            }
            if (checking) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(status ?: "जांच जारी...", fontSize = 13.sp)
                }
            } else if (status != null) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(status!!, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }

            if (monitored.isEmpty()) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        "अभी कोई खाता मॉनिटर में नहीं है।",
                        Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                monitored.forEach { m ->
                    val hasDiff = m.lastChanges.isNotEmpty()
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "खाता ${m.khata} • ${m.village.hindi}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onOpenSearch(m.khata, m.district, m.tehsil, m.village) }) {
                                    Text("खोलें", fontSize = 12.sp)
                                }
                                TextButton(onClick = { AppStore.removeMonitored(context, m.id); reload() }) {
                                    Text("हटाएं", fontSize = 12.sp)
                                }
                            }
                            Text(
                                "${m.ownerLabel} • %.6f हे. • %s".format(m.totalArea, fmt.format(Date(m.checkedAtMs))),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (hasDiff) {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x28FFB74D))
                                        .border(1.dp, Color(0x88FFB74D), RoundedCornerShape(10.dp))
                                        .padding(8.dp)
                                ) {
                                    m.lastChanges.forEach { c ->
                                        Text("• $c", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text("पिन किए गए ग्राम (${favVillages.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
            if (favVillages.isEmpty()) {
                Text("कोई ग्राम पिन नहीं है।", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    favVillages.forEach { fv ->
                        InputChip(
                            selected = true,
                            onClick = { onOpenSearch("", fv.district, fv.tehsil, fv.village) },
                            label = { Text("${fv.village.hindi} (${fv.tehsil.hindi})") }
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text("पिन किए गए खातेदार (${favOwners.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
            if (favOwners.isEmpty()) {
                Text("कोई खातेदार पिन नहीं है।", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                favOwners.forEach { fo ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        onClick = { onOpenSearch(fo.name, fo.district, fo.tehsil, fo.village) }
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(fo.name, fontWeight = FontWeight.Bold)
                            Text(
                                "${if (fo.father.isNotBlank()) "पिता/पति: ${fo.father} • " else ""}${fo.village.hindi}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        }
    }
}
