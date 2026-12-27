package com.upbhulekh.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.ui.theme.GlassCard

private data class PoliceHelpline(val number: String, val label: String, val desc: String)
private data class PolicePortalLink(val title: String, val subtitle: String, val url: String)

@Composable
fun UpPoliceScreen(
    onBack: () -> Unit,
    onOpenWeb: (String, String) -> Unit
) {
    val context = LocalContext.current
    val helplines = listOf(
        PoliceHelpline("112", "UP 112 आपातकालीन सेवा", "पुलिस, एम्बुलेंस व फायर सहायता"),
        PoliceHelpline("1090", "वीमेन पावर लाइन", "महिला सुरक्षा व शिकायत"),
        PoliceHelpline("1930", "साइबर क्राइम हेल्पलाइन", "ऑनलाइन ठगी / फ्रॉड रिपोर्ट"),
        PoliceHelpline("1076", "मुख्यमंत्री हेल्पलाइन", "शिकायत व समस्या निस्तारण"),
        PoliceHelpline("181", "महिला हेल्पलाइन", "24x7 महिला सहायता"),
        PoliceHelpline("1098", "चाइल्डलाइन", "बच्चों की सुरक्षा व मदद"),
        PoliceHelpline("108", "एम्बुलेंस सेवा", "आपातकालीन चिकित्सा सेवा")
    )
    val portals = listOf(
        PolicePortalLink("UP Police आधिकारिक पोर्टल", "uppolice.gov.in मुख्य वेबसाइट", "https://uppolice.gov.in/"),
        PolicePortalLink("e-FIR दर्ज करें", "अज्ञात अपराध की ऑनलाइन FIR (CCTNS)", "https://cctnsup.gov.in/eFIR/login.aspx?cd=MQA3ADAA"),
        PolicePortalLink("FIR देखें (View FIR)", "दर्ज FIR की कॉपी देखें", "https://cctnsup.gov.in/citizenportal/login.aspx?cd=MQA3ADEA"),
        PolicePortalLink("ऑनलाइन शिकायत", "CCTNS शिकायत पंजीकरण", "https://cctnsup.gov.in/citizenportal/login.aspx?cd=MQA3ADUA"),
        PolicePortalLink("चरित्र प्रमाण-पत्र", "Character Verification", "https://cctnsup.gov.in/citizenportal/login.aspx?cd=NAA0ADEANgA%3D"),
        PolicePortalLink("किरायेदार / PG सत्यापन", "Tenant / PG Verification", "https://cctnsup.gov.in/citizenportal/login.aspx?cd=NAA0ADEANwA%3D"),
        PolicePortalLink("कर्मचारी सत्यापन", "Employee Verification", "https://cctnsup.gov.in/citizenportal/login.aspx?cd=NAA0ADEAOQA%3D")
    )

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("UP पुलिस जनहित सेवाएं", onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    "आपातकालीन व नागरिक हेल्पलाइन",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(helplines) { h ->
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${h.number} — ${h.label}", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                            Text(h.desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${h.number}")))
                        }) {
                            Text("कॉल")
                        }
                    }
                }
            }
            item {
                Text(
                    "ऑनलाइन जनहित पोर्टल (In-App Web)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(portals) { p ->
                GlassCard(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    onClick = { onOpenWeb(p.title, p.url) }
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(p.title, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                            Text(p.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { onOpenWeb(p.title, p.url) }) {
                            Text("खोलें")
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}
