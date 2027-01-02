package com.upbhulekh.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.R
import com.upbhulekh.app.data.HindiMatcher
import com.upbhulekh.app.data.OnDemandCacheCore
import com.upbhulekh.app.data.RecordRow
import com.upbhulekh.app.ui.theme.GlassBannerSurface
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.GlassDialog
import com.upbhulekh.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.delay

@Composable
fun AppBar(
    title: String,
    onBack: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null
) {
    val g = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        GlassBannerSurface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 6.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(44.dp).semantics { contentDescription = "पीछे जाएं" }
                ) {
                    Text(
                        "←",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = g.bannerContent
                    )
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = g.bannerContent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(vertical = 4.dp)
            )
            if (onSearch != null) {
                TextButton(
                    onClick = onSearch,
                    modifier = Modifier.semantics { contentDescription = "वैश्विक खोज खोलें" }
                ) {
                    Text(
                        "खोज",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = g.bannerContent
                    )
                }
            }
            if (onSettings != null) {
                IconButton(
                    onClick = onSettings,
                    modifier = Modifier.size(44.dp).semantics { contentDescription = "सेटिंग और थीम" }
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_settings),
                        contentDescription = "सेटिंग / थीम",
                        tint = g.bannerContent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/** Searchable liquid-glass picker dialog (district / tehsil / village). */
@Composable
fun <T> PickerDialog(
    title: String,
    items: List<T>,
    label: (T) -> String,
    onDismiss: () -> Unit,
    onPick: (T) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = if (query.isBlank()) items
    else items.filter { HindiMatcher.matches(query.trim(), label(it)) }
    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 19.sp) },
        buttons = {
            TextButton(onClick = onDismiss) { Text("बंद करें") }
        }
    ) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("खोजें...") }, singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.heightIn(max = 380.dp)) {
            items(filtered) { item ->
                Text(
                    label(item),
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPick(item) }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (filtered.isEmpty()) {
                item {
                    Text(
                        "कोई परिणाम नहीं",
                        Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SelectField(label: String, value: String, enabled: Boolean = true, onClick: () -> Unit) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .alpha(if (enabled) 1f else 0.52f),
        shape = RoundedCornerShape(16.dp),
        onClick = if (enabled) onClick else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun LoadingOverlay(progressText: String?) {
    val g = LocalGlassPalette.current
    var seconds by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            seconds++
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(g.scrim)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            shape = RoundedCornerShape(24.dp),
            elevation = 12.dp,
            modifier = Modifier.padding(horizontal = 28.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(Modifier.size(44.dp))
                Spacer(Modifier.height(10.dp))
                Text(
                    when {
                        progressText != null -> progressText
                        seconds < 5 -> "लोड हो रहा है..."
                        seconds < 15 -> "सर्वर धीमा है, कोशिश जारी है... (${seconds}s)"
                        else -> "थोड़ा और इंतज़ार करें, सर्वर से जवाब आने में समय लग रहा है... (${seconds}s)"
                    },
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
internal fun RecordCard(
    record: RecordRow,
    onOriginalPdf: (() -> Unit)? = null,
    originalPdfBusy: Boolean = false,
    originalPdfEnabled: Boolean = true,
    onView: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                if (!record.name.isNullOrBlank()) {
                    Text(record.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (!record.father.isNullOrBlank()) {
                        Text("पिता/पति: ${record.father}", fontSize = 14.sp)
                    }
                }
                Text(
                    "खाता: ${record.khata} • गाटा/खसरा: ${record.khasra}",
                    fontSize = 15.sp, fontWeight = FontWeight.Bold
                )
                Text("क्षेत्रफल: ${record.area} हेक्टेयर", fontSize = 14.sp)
                Text("यूनीक कोड: ${record.uniqueCode}", fontSize = 12.sp)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Button(onClick = onView) { Text("देखें") }
                if (onOriginalPdf != null) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onOriginalPdf,
                        enabled = originalPdfEnabled
                    ) {
                        Text(
                            if (originalPdfBusy) "बन रहा है..." else "मूल PDF",
                            fontWeight = FontWeight.Bold,
                            color = if (originalPdfEnabled) Color(0xFFC62828)
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable Material 3 pull-to-refresh container compatible with Compose BOM 2024.05.00
 * (Material 3 1.2.1 `PullToRefreshContainer`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    canRefresh: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val state = rememberPullToRefreshState()
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val currentIsRefreshing by rememberUpdatedState(isRefreshing)
    val currentCanRefresh by rememberUpdatedState(canRefresh)
    LaunchedEffect(state.isRefreshing) {
        if (state.isRefreshing) {
            if (!currentCanRefresh) {
                state.endRefresh()
                return@LaunchedEffect
            }
            currentOnRefresh()
            // Give async callers a brief moment to flip isRefreshing = true;
            // if it never flipped (sync refresh / early return), stop spinner.
            delay(120)
            if (!currentIsRefreshing) {
                state.endRefresh()
            }
        }
    }
    LaunchedEffect(isRefreshing) {
        if (!isRefreshing && state.isRefreshing) {
            state.endRefresh()
        }
    }
    Box(modifier = modifier.nestedScroll(state.nestedScrollConnection)) {
        content()
        PullToRefreshContainer(
            state = state,
            modifier = Modifier.align(Alignment.TopCenter),
            contentColor = MaterialTheme.colorScheme.primary
        )
    }
}

/** Subtle status pill shown when viewing previously cached data offline. */
@Composable
fun OfflineCachePill(savedAtMs: Long, modifier: Modifier = Modifier) {
    val isDark = LocalGlassPalette.current.isDark
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (isDark) Color(0x33FFB300) else Color(0x22BF360C))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            text = OnDemandCacheCore.offlinePillLabel(savedAtMs),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isDark) Color(0xFFFFD54F) else Color(0xFFBF360C),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
