package com.upbhulekh.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.AppStore
import com.upbhulekh.app.data.BackupManager
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.MandiApi
import com.upbhulekh.app.data.OfficerDirectoryApi
import com.upbhulekh.app.data.OnDemandCache
import com.upbhulekh.app.data.OnDemandCacheCore
import com.upbhulekh.app.data.UpdateInfo
import com.upbhulekh.app.ui.theme.AppThemePreset
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.LocalGlassPalette
import com.upbhulekh.app.ui.theme.loadSavedTheme
import kotlinx.coroutines.launch

private const val SUPPORT_UPI_ID = "firoz.fa505-2@okhdfcbank"
private const val SUPPORT_PAYEE_NAME = "UP Info Hub"

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentTheme: AppThemePreset,
    onSelectTheme: (AppThemePreset) -> Unit,
    onBack: () -> Unit
) {
    val g = LocalGlassPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var selectedAmount by remember { mutableStateOf<String?>("51") }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var checking by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var cacheStats by remember { mutableStateOf(OnDemandCache.stats(context)) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var cacheStatus by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val json = BackupManager.exportFromDevice(context)
            val out = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("फ़ाइल खोलने में समस्या आई।")
            out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            backupStatus = "बैकअप JSON सफलतापूर्वक सेव हो गया।"
        } catch (_: Exception) {
            backupStatus = "बैकअप सेव नहीं हो सका।"
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val maxBytes = 5 * 1024 * 1024
            val raw = context.contentResolver.openInputStream(uri)?.use { inp ->
                val bos = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = inp.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) throw IllegalStateException("बैकअप फ़ाइल बहुत बड़ी है (अधिकतम 5 MB)।")
                    bos.write(buf, 0, n)
                }
                bos.toString("UTF-8")
            } ?: throw IllegalStateException("फ़ाइल पढ़ी नहीं जा सकी।")
            val summary = BackupManager.importToDevice(context, raw)
            if (summary.themeRestored) {
                onSelectTheme(loadSavedTheme(context))
            }
            backupStatus = "${summary.favVillagesCount} पिन ग्राम, ${summary.monitoredCount} मॉनिटर खाते रीस्टोर हुए।"
            Toast.makeText(context, backupStatus, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            backupStatus = "रीस्टोर विफल: ${e.message ?: "अमान्य बैकअप फ़ाइल।"}"
        }
    }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("सेटिंग / थीम", onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "लिक्विड ग्लास थीम चुनें",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "नीचे किसी भी थीम पर टैप करें — पूरे ऐप और पॉप-अप का ग्लास लुक तुरंत बदल जाएगा और सेव रहेगा।",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(2.dp))

            for (preset in AppThemePreset.entries) {
                val selected = preset == currentTheme
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (selected) {
                                Modifier.border(
                                    width = 1.8.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(20.dp)
                                )
                            } else Modifier
                        ),
                    shape = RoundedCornerShape(20.dp),
                    onClick = { onSelectTheme(preset) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Color orb preview swatch
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(preset.previewStart, preset.previewEnd)
                                    )
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    shape = CircleShape
                                )
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                preset.titleHi,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                preset.subtitleHi,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else if (g.isDark) Color(0x22FFFFFF) else Color(0x22000000)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Text(
                                    "✓",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "लोकल डेटा बैकअप व रीस्टोर (.json)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "पिन ग्राम/खातेदार, मॉनिटर खाते, पिछला रिकॉर्ड व थीम सुरक्षित सेव या रीस्टोर करें (JWT/API Key इसमें शामिल नहीं होते)।",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { exportLauncher.launch("up-info-hub-backup.json") }) {
                            Text("डेटा बैकअप", fontSize = 12.5.sp)
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }
                        ) {
                            Text("बैकअप रीस्टोर", fontSize = 12.5.sp)
                        }
                    }
                    backupStatus?.let {
                        Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "कैश प्रबंधन (Smart Cache)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "सहेजा गया कैश: ${OnDemandCacheCore.formatSizeHi(cacheStats.totalBytes)} • ${cacheStats.itemCount} आइटम",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "केवल वही लाइव डेटा सेव होता है जिसे आपने देखा है (अधिकतम 50 MB LRU)। कैश साफ़ करने पर सेव PDF, पिन ग्राम, मॉनिटर खाते, थीम व GPS फ़ोटो सुरक्षित रहते हैं।",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showClearCacheDialog = true },
                            enabled = cacheStats.itemCount > 0 || cacheStats.totalBytes > 0L
                        ) {
                            Text("कैश साफ़ करें", fontSize = 12.5.sp)
                        }
                        TextButton(onClick = {
                            cacheStats = OnDemandCache.stats(context)
                        }) {
                            Text("↻ जांचें", fontSize = 12.5.sp)
                        }
                    }
                    cacheStatus?.let {
                        Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "सपोर्ट / दान करें (UPI)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "अगर UP Info Hub आपके काम आता है, तो स्वैच्छिक रूप से UPI (GPay / PhonePe / Paytm) द्वारा सपोर्ट कर सकते हैं।",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "UPI ID: $SUPPORT_UPI_ID",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("21" to "₹21", "51" to "₹51", "101" to "₹101", null to "अन्य").forEach { (amt, label) ->
                            FilterChip(
                                selected = selectedAmount == amt,
                                onClick = { selectedAmount = amt },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(onClick = {
                            val builder = Uri.Builder()
                                .scheme("upi")
                                .authority("pay")
                                .appendQueryParameter("pa", SUPPORT_UPI_ID)
                                .appendQueryParameter("pn", SUPPORT_PAYEE_NAME)
                                .appendQueryParameter("cu", "INR")
                                .appendQueryParameter("tn", "Support UP Info Hub")
                            selectedAmount?.let { builder.appendQueryParameter("am", "$it.00") }
                            safeStartActivity(
                                context,
                                Intent(Intent.ACTION_VIEW, builder.build()),
                                "कोई UPI ऐप (GPay/PhonePe/Paytm) नहीं मिला।"
                            )
                        }) {
                            Text("UPI ऐप से सपोर्ट करें", fontSize = 12.5.sp)
                        }
                        OutlinedButton(onClick = {
                            clipboard.setText(AnnotatedString(SUPPORT_UPI_ID))
                            Toast.makeText(context, "UPI ID कॉपी हो गई!", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("UPI ID कॉपी करें", fontSize = 12.5.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "ओपन-सोर्स लाइसेंस व डेटा श्रेय",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text("• Noto Sans Devanagari — SIL Open Font License 1.1 (OFL)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("• Bank IFSC API — RBI / NPCI via ifsc.razorpay.com (MIT License)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("• UP District Map — DataMeet Maps (CC BY 2.5 India)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("• Postal PIN API — India Post / api.postalpincode.in", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("• Document Scanner & Devanagari OCR — Google ML Kit", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("• Lottie Compose — Airbnb (Apache License 2.0)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(6.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "ऐप जानकारी",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "UP Info Hub (Unofficial Guide) • वर्ज़न ${AppStore.currentVersionName(context)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "डेटा स्रोत: upbhulekh.gov.in • igrsup.gov.in • vaad.up.gov.in • data.gov.in",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        enabled = !checking,
                        onClick = {
                            scope.launch {
                                checking = true
                                updateStatus = "अपडेट जांच रहे हैं..."
                                val info = AppStore.checkForAppUpdate()
                                val currentCode = AppStore.currentVersionCode(context)
                                checking = false
                                updateInfo = info
                                updateStatus = when {
                                    info == null -> "अपडेट चेक नहीं हो सका।"
                                    currentCode > 0 && info.buildNumber > currentCode -> "नया अपडेट उपलब्ध: ${info.tagName}"
                                    else -> "आप नवीनतम वर्ज़न पर हैं।"
                                }
                            }
                        }
                    ) { Text(if (checking) "जांच..." else "अपडेट चेक करें") }
                    updateStatus?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary) }
                    val latest = updateInfo
                    val currentCode = AppStore.currentVersionCode(context)
                    if (latest != null && currentCode > 0 && latest.buildNumber > currentCode) {
                        TextButton(onClick = {
                            val url = latest.apkDownloadUrl?.takeIf { it.isNotBlank() } ?: latest.releaseUrl
                            safeOpenUrl(context, url)
                        }) { Text("APK डाउनलोड करें (${latest.tagName})") }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            title = { Text("कैश साफ़ करें?") },
            text = {
                Text("यह केवल अस्थायी ऑनलाइन कैश (API, मंडी, अधिकारी, सर्कल रेट, रजिस्ट्री कैश) हटाएगा। आपके सेव PDF, पिन ग्राम/खातेदार, मॉनिटर खाते, थीम और GPS फ़ोटो बिल्कुल सुरक्षित रहेंगे।")
            },
            confirmButton = {
                Button(onClick = {
                    val deleted = OnDemandCache.clear(context)
                    val bhulekhCleared = BhulekhApi.clearCache(context)
                    val mandiCleared = MandiApi.clearCache(context)
                    val officersCleared = OfficerDirectoryApi.clearCache(context)
                    val crPrefs = context.getSharedPreferences("circle_rate_cache", Context.MODE_PRIVATE)
                    val crCount = crPrefs.all.size
                    crPrefs.edit().clear().apply()
                    val regPrefs = context.getSharedPreferences("registry_cache", Context.MODE_PRIVATE)
                    val regCount = regPrefs.all.size
                    regPrefs.edit().clear().apply()
                    val totalDeleted = deleted + bhulekhCleared + mandiCleared + officersCleared + crCount + regCount
                    cacheStats = OnDemandCache.stats(context)
                    showClearCacheDialog = false
                    cacheStatus = "$totalDeleted कैश आइटम साफ़ किए गए।"
                    Toast.makeText(context, cacheStatus, Toast.LENGTH_SHORT).show()
                }) {
                    Text("साफ़ करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }
}
