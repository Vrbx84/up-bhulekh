package com.upbhulekh.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.StampDutyCalculator
import com.upbhulekh.app.data.StampDutyCalculator.AreaType
import com.upbhulekh.app.data.StampDutyCalculator.OwnershipType
import com.upbhulekh.app.ui.theme.GlassCard
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StampDutyScreen(
    onBack: () -> Unit,
    onOpenWeb: (String, String) -> Unit
) {
    val context = LocalContext.current
    val tts = rememberHindiTts()

    var byAreaAndRate by remember { mutableStateOf(false) }
    var directValueText by remember { mutableStateOf("") }
    var areaText by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("") }
    var areaType by remember { mutableStateOf(AreaType.RURAL) }
    var ownership by remember { mutableStateOf(OwnershipType.MALE) }

    val propertyValue = remember(byAreaAndRate, directValueText, areaText, rateText) {
        if (!byAreaAndRate) {
            StampDutyCalculator.parsePositiveAmount(directValueText) ?: 0.0
        } else {
            val a = StampDutyCalculator.parsePositiveAmount(areaText) ?: 0.0
            val r = StampDutyCalculator.parsePositiveAmount(rateText) ?: 0.0
            StampDutyCalculator.valueFromAreaAndRate(a, r)
        }
    }

    val result = remember(propertyValue, ownership, areaType) {
        StampDutyCalculator.calculate(propertyValue, ownership, areaType)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("स्टाम्प ड्यूटी कैलकुलेटर (2026)", onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "संपत्ति मूल्य कैसे दर्ज करें?",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !byAreaAndRate,
                            onClick = { byAreaAndRate = false },
                            label = { Text("सीधा मूल्य (₹)", fontSize = 12.5.sp) }
                        )
                        FilterChip(
                            selected = byAreaAndRate,
                            onClick = { byAreaAndRate = true },
                            label = { Text("क्षेत्रफल × सर्कल रेट", fontSize = 12.5.sp) }
                        )
                    }

                    if (!byAreaAndRate) {
                        OutlinedTextField(
                            value = directValueText,
                            onValueChange = { directValueText = it },
                            label = { Text("संपत्ति / बैनामा मूल्य (₹ में)") },
                            placeholder = { Text("जैसे: 1500000") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = areaText,
                                onValueChange = { areaText = it },
                                label = { Text("क्षेत्रफल (वर्ग मीटर)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rateText,
                                onValueChange = { rateText = it },
                                label = { Text("सर्कल रेट (₹/वर्ग मी.)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (propertyValue > 0.0) {
                            Text(
                                "कुल अनुमानित मूल्य: ${StampDutyCalculator.formatInr(propertyValue)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Text("क्षेत्र का प्रकार", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (t in AreaType.entries) {
                            FilterChip(
                                selected = areaType == t,
                                onClick = { areaType = t },
                                label = { Text(t.titleHi, fontSize = 12.5.sp) }
                            )
                        }
                    }
                    Text(areaType.noteHi, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Text("स्वामित्व (क्रेता के नाम)", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (o in OwnershipType.entries) {
                            FilterChip(
                                selected = ownership == o,
                                onClick = { ownership = o },
                                label = { Text(o.titleHi, fontSize = 12.sp) }
                            )
                        }
                    }
                    Text(
                        "लागू दर: ${ownership.rateLabel}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (propertyValue > 0.0) {
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SuccessLottieBadge(size = 38.dp)
                            Text(
                                "अनुमानित शुल्क विवरण (2026)",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        FeeRow("संपत्ति मूल्य", StampDutyCalculator.formatInr(result.propertyValue))
                        FeeRow(
                            "स्टाम्प ड्यूटी (${"%.2f".format(Locale.US, result.effectiveStampRatePct)}%)",
                            StampDutyCalculator.formatInr(result.stampDuty)
                        )
                        FeeRow("पंजीकरण शुल्क (1%)", StampDutyCalculator.formatInr(result.registrationFee))
                        HorizontalDivider()
                        FeeRow(
                            "कुल देय राशि",
                            StampDutyCalculator.formatInr(result.totalPayable),
                            bold = true,
                            highlight = true
                        )
                        if (result.femaleSavings > 0.0) {
                            FeeRow(
                                "पुरुष दर की तुलना में बचत",
                                StampDutyCalculator.formatInr(result.femaleSavings),
                                bold = true
                            )
                        }
                        if (result.rebateCappedAtOneCrore) {
                            Text(
                                "नोट: महिला 1% स्टाम्प छूट केवल पहले ₹1 करोड़ तक ही लागू है (अधिकतम बचत ₹1,00,000)। शेष राशि पर 7% दर लागू।",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SpeakButton(
                                text = StampDutyCalculator.formatShareSummary(result),
                                tts = tts
                            )
                            OutlinedButton(
                                onClick = {
                                    safeShareText(
                                        context,
                                        StampDutyCalculator.formatShareSummary(result),
                                        "स्टाम्प ड्यूटी गणना शेयर करें"
                                    )
                                }
                            ) {
                                Text("WhatsApp / शेयर", fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onOpenWeb("IGRSUP स्टाम्प कैलकुलेटर", StampDutyCalculator.OFFICIAL_CALC_URL)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("IGRSUP पर आधिकारिक जांच करें →", fontWeight = FontWeight.Bold)
            }

            GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Text(
                    "अस्वीकरण (Disclaimer): यह ऑफ़लाइन कैलकुलेटर 2026 की सामान्य UP दरों (पुरुष 7%, महिला 6% ₹1 करोड़ तक, संयुक्त पुरुष+महिला 6.5%, महिला संयुक्त 6% + 1% पंजीकरण शुल्क) पर आधारित अनुमान मात्र है। अंतिम व वास्तविक देय राशि (नगर निकाय शुल्क/अधिभार सहित) हमेशा IGRSUP पोर्टल या उप-निबंधक (SRO) से सत्यापित करें।",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun FeeRow(
    label: String,
    value: String,
    bold: Boolean = false,
    highlight: Boolean = false
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            fontSize = if (highlight) 15.5.sp else 13.5.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
        Text(
            value,
            fontSize = if (highlight) 17.sp else 14.sp,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
