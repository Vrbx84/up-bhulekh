package com.upbhulekh.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.upbhulekh.app.data.ShareSummary
import com.upbhulekh.app.data.WeatherApi
import com.upbhulekh.app.data.WeatherDistrict
import com.upbhulekh.app.data.WeatherResult
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch

@Composable
fun WeatherScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<WeatherDistrict?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<WeatherResult?>(null) }

    fun loadWeather(d: WeatherDistrict) {
        scope.launch {
            loading = true
            error = null
            try {
                result = WeatherApi.fetchForecast(d)
            } catch (e: Exception) {
                error = "मौसम लोड नहीं हुआ: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("किसान मौसम (7-दिन)", onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SelectField(
                            label = "जिला (UP के 75 जिले)",
                            value = selected?.let { "${it.hindi} (${it.english})" } ?: "जिला चुनें"
                        ) { showPicker = true }
                        Button(
                            enabled = selected != null && !loading,
                            onClick = { selected?.let { loadWeather(it) } },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (loading) "लोड हो रहा है..." else "मौसम देखें", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("ताज़ा मौसम लोड हो रहा है...", fontSize = 13.sp)
                    }
                }
            }

            error?.let { msg ->
                item { Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            }

            result?.let { res ->
                item {
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "${res.district.hindi} • अभी का मौसम",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "${res.temp}°C  •  ${WeatherApi.weatherLabelHi(res.code)}",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 24.sp
                            )
                            Text(
                                "महसूस: ${res.feelsLike}°C  •  नमी: ${res.humidity}%  •  हवा: ${res.windKmh} km/h  •  वर्षा: ${res.precipitation} mm",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "स्रोत: Open-Meteo (Asia/Kolkata) • ${res.observedTime}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    safeShareText(
                                        context,
                                        ShareSummary.formatWeather(res),
                                        "मौसम जानकारी शेयर करें"
                                    )
                                }
                            ) {
                                Text("WhatsApp / शेयर करें", fontSize = 12.5.sp)
                            }
                        }
                    }
                }
                item {
                    Text(
                        "अगले 7 दिनों का पूर्वानुमान",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                    )
                }
                items(res.days) { day ->
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(day.date, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    WeatherApi.weatherLabelHi(day.code),
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${day.maxTemp}° / ${day.minTemp}°C",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    "बारिश संभावना: ${day.rainProb}%",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(14.dp)) }
        }
    }

    if (showPicker) {
        PickerDialog(
            title = "जिला चुनें",
            items = WeatherApi.districts,
            label = { "${it.hindi} (${it.english})" },
            onDismiss = { showPicker = false },
            onPick = { picked ->
                selected = picked
                showPicker = false
                loadWeather(picked)
            }
        )
    }
}
