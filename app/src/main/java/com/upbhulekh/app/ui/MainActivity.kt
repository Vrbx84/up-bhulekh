package com.upbhulekh.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.MaterialTheme
import com.upbhulekh.app.data.AppStore
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.KhatauniMonitorWorker
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.UpdateInfo
import com.upbhulekh.app.data.Village
import com.upbhulekh.app.ui.theme.GlassBackdrop
import com.upbhulekh.app.ui.theme.UPBhulekhTheme
import com.upbhulekh.app.ui.theme.loadSavedTheme
import com.upbhulekh.app.ui.theme.saveTheme

class MainActivity : ComponentActivity() {
    private var openMonitorTrigger = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        BhulekhApi.init(this)
        BhulekhApi.warmUp()
        if (intent?.getBooleanExtra(KhatauniMonitorWorker.EXTRA_OPEN_MONITOR, false) == true) {
            openMonitorTrigger.value++
        }
        setContent {
            var currentTheme by remember { mutableStateOf(loadSavedTheme(this)) }
            UPBhulekhTheme(themePreset = currentTheme) {
                val customTabColor = MaterialTheme.colorScheme.primary.toArgb()
                GlassBackdrop(modifier = Modifier.navigationBarsPadding()) {
                    var backStack by rememberSaveable(stateSaver = ScreenStackSaver) {
                        mutableStateOf(listOf<Screen>(Screen.Home))
                    }
                    var pendingSearch by remember {
                        mutableStateOf<Triple<String, District?, Pair<Tehsil?, Village?>>?>(null)
                    }
                    val homeListState = rememberLazyListState()
                    var selectedTabId by rememberSaveable { mutableStateOf("land") }
                    var homeSearchText by rememberSaveable { mutableStateOf("") }
                    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
                    val monitorSignal by openMonitorTrigger

                    fun push(target: Screen) {
                        backStack = backStack + target
                    }

                    fun pop() {
                        if (backStack.size > 1) {
                            backStack = backStack.dropLast(1)
                        }
                    }

                    fun goHome() {
                        backStack = listOf(Screen.Home)
                    }

                    fun openWebOrCustomTab(title: String, url: String, jsAfterLoad: String? = null) {
                        if (jsAfterLoad == null && shouldOpenInCustomTab(url)) {
                            openInCustomTab(this@MainActivity, url, customTabColor) {
                                push(Screen.Web(title, url, null))
                            }
                        } else {
                            push(Screen.Web(title, url, jsAfterLoad))
                        }
                    }

                    LaunchedEffect(monitorSignal) {
                        if (monitorSignal > 0 && backStack.lastOrNull() !is Screen.Monitor) {
                            push(Screen.Monitor)
                        }
                    }

                    LaunchedEffect(Unit) {
                        val currentCode = AppStore.currentVersionCode(this@MainActivity)
                        val info = AppStore.checkForAppUpdate()
                        if (info != null && currentCode > 0 && info.buildNumber > currentCode) {
                            updateInfo = info
                        }
                    }

                    val currentScreen = backStack.lastOrNull() ?: Screen.Home
                    BackHandler(enabled = backStack.size > 1 && currentScreen !is Screen.Web) {
                        pop()
                    }

                    when (val s = currentScreen) {
                        is Screen.Home -> HomeScreen(
                            listState = homeListState,
                            selectedTabId = selectedTabId,
                            onSelectTab = { selectedTabId = it },
                            searchText = homeSearchText,
                            onSearchTextChange = { homeSearchText = it },
                            updateInfo = updateInfo,
                            pendingSearch = pendingSearch,
                            onClearPendingSearch = { pendingSearch = null },
                            onOpen = { target ->
                                if (target is Screen.Web && target.jsAfterLoad == null && shouldOpenInCustomTab(target.url)) {
                                    openInCustomTab(this@MainActivity, target.url, customTabColor) {
                                        push(target)
                                    }
                                } else {
                                    push(target)
                                }
                            }
                        )
                        is Screen.Khatauni -> KhatauniScreen(
                            preset = s.preset,
                            khasraMode = s.khasraMode,
                            onBack = { pop() }
                        )
                        is Screen.SavedPdfs -> SavedPdfsScreen(
                            onBack = { pop() },
                            onOpenPdf = { title, uri -> push(Screen.PdfViewer(title, uri.toString())) }
                        )
                        is Screen.PdfViewer -> PdfViewerScreen(
                            uriString = s.uriString,
                            title = s.title,
                            onBack = { pop() }
                        )
                        is Screen.Officers -> OfficerContactsScreen(
                            onBack = { pop() },
                            onOpenWeb = { title, url -> openWebOrCustomTab(title, url) }
                        )
                        is Screen.Registry -> RegistryScreen(
                            initialDistrict = s.district,
                            onBack = { pop() },
                            onOpenWeb = { title, url, js -> openWebOrCustomTab(title, url, js) }
                        )
                        is Screen.CircleRate -> CircleRateScreen(
                            onBack = { pop() },
                            onOpenWeb = { title, url, js -> openWebOrCustomTab(title, url, js) },
                            onOpenPdf = { title, uri -> push(Screen.PdfViewer(title, uri.toString())) }
                        )
                        is Screen.MandiRate -> MandiRateScreen(
                            onBack = { pop() }
                        )
                        is Screen.Weather -> WeatherScreen(
                            onBack = { pop() }
                        )
                        is Screen.PostalPin -> PostalPinScreen(
                            onBack = { pop() }
                        )
                        is Screen.Ifsc -> IfscScreen(
                            onBack = { pop() }
                        )
                        is Screen.UpPolice -> UpPoliceScreen(
                            onBack = { pop() },
                            onOpenWeb = { title, url -> openWebOrCustomTab(title, url) }
                        )
                        is Screen.Ecourts -> EcourtsScreen(
                            onBack = { pop() },
                            onOpenWeb = { title, url -> openWebOrCustomTab(title, url) }
                        )
                        is Screen.Ncert -> NcertScreen(
                            onBack = { pop() },
                            onOpenWeb = { title, url -> openWebOrCustomTab(title, url) },
                            onOpenPdf = { title, uri -> push(Screen.PdfViewer(title, uri.toString())) }
                        )
                        is Screen.EdistrictStatus -> EdistrictStatusScreen(
                            onBack = { pop() },
                            onOpenWeb = { title, url -> openWebOrCustomTab(title, url) }
                        )
                        is Screen.Varasat -> VarasatScreen(
                            onBack = { pop() },
                            onOpenWeb = { title, url -> openWebOrCustomTab(title, url) }
                        )
                        is Screen.Jansunwai -> JansunwaiScreen(
                            onBack = { pop() },
                            onOpenWeb = { title, url -> openWebOrCustomTab(title, url) }
                        )
                        is Screen.Vaad -> VaadScreen(
                            initialMode = s.mode,
                            initialGata = s.gata,
                            initialPartyName = s.partyName,
                            initialDistrictName = s.districtName,
                            initialTehsilName = s.tehsilName,
                            initialParganaName = s.parganaName,
                            initialVillageName = s.villageName,
                            onBack = { pop() }
                        )
                        is Screen.Naksha -> NakshaScreen(
                            initialDistrictName = s.districtName,
                            initialTehsilName = s.tehsilName,
                            initialVillageName = s.villageName,
                            initialGata = s.gata,
                            onBack = { pop() }
                        )
                        is Screen.Monitor -> MonitorDashboardScreen(
                            onBack = { pop() },
                            onOpenSearch = { q, d, t, v ->
                                pendingSearch = Triple(q, d, t to v)
                                goHome()
                            }
                        )
                        is Screen.Web -> WebScreen(s.title, s.url, s.jsAfterLoad) { pop() }
                        is Screen.Tools -> ToolsScreen { pop() }
                        is Screen.Settings -> SettingsScreen(
                            currentTheme = currentTheme,
                            onSelectTheme = { picked ->
                                currentTheme = picked
                                saveTheme(this@MainActivity, picked)
                            },
                            onBack = { pop() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(KhatauniMonitorWorker.EXTRA_OPEN_MONITOR, false)) {
            openMonitorTrigger.value++
        }
    }
}
