package com.upbhulekh.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.AreaConverter
import com.upbhulekh.app.ui.theme.GlassCard

private fun fmtArea(v: Double): String =
    String.format(java.util.Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')

@Composable
internal fun ToolsScreen(onBack: () -> Unit) {
    var hectare by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val value = AreaConverter.parseHectare(hectare)
    val converted = value?.let { AreaConverter.convert(it) }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("क्षेत्रफल कैलकुलेटर / यूनिट कनवर्टर", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = hectare, onValueChange = { hectare = it },
                label = { Text("क्षेत्रफल हेक्टेयर में दर्ज करें") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            if (converted != null) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${fmtArea(converted.hectares)} हेक्टेयर =", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${fmtArea(converted.sqMeters)} वर्ग मीटर", fontSize = 16.sp)
                        Text("${fmtArea(converted.acres)} एकड़", fontSize = 16.sp)
                        Text("लगभग ${fmtArea(converted.bigha)} बीघा (UP, क्षेत्र अनुसार बदल सकता है)", fontSize = 16.sp)
                        Text("${fmtArea(converted.sqFeet)} वर्ग फुट", fontSize = 16.sp)
                    }
                }
            }
            Text(
                "नोट: बीघा का मान जिले/क्षेत्र के अनुसार अलग होता है।",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
