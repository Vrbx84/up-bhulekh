package com.upbhulekh.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.MandiApi
import com.upbhulekh.app.data.MandiRecord
import com.upbhulekh.app.data.MandiResult
import com.upbhulekh.app.data.MandiState
import com.upbhulekh.app.data.ShareSummary
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.GlassDialog
import com.upbhulekh.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MandiRateScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tts = rememberHindiTts()

    var selectedState by remember { mutableStateOf(MandiApi.loadSavedState(context)) }
    var showStatePicker by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var districtFilter by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<MandiResult?>(MandiApi.loadCache(context, selectedState.english)) }

    var loadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun loadRates(state: MandiState = selectedState, district: String = districtFilter) {
        loadJob?.cancel()
        loading = true
        error = null
        loadJob = scope.launch {
            try {
                result = MandiApi.fetchRates(
                    context = context,
                    state = state.english,
                    district = district.trim()
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val cached = if (district.isBlank()) MandiApi.loadCache(context, state.english) else null
                if (cached != null) {
                    result = cached
                    error = "इंटरनेट या सर्वर धीमा है — सेव किया हुआ पुराना डेटा दिखाया जा रहा है।"
                } else {
                    val detail = e.message?.takeIf { it.isNotBlank() && it.length < 80 }?.let { " ($it)" }.orEmpty()
                    error = "मंडी रेट लोड नहीं हो पाए$detail। इंटरनेट चेक करके 'रिफ्रेश' दबाएं।"
                }
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(selectedState.english) {
        result = MandiApi.loadCache(context, selectedState.english)
        loadRates(selectedState, districtFilter)
    }

    val filteredRecords = remember(result, searchQuery) {
        val list = result?.records.orEmpty()
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) list
        else list.filter {
            it.commodity.lowercase(Locale.ROOT).contains(q) ||
                it.market.lowercase(Locale.ROOT).contains(q) ||
                it.district.lowercase(Locale.ROOT).contains(q) ||
                it.variety.lowercase(Locale.ROOT).contains(q)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("मंडी भाव (दैनिक)", onBack) }
    ) { padding ->
        GlassPullToRefreshBox(
            isRefreshing = loading,
            onRefresh = { loadRates(selectedState, districtFilter) },
            canRefresh = true,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Filters Card
            item {
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelectField(
                            "राज्य (State)",
                            "${selectedState.hindi} (${selectedState.english})"
                        ) { showStatePicker = true }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("फसल / मंडी / जिला खोजें") },
                            placeholder = { Text("जैसे: Wheat, Potato, Pratapgarh") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { loadRates(selectedState, districtFilter) },
                                enabled = !loading,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp)
                            ) {
                                Text(if (loading) "लोड हो रहा है..." else "ताज़ा भाव लाएं")
                            }
                            OutlinedButton(
                                onClick = { showApiKeyDialog = true },
                                modifier = Modifier.heightIn(min = 46.dp)
                            ) {
                                Text("API Key")
                            }
                        }
                    }
                }
            }

            // Status / Summary Strip
            result?.let { res ->
                item {
                    val g = LocalGlassPalette.current
                    val fetchedTime = remember(res.fetchedAtMillis) {
                        if (res.fetchedAtMillis > 0L) {
                            SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US)
                                .format(Date(res.fetchedAtMillis))
                        } else ""
                    }
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${selectedState.hindi} • कुल ${res.total} रिकॉर्ड",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (res.fromCache) {
                                                if (g.isDark) Color(0x33FFB300) else Color(0x22BF360C)
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                            }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (res.fromCache) "कैश्ड" else "लाइव JSON",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (fetchedTime.isNotBlank()) {
                                Text(
                                    text = "चेक किया गया: $fetchedTime",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (res.fromCache && res.fetchedAtMillis > 0L) {
                                OfflineCachePill(res.fetchedAtMillis)
                            }
                            if (filteredRecords.isNotEmpty()) {
                                val highlight = buildString {
                                    append("${selectedState.hindi} के प्रमुख मंडी भाव। ")
                                    filteredRecords.take(4).forEach { r ->
                                        append("${r.commodity}, ${r.market}: न्यूनतम ${r.minPrice} रुपये, मॉडल भाव ${r.modalPrice} रुपये, अधिकतम ${r.maxPrice} रुपये प्रति क्विंटल। ")
                                    }
                                }
                                SpeakButton(text = highlight, tts = tts, idleLabel = "मुख्य भाव सुनें")
                            }
                            if (res.isSampleKey) {
                                Text(
                                    text = "सैंपल मोड: एक बार में 10 रेट दिख रहे हैं। पूरे 100+ रेट के लिए 'API Key' में अपनी फ्री data.gov.in की डालें।",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (loading && result == null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text("Agmarknet से मंडी भाव आ रहे हैं...", fontSize = 14.sp)
                        }
                    }
                }
            }

            error?.let { msg ->
                item {
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (!loading && filteredRecords.isEmpty() && error == null) {
                item {
                    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "\"$searchQuery\" के लिए कोई मंडी रेट नहीं मिला।"
                            } else {
                                "इस राज्य के लिए अभी कोई नया मंडी रेट उपलब्ध नहीं है।"
                            },
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            items(filteredRecords) { record ->
                MandiRateCard(record)
            }

            item {
                Text(
                    text = "नोट: यह डेटा सीधे Agmarknet (data.gov.in) API से नेटिव रूप में आता है — कोई वेबसाइट रीडायरेक्ट नहीं होता। सरकारी मंडी रेट दैनिक (daily) अपडेट होते हैं। दरें ₹ प्रति क्विंटल (100 kg) में हैं।",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)
                )
            }
        }
        }
    }

    if (showStatePicker) {
        PickerDialog(
            title = "राज्य चुनें",
            items = MandiApi.states,
            label = { "${it.hindi} (${it.english})" },
            onDismiss = { showStatePicker = false }
        ) { picked ->
            selectedState = picked
            MandiApi.saveSelectedState(context, picked)
            districtFilter = ""
            showStatePicker = false
        }
    }

    if (showApiKeyDialog) {
        var keyDraft by remember { mutableStateOf(MandiApi.loadApiKey(context)) }
        var districtDraft by remember { mutableStateOf(districtFilter) }
        GlassDialog(
            onDismissRequest = { showApiKeyDialog = false },
            title = { Text("API Key व जिला फ़िल्टर") },
            buttons = {
                TextButton(onClick = { showApiKeyDialog = false }) { Text("रद्द करें") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    MandiApi.saveApiKey(context, keyDraft)
                    districtFilter = districtDraft.trim()
                    showApiKeyDialog = false
                    loadRates(selectedState, districtFilter)
                }) { Text("सेव करें") }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "data.gov.in पर फ्री अकाउंट बनाकर अपनी API Key यहाँ डालें (खाली छोड़ने पर पब्लिक सैंपल की चलेगी — 10 रिकॉर्ड तक)।",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    label = { Text("data.gov.in API Key (वैकल्पिक)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = districtDraft,
                    onValueChange = { districtDraft = it },
                    label = { Text("जिला फ़िल्टर (जैसे: Pratapgarh)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun MandiRateCard(record: MandiRecord) {
    val context = LocalContext.current
    val g = LocalGlassPalette.current
    GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.commodity,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${record.market}, ${record.district}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (record.arrivalDate.isNotBlank()) {
                        Text(
                            text = record.arrivalDate,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            safeShareText(
                                context,
                                ShareSummary.formatMandiRate(record),
                                "मंडी भाव शेयर करें"
                            )
                        }
                    ) { Text("शेयर", fontSize = 11.5.sp) }
                }
            }

            if (record.variety.isNotBlank() || record.grade.isNotBlank()) {
                val meta = listOf(record.variety, record.grade)
                    .filter { it.isNotBlank() && !it.equals("Other", ignoreCase = true) }
                    .joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (g.isDark) Color(0x18FFFFFF) else Color(0x14000000))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PriceColumn("न्यूनतम", record.minPrice, MaterialTheme.colorScheme.onSurface)
                PriceColumn("मॉडल भाव", record.modalPrice, MaterialTheme.colorScheme.primary, bold = true)
                PriceColumn("अधिकतम", record.maxPrice, MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun PriceColumn(
    label: String,
    price: Int,
    valueColor: Color,
    bold: Boolean = false
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = if (price > 0) "₹$price" else "—",
            fontSize = if (bold) 16.sp else 14.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}
