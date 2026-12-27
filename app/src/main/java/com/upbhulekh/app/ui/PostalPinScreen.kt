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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.PostOfficeItem
import com.upbhulekh.app.data.PostalPinApi
import com.upbhulekh.app.ui.theme.GlassCard
import kotlinx.coroutines.launch

@Composable
fun PostalPinScreen(
    initialQuery: String = "",
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialQuery) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<PostOfficeItem>>(emptyList()) }

    fun runSearch() {
        val q = query.trim()
        if (q.isEmpty()) return
        scope.launch {
            loading = true
            searched = true
            error = null
            try {
                results = PostalPinApi.search(q)
            } catch (e: Exception) {
                results = emptyList()
                error = "जानकारी लोड नहीं हुई: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) runSearch()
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
                            label = { Text("6 अंकों का PIN कोड या डाकघर का नाम") },
                            placeholder = { Text("जैसे: 230001 या Patti") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            enabled = query.isNotBlank() && !loading,
                            onClick = { runSearch() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (loading) "खोज जारी..." else "खोजें", fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "स्रोत: India Post / api.postalpincode.in • ऑनलाइन खोज",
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
                        Text("India Post से डेटा आ रहा है...", fontSize = 13.sp)
                    }
                }
            }

            error?.let { msg ->
                item { Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            }

            if (searched && !loading && error == null && results.isEmpty()) {
                item {
                    Text(
                        "कोई डाकघर / PIN कोड परिणाम नहीं मिला।",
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
