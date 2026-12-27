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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.OfflineSqliteDb
import com.upbhulekh.app.data.PostOfficeItem
import com.upbhulekh.app.data.PostalPinApi
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch

@Composable
fun PostalPinScreen(
    initialQuery: String = "",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialQuery) }
    var upOnly by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var sourceLabel by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<PostOfficeItem>>(emptyList()) }

    fun runLiveFallback(q: String) {
        scope.launch {
            loading = true
            searched = true
            error = null
            try {
                val live = PostalPinApi.search(q)
                results = live
                sourceLabel = "लाइव India Post API (${live.size} परिणाम)"
            } catch (e: Exception) {
                results = emptyList()
                sourceLabel = null
                error = "ऑनलाइन जानकारी लोड नहीं हुई: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    fun runOfflineSearch() {
        val q = query.trim()
        if (q.length < 2) return
        scope.launch {
            loading = true
            searched = true
            error = null
            sourceLabel = if (!OfflineSqliteDb.isPinUnpacked(context)) {
                "पहली बार ऑफलाइन PIN DB तैयार हो रहा है..."
            } else null
            try {
                val found = OfflineSqliteDb.searchPincode(context, q, upOnly = upOnly, limit = 80)
                if (found.isNotEmpty()) {
                    results = found
                    sourceLabel = "ऑफ़लाइन SQLite + FTS5 (${found.size} परिणाम)"
                } else {
                    // Graceful live fallback when offline DB has no match
                    val live = runCatching { PostalPinApi.search(q) }.getOrDefault(emptyList())
                    results = live
                    sourceLabel = if (live.isNotEmpty()) {
                        "लाइव India Post API (${live.size} परिणाम)"
                    } else {
                        "ऑफ़लाइन खोज (0 परिणाम)"
                    }
                }
            } catch (_: Exception) {
                runLiveFallback(q)
                return@launch
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) runOfflineSearch()
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("डाकघर / PIN कोड खोज", onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("6 अंकों का PIN कोड, डाकघर, ब्लॉक या जिला") },
                            placeholder = { Text("जैसे: 230001 या Patti Pratapgarh") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = upOnly,
                                onClick = { upOnly = true },
                                label = { Text("केवल UP (17,674+)", fontSize = 12.sp) }
                            )
                            FilterChip(
                                selected = !upOnly,
                                onClick = { upOnly = false },
                                label = { Text("संपूर्ण भारत (1.54L+)", fontSize = 12.sp) }
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = query.trim().length >= 2 && !loading,
                                onClick = { runOfflineSearch() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (loading) "खोज जारी..." else "ऑफ़लाइन खोजें", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                enabled = query.trim().length >= 2 && !loading,
                                onClick = { runLiveFallback(query.trim()) }
                            ) {
                                Text("ऑनलाइन खोजें", fontSize = 12.5.sp)
                            }
                        }
                        Text(
                            "स्रोत: India Post / data.gov.in (GODL-India) • लाइव फ़ॉलबैक: api.postalpincode.in",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(sourceLabel ?: "PIN कोड डेटा लोड हो रहा है...", fontSize = 13.sp)
                    }
                }
            }

            if (!loading && sourceLabel != null && error == null) {
                item {
                    Text(
                        sourceLabel!!,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            error?.let { msg ->
                item { Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            }

            if (searched && !loading && error == null && results.isEmpty()) {
                item {
                    Text(
                        "कोई डाकघर / PIN कोड परिणाम नहीं मिला। 'संपूर्ण भारत' या 'ऑनलाइन खोजें' आज़माएं।",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.5.sp
                    )
                }
            }

            items(results) { item ->
                GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                item.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                item.pincode,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            "${item.branchType} • ${item.deliveryStatus}",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "ब्लॉक: ${item.block.ifBlank { "-" }} • जिला: ${item.district} • ${item.state}",
                            fontSize = 13.sp
                        )
                        Text(
                            "डिवीजन: ${item.division}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}
