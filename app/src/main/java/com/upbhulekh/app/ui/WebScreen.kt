package com.upbhulekh.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Message
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.upbhulekh.app.ui.theme.GlassBannerSurface
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.LocalGlassPalette

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun WebScreen(title: String, url: String, jsAfterLoad: String? = null, onBack: () -> Unit) {
    val context = LocalContext.current
    val customTabColor = MaterialTheme.colorScheme.primary.toArgb()
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val pendingPopups = remember { mutableListOf<WebView>() }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var currentUrl by remember(url) { mutableStateOf(url) }
    var pageTitle by remember(title) { mutableStateOf(title) }
    var loadProgress by remember { mutableStateOf(0) }
    var hasFinishedFirstLoad by remember(url) { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun destroyTempWebView(wv: WebView) {
        pendingPopups.remove(wv)
        try {
            wv.stopLoading()
            wv.destroy()
        } catch (_: Exception) {
        }
    }

    fun openExternal(targetUrl: String) {
        val safe = if (isSafeHttpUrl(targetUrl)) targetUrl else url
        safeOpenUrl(context, safe)
    }

    fun syncNavState(wv: WebView?) {
        canGoBack = wv?.canGoBack() == true
        canGoForward = wv?.canGoForward() == true
        val liveUrl = wv?.url
        if (!liveUrl.isNullOrBlank()) currentUrl = liveUrl
    }

    fun stepBack() {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            errorMessage = null
            wv.goBack()
            syncNavState(wv)
        } else {
            onBack()
        }
    }

    BackHandler(enabled = true) {
        stepBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingPopups.toList().forEach { destroyTempWebView(it) }
            try {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            } catch (_: Exception) {
            }
            webViewRef = null
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            val g = LocalGlassPalette.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                GlassBannerSurface(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 2.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    IconButton(
                        onClick = { stepBack() },
                        modifier = Modifier.size(38.dp).semantics { contentDescription = "पिछले पेज पर जाएं" }
                    ) {
                        Text("←", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = g.bannerContent)
                    }
                    IconButton(
                        onClick = {
                            val wv = webViewRef
                            if (wv != null && wv.canGoForward()) {
                                errorMessage = null
                                wv.goForward()
                                syncNavState(wv)
                            }
                        },
                        enabled = canGoForward,
                        modifier = Modifier.size(34.dp).semantics { contentDescription = "अगले पेज पर जाएं" }
                    ) {
                        Text(
                            "→",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (canGoForward) g.bannerContent else g.bannerContent.copy(alpha = 0.35f)
                        )
                    }
                    Text(
                        text = pageTitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = g.bannerContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = {
                            errorMessage = null
                            webViewRef?.reload()
                        },
                        modifier = Modifier.size(34.dp).semantics { contentDescription = "पेज दोबारा लोड करें" }
                    ) {
                        Text("↻", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = g.bannerContent)
                    }
                    IconButton(
                        onClick = { openExternal(currentUrl) },
                        modifier = Modifier.size(34.dp).semantics { contentDescription = "बाहरी ब्राउज़र में खोलें" }
                    ) {
                        Text("↗", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = g.bannerContent)
                    }
                    TextButton(
                        onClick = {
                            val wv = webViewRef ?: return@TextButton
                            val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                            val adapter = wv.createPrintDocumentAdapter(title)
                            pm.print(title, adapter, PrintAttributes.Builder().build())
                        },
                        contentPadding = PaddingValues(horizontal = 5.dp),
                        modifier = Modifier.semantics { contentDescription = "पेज को PDF या प्रिंट में सेव करें" }
                    ) {
                        Text("PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = g.bannerContent)
                    }
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(34.dp).semantics { contentDescription = "बंद करें" }
                    ) {
                        Text("✕", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = g.bannerContent)
                    }
                }
                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(2.5.dp)
                    )
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (errorMessage != null) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            errorMessage!!,
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(onClick = {
                                openInCustomTab(context, currentUrl, customTabColor) {
                                    openExternal(currentUrl)
                                }
                            }) {
                                Text("Chrome Tab में खोलें", fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { openExternal(currentUrl) }) {
                                Text("Chrome में खोलें ↗", fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = {
                                errorMessage = null
                                webViewRef?.reload()
                            }) {
                                Text("दोबारा लोड करें", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            Box(modifier = Modifier.fillMaxSize().weight(1f)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val swipe = SwipeRefreshLayout(ctx).apply {
                        setColorSchemeColors(customTabColor)
                    }
                    val wv = WebView(ctx).apply {
                        webViewRef = this
                        val cookieMgr = CookieManager.getInstance()
                        cookieMgr.setAcceptCookie(true)
                        // Third-party cookies are kept enabled because several Indian govt/SSO
                        // portals (e.g., DigiLocker, BHU UcanApply, captcha/payment redirects)
                        // rely on cross-subdomain session cookies to complete logins/forms.
                        cookieMgr.setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(true)
                        // Align with usesCleartextTraffic="false" in AndroidManifest & network config.
                        // Blocks insecure http:// subresources inside HTTPS govt portals.
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        // Remove '; wv' WebView token so government portals treat it like standard Chrome Mobile
                        val defaultUa = settings.userAgentString ?: ""
                        if (defaultUa.contains("; wv")) {
                            settings.userAgentString = defaultUa.replace("; wv", "")
                        }
                        setDownloadListener { dlUrl, _, _, _, _ ->
                            if (!dlUrl.isNullOrBlank()) openExternal(dlUrl)
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest
                            ): Boolean {
                                val u = request.url.toString()
                                if (isSafeHttpUrl(u)) {
                                    return false
                                }
                                safeStartActivity(
                                    ctx,
                                    Intent(Intent.ACTION_VIEW, request.url),
                                    "इस लिंक को खोलने के लिए कोई ऐप उपलब्ध नहीं है।"
                                )
                                return true
                            }

                            override fun onPageStarted(view: WebView, loadedUrl: String, favicon: Bitmap?) {
                                errorMessage = null
                                currentUrl = loadedUrl
                                syncNavState(view)
                            }

                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                syncNavState(view)
                            }

                            override fun onPageFinished(view: WebView, loadedUrl: String) {
                                currentUrl = loadedUrl
                                hasFinishedFirstLoad = true
                                swipe.isRefreshing = false
                                syncNavState(view)
                                val t = view.title?.trim()
                                if (!t.isNullOrEmpty() && !t.startsWith("http")) {
                                    pageTitle = t
                                }
                                if (jsAfterLoad != null) view.evaluateJavascript(jsAfterLoad, null)
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError
                            ) {
                                if (request.isForMainFrame) {
                                    swipe.isRefreshing = false
                                    hasFinishedFirstLoad = true
                                    val desc = error.description?.toString() ?: "लोड त्रुटि"
                                    errorMessage = "यह पेज ऐप के अंदर नहीं खुल सका ($desc)। कृपया \"Chrome में खोलें\" दबाएं।"
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView,
                                handler: SslErrorHandler,
                                error: SslError
                            ) {
                                handler.cancel()
                                swipe.isRefreshing = false
                                hasFinishedFirstLoad = true
                                errorMessage = "इस वेबसाइट के SSL सर्टिफ़िकेट में समस्या है (कुछ सरकारी/यूनिवर्सिटी साइटों का सर्टिफ़िकेट सिर्फ़ Chrome स्वीकार करता है)। कृपया \"Chrome में खोलें\" दबाएं।"
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                                if (newProgress >= 95) {
                                    swipe.isRefreshing = false
                                }
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?
                            ): Boolean {
                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                // Redirect target="_blank" / window.open() links into the main WebView
                                // and immediately destroy the temporary WebView to avoid leaks.
                                val tempWv = WebView(ctx)
                                var destroyed = false
                                fun cleanup(v: WebView) {
                                    if (!destroyed) {
                                        destroyed = true
                                        destroyTempWebView(v)
                                    }
                                }
                                pendingPopups.add(tempWv)
                                tempWv.webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        v: WebView,
                                        req: WebResourceRequest
                                    ): Boolean {
                                        val nextUrl = req.url.toString()
                                        if (isSafeHttpUrl(nextUrl)) {
                                            this@apply.loadUrl(nextUrl)
                                        } else {
                                            safeStartActivity(
                                                ctx,
                                                Intent(Intent.ACTION_VIEW, req.url),
                                                "इस लिंक को खोलने के लिए कोई ऐप उपलब्ध नहीं है।"
                                            )
                                        }
                                        cleanup(v)
                                        return true
                                    }

                                    override fun onPageStarted(v: WebView, u: String?, favicon: Bitmap?) {
                                        if (!u.isNullOrBlank() && isSafeHttpUrl(u)) {
                                            this@apply.loadUrl(u)
                                        }
                                        cleanup(v)
                                    }

                                    override fun onReceivedError(
                                        v: WebView,
                                        req: WebResourceRequest,
                                        err: WebResourceError
                                    ) {
                                        cleanup(v)
                                    }
                                }
                                transport.webView = tempWv
                                resultMsg.sendToTarget()
                                return true
                            }
                        }
                        loadUrl(url)
                    }
                    swipe.setOnChildScrollUpCallback { _, _ -> wv.scrollY > 0 }
                    swipe.setOnRefreshListener {
                        errorMessage = null
                        wv.reload()
                    }
                    swipe.addView(wv)
                    swipe
                }
            )
            if (!hasFinishedFirstLoad && loadProgress < 25 && errorMessage == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCard(shape = RoundedCornerShape(20.dp), elevation = 6.dp) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(Modifier.size(34.dp), strokeWidth = 3.dp)
                            Text("पोर्टल लोड हो रहा है...", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            }
        }
    }
}
