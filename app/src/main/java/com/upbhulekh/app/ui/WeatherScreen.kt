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
import com.upbhulekh.app.data.ShareSummary
import com.upbhulekh.app.data.WeatherApi
import com.upbhulekh.app.data.WeatherDistrict
import com.upbhulekh.app.data.WeatherResult
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch

@Composable
fun WeatherScreen(
    initialDistrictEnglish: String? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tts = rememberHindiTts()
    val initialDistrict = remember(initialDistrictEnglish) {
        if (initialDistrictEnglish.isNullOrBlank()) null
        else {
            val norm = initialDistrictEnglish.trim().lowercase()
                .replace("shrawasti", "shravasti")
                .replace("siddharth nagar", "siddharthnagar")
                .replace("kushi nagar", "kushinagar")
                .replace("sant kabir nagar", "sant kabir nagar")
            WeatherApi.districts.firstOrNull {
                val en = it.english.trim().lowercase()
                en == norm ||
                    en.replace(" ", "") == norm.replace(" ", "") ||
                    it.hindi == initialDistrictEnglish
            }
        }
    }
    var selected by remember { mutableStateOf<WeatherDistrict?>(initialDistrict) }
    var showPicker by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<WeatherResult?>(null) }
    var loadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun loadWeather(d: WeatherDistrict) {
        loadJob?.cancel()
        val cached = WeatherApi.loadCachedForecast(d)
        if (result?.district?.english != d.english) {
            result = cached
        }
        loadJob = scope.launch {
            loading = true
            error = null
            try {
                result = WeatherApi.fetchForecast(d)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val fallback = WeatherApi.loadCachedForecast(d)
                if (fallback != null) {
                    result = fallback
                    error = "ऑनलाइन अपडेट विफल — सेव किया हुआ मौसम दिखाया जा रहा है।"
                } else {
                    error = "मौसम लोड नहीं हुआ: ${e.message ?: "नेटवर्क त्रुटि"}"
                }
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(initialDistrict) {
        if (initialDistrict != null) {
            selected = initialDistrict
            loadWeather(initialDistrict)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("किसान मौसम (7-दिन)", onBack) }
    ) { padding ->
        GlassPullToRefreshBox(
            isRefreshing = loading,
            onRefresh = { selected?.let { loadWeather(it) } },
            canRefresh = selected != null,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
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
                        val isNight = remember(res.observedTime) {
                            val hr = res.observedTime.substringAfter('T', "").take(2).toIntOrNull()
                            hr != null && (hr < 6 || hr >= 19)
                        }
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                WeatherLottieAnimation(
                                    wmoCode = res.code,
                                    isNight = isNight,
                                    size = 66.dp
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${res.district.hindi} • अभी का मौसम",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "${res.temp}°C  •  ${WeatherApi.weatherLabelHi(res.code)}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 22.sp
                                    )
                                }
                            }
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
                            if (res.fromCache && res.savedAtMs > 0L) {
                                OfflineCachePill(res.savedAtMs)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SpeakButton(
                                    text = ShareSummary.formatWeather(res),
                                    tts = tts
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
                                    Text("WhatsApp / शेयर", fontSize = 12.5.sp)
                                }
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
