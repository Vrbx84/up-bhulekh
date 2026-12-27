package com.upbhulekh.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.AppStore
import com.upbhulekh.app.data.UpdateInfo
import com.upbhulekh.app.ui.theme.AppThemePreset
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    currentTheme: AppThemePreset,
    onSelectTheme: (AppThemePreset) -> Unit,
    onBack: () -> Unit
) {
    val g = LocalGlassPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var checking by remember { mutableStateOf(false) }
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
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "ऐप जानकारी",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "उत्तर प्रदेश भूलेख (Unofficial App) • वर्ज़न ${AppStore.currentVersionName(context)}",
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
                                    info.buildNumber > currentCode -> "नया अपडेट उपलब्ध: ${info.tagName}"
                                    else -> "आप नवीनतम वर्ज़न पर हैं।"
                                }
                            }
                        }
                    ) { Text(if (checking) "जांच..." else "अपडेट चेक करें") }
                    updateStatus?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary) }
                    val latest = updateInfo
                    if (latest != null && latest.buildNumber > AppStore.currentVersionCode(context)) {
                        TextButton(onClick = {
                            val url = latest.apkDownloadUrl ?: latest.releaseUrl
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }) { Text("APK डाउनलोड करें (${latest.tagName})") }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
