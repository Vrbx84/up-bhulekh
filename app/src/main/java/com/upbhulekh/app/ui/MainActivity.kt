package com.upbhulekh.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.upbhulekh.app.R
import com.upbhulekh.app.data.AppStore
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.HindiMatcher
import com.upbhulekh.app.data.Owner
import com.upbhulekh.app.data.RecordRow
import com.upbhulekh.app.data.RorDetail
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.UpdateInfo
import com.upbhulekh.app.data.Village
import com.upbhulekh.app.ui.theme.GlassBackdrop
import com.upbhulekh.app.ui.theme.GlassBannerSurface
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.GlassDialog
import com.upbhulekh.app.ui.theme.GlassDragHandle
import com.upbhulekh.app.ui.theme.LocalGlassPalette
import com.upbhulekh.app.ui.theme.UPBhulekhTheme
import com.upbhulekh.app.ui.theme.loadSavedTheme
import com.upbhulekh.app.ui.theme.saveTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val DISCLAIMER =
    "नोट: यह उद्धरण खतौनी की अप्रमाणित प्रति है, केवल जानकारी हेतु। " +
        "न्यायालय/बैंक/सरकारी कार्य हेतु प्रमाणित प्रति ही मान्य है। डेटा स्रोत: upbhulekh.gov.in"

private sealed class Screen {
    object Home : Screen()
    data class Khatauni(val preset: Preset? = null, val khasraMode: Boolean = false) : Screen()
    data class Web(val title: String, val url: String, val jsAfterLoad: String? = null) : Screen()
    object Tools : Screen()
    object SavedPdfs : Screen()
    object Officers : Screen()
    object EdistrictStatus : Screen()
    object Varasat : Screen()
    object Jansunwai : Screen()
    object CircleRate : Screen()
    object MandiRate : Screen()
    object Weather : Screen()
    object PostalPin : Screen()
    object Ifsc : Screen()
    object UpPolice : Screen()
    data class Registry(val district: District? = null) : Screen()
    data class Vaad(
        val mode: Int,
        val gata: String? = null,
        val partyName: String? = null,
        val districtName: String? = null,
        val tehsilName: String? = null,
        val parganaName: String? = null,
        val villageName: String? = null
    ) : Screen()
    data class Naksha(
        val districtName: String? = null,
        val tehsilName: String? = null,
        val villageName: String? = null,
        val gata: String? = null
    ) : Screen()
    object Monitor : Screen()
    object Settings : Screen()
}

data class Preset(
    val district: District, val tehsil: Tehsil, val village: Village
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BhulekhApi.init(this)
        BhulekhApi.warmUp()
        setContent {
            var currentTheme by remember { mutableStateOf(loadSavedTheme(this)) }
            UPBhulekhTheme(themePreset = currentTheme) {
                GlassBackdrop {
                    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
                    var pendingSearch by remember { mutableStateOf<Triple<String, District?, Pair<Tehsil?, Village?>>?>(null) }
                    val homeListState = rememberLazyListState()
                    var selectedTabId by rememberSaveable { mutableStateOf("land") }
                    var homeSearchText by rememberSaveable { mutableStateOf("") }
                    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
                    LaunchedEffect(Unit) {
                        val currentCode = AppStore.currentVersionCode(this@MainActivity)
                        val info = AppStore.checkForAppUpdate()
                        if (info != null && currentCode > 0 && info.buildNumber > currentCode) {
                            updateInfo = info
                        }
                    }
                    BackHandler(enabled = screen !is Screen.Home) { screen = Screen.Home }
                    when (val s = screen) {
                        is Screen.Home -> HomeScreen(
                            listState = homeListState,
                            selectedTabId = selectedTabId,
                            onSelectTab = { selectedTabId = it },
                            searchText = homeSearchText,
                            onSearchTextChange = { homeSearchText = it },
                            updateInfo = updateInfo,
                            pendingSearch = pendingSearch,
                            onClearPendingSearch = { pendingSearch = null },
                            onOpen = { screen = it }
                        )
                        is Screen.Khatauni -> KhatauniScreen(
                            preset = s.preset,
                            khasraMode = s.khasraMode,
                            onBack = { screen = Screen.Home }
                        )
                        is Screen.SavedPdfs -> SavedPdfsScreen { screen = Screen.Home }
                        is Screen.Officers -> OfficerContactsScreen(
                            onBack = { screen = Screen.Home },
                            onOpenWeb = { title, url -> screen = Screen.Web(title, url) }
                        )
                        is Screen.Registry -> RegistryScreen(
                            initialDistrict = s.district,
                            onBack = { screen = Screen.Home },
                            onOpenWeb = { title, url, js -> screen = Screen.Web(title, url, js) }
                        )
                        is Screen.CircleRate -> CircleRateScreen(
                            onBack = { screen = Screen.Home },
                            onOpenWeb = { title, url, js -> screen = Screen.Web(title, url, js) }
                        )
                        is Screen.MandiRate -> MandiRateScreen(
                            onBack = { screen = Screen.Home }
                        )
                        is Screen.Weather -> WeatherScreen(
                            onBack = { screen = Screen.Home }
                        )
                        is Screen.PostalPin -> PostalPinScreen(
                            onBack = { screen = Screen.Home }
                        )
                        is Screen.Ifsc -> IfscScreen(
                            onBack = { screen = Screen.Home }
                        )
                        is Screen.UpPolice -> UpPoliceScreen(
                            onBack = { screen = Screen.Home },
                            onOpenWeb = { title, url -> screen = Screen.Web(title, url) }
                        )
                        is Screen.EdistrictStatus -> EdistrictStatusScreen(
                            onBack = { screen = Screen.Home },
                            onOpenWeb = { title, url -> screen = Screen.Web(title, url) }
                        )
                        is Screen.Varasat -> VarasatScreen(
                            onBack = { screen = Screen.Home },
                            onOpenWeb = { title, url -> screen = Screen.Web(title, url) }
                        )
                        is Screen.Jansunwai -> JansunwaiScreen(
                            onBack = { screen = Screen.Home },
                            onOpenWeb = { title, url -> screen = Screen.Web(title, url) }
                        )
                        is Screen.Vaad -> VaadScreen(
                            initialMode = s.mode,
                            initialGata = s.gata,
                            initialPartyName = s.partyName,
                            initialDistrictName = s.districtName,
                            initialTehsilName = s.tehsilName,
                            initialParganaName = s.parganaName,
                            initialVillageName = s.villageName,
                            onBack = { screen = Screen.Home }
                        )
                        is Screen.Naksha -> NakshaScreen(
                            initialDistrictName = s.districtName,
                            initialTehsilName = s.tehsilName,
                            initialVillageName = s.villageName,
                            initialGata = s.gata,
                            onBack = { screen = Screen.Home }
                        )
                        is Screen.Monitor -> MonitorDashboardScreen(
                            onBack = { screen = Screen.Home },
                            onOpenSearch = { q, d, t, v ->
                                pendingSearch = Triple(q, d, t to v)
                                screen = Screen.Home
                            }
                        )
                        is Screen.Web -> WebScreen(s.title, s.url, s.jsAfterLoad) { screen = Screen.Home }
                        is Screen.Tools -> ToolsScreen { screen = Screen.Home }
                        is Screen.Settings -> SettingsScreen(
                            currentTheme = currentTheme,
                            onSelectTheme = { picked ->
                                currentTheme = picked
                                saveTheme(this@MainActivity, picked)
                            },
                            onBack = { screen = Screen.Home }
                        )
                    }
                }
            }
        }
    }
}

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
                .height(44.dp)
                .padding(horizontal = 6.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(36.dp)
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onSearch != null) {
                TextButton(onClick = onSearch) {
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
                    modifier = Modifier.size(36.dp)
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

private enum class PortalMode(val label: String) {
    NATIVE("Native"),
    HYBRID("Hybrid"),
    WEB("Web"),
    LOCAL("Offline")
}

private data class HomeItem(
    val title: String,
    val subtitle: String,
    val mode: PortalMode,
    val action: () -> Screen
)

@Composable
private fun PortalModeBadge(mode: PortalMode) {
    val isDark = LocalGlassPalette.current.isDark
    val (bg, border, fg) = when (mode) {
        PortalMode.NATIVE -> if (isDark) {
            Triple(Color(0x2E22C55E), Color(0x7322C55E), Color(0xFF4ADE80))
        } else {
            Triple(Color(0x1F15803D), Color(0x5515803D), Color(0xFF15803D))
        }
        PortalMode.HYBRID -> if (isDark) {
            Triple(Color(0x2EF59E0B), Color(0x73F59E0B), Color(0xFFFBBF24))
        } else {
            Triple(Color(0x1FB45309), Color(0x55B45309), Color(0xFFB45309))
        }
        PortalMode.WEB -> if (isDark) {
            Triple(Color(0x2E38BDF8), Color(0x7338BDF8), Color(0xFF7DD3FC))
        } else {
            Triple(Color(0x1F0369A1), Color(0x550369A1), Color(0xFF0369A1))
        }
        PortalMode.LOCAL -> if (isDark) {
            Triple(Color(0x24FFFFFF), Color(0x4DFFFFFF), Color(0xFFE2E8F0))
        } else {
            Triple(Color(0x180F172A), Color(0x3D0F172A), Color(0xFF334155))
        }
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(0.8.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = mode.label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Scalable app category tab/folder — add any future portal as its own tab here. */
private data class HomeCategoryTab(
    val id: String,
    val title: String,
    val subtitle: String,
    val sections: List<Pair<String, List<HomeItem>>>
) {
    val itemCount: Int get() = sections.sumOf { it.second.size }
}

@Composable
private fun HomeScreen(
    listState: LazyListState,
    selectedTabId: String,
    onSelectTab: (String) -> Unit,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    updateInfo: UpdateInfo?,
    pendingSearch: Triple<String, District?, Pair<Tehsil?, Village?>>? = null,
    onClearPendingSearch: () -> Unit = {},
    onOpen: (Screen) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recent = remember { loadRecent(context) }
    var showSearchPopup by remember { mutableStateOf(false) }
    var popupQuery by remember { mutableStateOf("") }
    var popupDistrict by remember { mutableStateOf<District?>(null) }
    var popupTehsil by remember { mutableStateOf<Tehsil?>(null) }
    var popupVillage by remember { mutableStateOf<Village?>(null) }
    var favVillages by remember { mutableStateOf(AppStore.loadFavoriteVillages(context)) }
    var favOwners by remember { mutableStateOf(AppStore.loadFavoriteOwners(context)) }
    var alertCount by remember { mutableStateOf(AppStore.loadMonitored(context).count { it.lastChanges.isNotEmpty() }) }

    fun refreshPins() {
        favVillages = AppStore.loadFavoriteVillages(context)
        favOwners = AppStore.loadFavoriteOwners(context)
        alertCount = AppStore.loadMonitored(context).count { it.lastChanges.isNotEmpty() }
    }

    LaunchedEffect(pendingSearch) {
        if (pendingSearch != null) {
            popupQuery = pendingSearch.first
            popupDistrict = pendingSearch.second
            popupTehsil = pendingSearch.third.first
            popupVillage = pendingSearch.third.second
            showSearchPopup = true
            onClearPendingSearch()
        }
    }
    LaunchedEffect(recent) {
        recent?.let {
            BhulekhApi.prefetchOwners(it.district.code, it.village.code)
            BhulekhApi.prefetchFasli(it.village.code, it.district.code)
        }
    }
    val categoryTabs: List<HomeCategoryTab> = listOf(
        HomeCategoryTab(
            id = "land",
            title = "भूमि रिकॉर्ड",
            subtitle = "खतौनी, खसरा, नक्शा, वाद, वरासत, रजिस्ट्री",
            sections = listOf(
                "खतौनी व मॉनिटर" to listOf(
                    HomeItem("खतौनी", "जमीन का खतौनी विवरण देखें", PortalMode.NATIVE) { Screen.Khatauni() },
                    HomeItem("खसरा देखें", "गाटा संख्या से खाता व खातेदार", PortalMode.NATIVE) { Screen.Khatauni(khasraMode = true) },
                    HomeItem(
                        "पिछली देखी गई खतौनी",
                        if (recent != null) "अंतिम: ${recent.village.hindi} (${recent.tehsil.hindi})"
                        else "अभी कोई ग्राम नहीं देखा",
                        PortalMode.NATIVE
                    ) { Screen.Khatauni(recent) },
                    HomeItem(
                        if (alertCount > 0) "खतौनी मॉनिटर ($alertCount)" else "खतौनी मॉनिटर",
                        "पिन ग्राम/खातेदार व बदलाव जांच",
                        PortalMode.NATIVE
                    ) { Screen.Monitor }
                ),
                "नक्शा, वाद व वरासत" to listOf(
                    HomeItem("भू-नक्शा", "ग्राम/गाटा चुनकर नक्शा देखें", PortalMode.NATIVE) { Screen.Naksha() },
                    HomeItem("वाद स्थिति", "कंप्यूटरीकृत वाद संख्या से", PortalMode.NATIVE) { Screen.Vaad(0) },
                    HomeItem("गाटा द्वारा वाद", "जिला/तहसील/ग्राम/गाटा से", PortalMode.NATIVE) { Screen.Vaad(1) },
                    HomeItem("वादी/प्रतिवादी वाद", "नाम से वाद खोजें", PortalMode.NATIVE) { Screen.Vaad(2) },
                    HomeItem("वरासत स्थिति", "आवेदन संख्या से स्थिति देखें", PortalMode.NATIVE) { Screen.Varasat }
                ),
                "रजिस्ट्री व रिकॉर्ड" to listOf(
                    HomeItem("जमीन की रजिस्ट्री", "जिला/SRO/ग्राम चुनकर सूची देखें", PortalMode.HYBRID) { Screen.Registry() },
                    HomeItem("सर्कल रेट", "जिला/SRO चुनकर दर सूची देखें", PortalMode.NATIVE) { Screen.CircleRate },
                    HomeItem("सेव PDF", "डाउनलोड की गई खतौनी PDF", PortalMode.LOCAL) { Screen.SavedPdfs },
                    HomeItem("क्षेत्रफल कैलकुलेटर", "हेक्टेयर / एकड़ / बीघा", PortalMode.LOCAL) { Screen.Tools }
                )
            )
        ),
        HomeCategoryTab(
            id = "mandi",
            title = "मंडी व मौसम",
            subtitle = "दैनिक मंडी रेट व 7-दिन मौसम",
            sections = listOf(
                "मंडी व किसान मौसम" to listOf(
                    HomeItem("मंडी भाव (दैनिक)", "ताज़ा कृषि मंडी रेट देखें", PortalMode.NATIVE) { Screen.MandiRate },
                    HomeItem("किसान मौसम (7-दिन)", "UP के 75 जिलों का लाइव मौसम व बारिश", PortalMode.NATIVE) { Screen.Weather }
                )
            )
        ),
        HomeCategoryTab(
            id = "portals",
            title = "सरकारी पोर्टल",
            subtitle = "जनसुनवाई, PM-Kisan, राशन, बिजली, वोटर",
            sections = listOf(
                "शिकायत व प्रमाण-पत्र" to listOf(
                    HomeItem("जनसुनवाई / IGRS", "शिकायत संख्या व मोबाइल से स्थिति", PortalMode.NATIVE) { Screen.Jansunwai },
                    HomeItem("आय/जाति/निवास (Status)", "आवेदन संख्या डालकर स्थिति देखें", PortalMode.WEB) { Screen.EdistrictStatus },
                    HomeItem("राजस्व अधिकारी संपर्क", "जिला चुनकर संपर्क सूची देखें", PortalMode.WEB) { Screen.Officers },
                    HomeItem("eDistrict / eSathi UP", "आय, जाति, निवास सेवाएं (वेब)", PortalMode.WEB) {
                        Screen.Web("eDistrict / eSathi UP", "https://edistrict.up.gov.in/")
                    }
                ),
                "किसान, राशन व पंचायत" to listOf(
                    HomeItem("PM-Kisan सम्मान निधि", "किसान किस्त व Beneficiary स्टेटस", PortalMode.WEB) {
                        Screen.Web("PM-Kisan सम्मान निधि", "https://pmkisan.gov.in/")
                    },
                    HomeItem("UP राशन कार्ड (FCS)", "राशन कार्ड सूची व पात्रता देखें", PortalMode.WEB) {
                        Screen.Web("UP राशन कार्ड (FCS)", "https://fcs.up.gov.in/")
                    },
                    HomeItem("eGramSwaraj / पंचायत", "ग्राम पंचायत कार्य व भुगतान रिपोर्ट", PortalMode.WEB) {
                        Screen.Web("eGramSwaraj / पंचायत", "https://egramswaraj.gov.in/")
                    },
                    HomeItem("परिवार आईडी (Family ID)", "एक परिवार एक पहचान पंजीकरण", PortalMode.WEB) {
                        Screen.Web("परिवार आईडी (Family ID)", "https://familyid.up.gov.in/")
                    }
                ),
                "शिक्षा, पेंशन व रोजगार" to listOf(
                    HomeItem("UP छात्रवृत्ति (Scholarship)", "छात्रवृत्ति आवेदन व भुगतान स्टेटस", PortalMode.WEB) {
                        Screen.Web("UP छात्रवृत्ति", "https://scholarship.up.gov.in/")
                    },
                    HomeItem("UP पेंशन पोर्टल (SSPY)", "वृद्धावस्था, विधवा व दिव्यांग पेंशन", PortalMode.WEB) {
                        Screen.Web("UP पेंशन पोर्टल (SSPY)", "https://sspy-up.gov.in/")
                    },
                    HomeItem("UP रोजगार संगम (Sewayojan)", "सरकारी/प्राइवेट नौकरी पंजीकरण", PortalMode.WEB) {
                        Screen.Web("UP रोजगार संगम", "https://sewayojan.up.nic.in/")
                    }
                ),
                "न्यायालय व पुलिस" to listOf(
                    HomeItem("eCourts ज़िला न्यायालय", "CNR / केस स्थिति (District Court)", PortalMode.WEB) {
                        Screen.Web("eCourts ज़िला न्यायालय", "https://services.ecourts.gov.in/ecourtindia_v6/")
                    },
                    HomeItem("UP पुलिस जनहित सेवाएं", "112/1090 हेल्पलाइन, e-FIR व सत्यापन", PortalMode.HYBRID) {
                        Screen.UpPolice
                    }
                ),
                "अन्य उपयोगी पोर्टल" to listOf(
                    HomeItem("UP बिजली बिल (UPPCL)", "बिजली बिल देखें और भुगतान करें", PortalMode.WEB) {
                        Screen.Web("UP बिजली बिल (UPPCL)", "https://uppcl.org/")
                    },
                    HomeItem("वोटर पोर्टल (ECI)", "मतदाता सूची, EPIC व फॉर्म स्थिति", PortalMode.WEB) {
                        Screen.Web("वोटर पोर्टल (ECI)", "https://voters.eci.gov.in/")
                    },
                    HomeItem("जनसुनवाई (वेब पोर्टल)", "ऑनलाइन शिकायत व निस्तारण", PortalMode.WEB) {
                        Screen.Web("जनसुनवाई / IGRS", "https://jansunwai.up.nic.in/")
                    },
                    HomeItem("UP भूलेख (ऑफिशियल वेब)", "सीधा आधिकारिक पोर्टल खोलें", PortalMode.WEB) {
                        Screen.Web("UP भूलेख (ऑफिशियल वेब)", "https://upbhulekh.gov.in/")
                    }
                )
            )
        ),
        HomeCategoryTab(
            id = "education",
            title = "शिक्षा व नौकरी",
            subtitle = "UP बोर्ड, भर्ती, छात्रवृत्ति (ऑफिशियल)",
            sections = listOf(
                "UP भर्ती व परीक्षा बोर्ड" to listOf(
                    HomeItem("UP पुलिस भर्ती (UPPRPB)", "सिपाही, SI व पुलिस भर्ती बोर्ड", PortalMode.WEB) {
                        Screen.Web("UPPRPB भर्ती", "https://uppbpb.gov.in/")
                    },
                    HomeItem("UPSSSC पोर्टल", "PET, लेखपाल व समूह-ग भर्ती", PortalMode.WEB) {
                        Screen.Web("UPSSSC", "https://upsssc.gov.in/")
                    },
                    HomeItem("UPPSC पोर्टल", "PCS, RO/ARO व राज्य सेवा परीक्षा", PortalMode.WEB) {
                        Screen.Web("UPPSC", "https://uppsc.up.nic.in/")
                    },
                    HomeItem("UP पॉलिटेक्निक (JEECUP)", "डिप्लोमा प्रवेश परीक्षा व काउंसलिंग", PortalMode.WEB) {
                        Screen.Web("JEECUP", "https://jeecup.admissions.nic.in/")
                    },
                    HomeItem("UP बोर्ड (UPMSP)", "कक्षा 10वीं / 12वीं बोर्ड रिज़ल्ट", PortalMode.WEB) {
                        Screen.Web("UPMSP Board", "https://upmsp.edu.in/")
                    },
                    HomeItem("UP रोजगार संगम (Sewayojan)", "सरकारी/प्राइवेट नौकरी पंजीकरण", PortalMode.WEB) {
                        Screen.Web("UP रोजगार संगम", "https://sewayojan.up.nic.in/")
                    }
                ),
                "केंद्रीय भर्ती व परीक्षा" to listOf(
                    HomeItem("SSC पोर्टल", "CGL, CHSL, GD व MTS परीक्षा", PortalMode.WEB) {
                        Screen.Web("SSC", "https://ssc.gov.in/")
                    },
                    HomeItem("UPSC पोर्टल", "IAS, NDA, CDS व सिविल सेवा", PortalMode.WEB) {
                        Screen.Web("UPSC", "https://www.upsc.gov.in/")
                    },
                    HomeItem("रेलवे भर्ती (RRB Apply)", "Group D, NTPC, ALP व JE आवेदन", PortalMode.WEB) {
                        Screen.Web("RRB Apply", "https://www.rrbapply.gov.in/")
                    },
                    HomeItem("NTA परीक्षा", "NEET, JEE Main व CUET पोर्टल", PortalMode.WEB) {
                        Screen.Web("NTA", "https://nta.ac.in/")
                    },
                    HomeItem("बैंक भर्ती (IBPS)", "PO, Clerk व RRB बैंक परीक्षा", PortalMode.WEB) {
                        Screen.Web("IBPS", "https://www.ibps.in/")
                    },
                    HomeItem("National Career Service (NCS)", "भारत सरकार रोजगार पोर्टल", PortalMode.WEB) {
                        Screen.Web("NCS Portal", "https://ncs.gov.in/")
                    }
                ),
                "स्कूल, छात्रवृत्ति व पढ़ाई" to listOf(
                    HomeItem("CBSE बोर्ड / रिज़ल्ट", "CBSE नोटिस, 10वीं/12वीं परिणाम", PortalMode.WEB) {
                        Screen.Web("CBSE", "https://www.cbse.gov.in/")
                    },
                    HomeItem("UP छात्रवृत्ति (Scholarship)", "छात्रवृत्ति आवेदन व भुगतान स्टेटस", PortalMode.WEB) {
                        Screen.Web("UP छात्रवृत्ति", "https://scholarship.up.gov.in/")
                    },
                    HomeItem("राष्ट्रीय छात्रवृत्ति (NSP)", "केंद्रीय छात्रवृत्ति आवेदन पोर्टल", PortalMode.WEB) {
                        Screen.Web("National Scholarship", "https://scholarships.gov.in/")
                    },
                    HomeItem("NCERT किताबें", "कक्षा 1 से 12 तक मुफ्त PDF किताबें", PortalMode.WEB) {
                        Screen.Web("NCERT", "https://ncert.nic.in/")
                    },
                    HomeItem("DIKSHA ई-लर्निंग", "सरकारी डिजिटल पढ़ाई व कोर्स", PortalMode.WEB) {
                        Screen.Web("DIKSHA", "https://diksha.gov.in/")
                    }
                )
            )
        ),
        HomeCategoryTab(
            id = "results",
            title = "रिज़ल्ट व यूनिवर्सिटी",
            subtitle = "सभी बोर्ड, यूनिवर्सिटी व कॉलेज (ऑफिशियल)",
            sections = listOf(
                "प्रमुख रिज़ल्ट व मार्कशीट" to listOf(
                    HomeItem("UP बोर्ड रिज़ल्ट (10वीं/12वीं)", "UPMSP हाईस्कूल व इंटरमीडिएट परिणाम", PortalMode.WEB) {
                        Screen.Web("UP Board Results", "https://upresults.nic.in/")
                    },
                    HomeItem("DigiLocker मार्कशीट", "डिजिटल प्रमाण-पत्र व मार्कशीट", PortalMode.WEB) {
                        Screen.Web("DigiLocker Results", "https://results.digilocker.gov.in/")
                    },
                    HomeItem("भारत सरकार बोर्ड रिज़ल्ट", "केंद्रीय व राज्य बोर्ड पोर्टल", PortalMode.WEB) {
                        Screen.Web("Govt Board Results", "https://boardresults.education.gov.in/")
                    },
                    HomeItem("CBSE रिज़ल्ट", "आधिकारिक CBSE वेबसाइट व परिणाम", PortalMode.WEB) {
                        Screen.Web("CBSE Results", "https://www.cbse.gov.in/")
                    },
                    HomeItem("रोज़गार समाचार (Official)", "भारत सरकार की साप्ताहिक भर्ती सूचना", PortalMode.WEB) {
                        Screen.Web("Employment News", "https://employmentnews.gov.in/")
                    }
                ),
                "UP सरकारी यूनिवर्सिटी" to listOf(
                    HomeItem("PRSU (रज्जू भैया, प्रयागराज)", "प्रतापगढ़/प्रयागराज क्षेत्र कॉलेज रिज़ल्ट", PortalMode.WEB) {
                        Screen.Web("PRSU Prayagraj", "https://prsuniv.ac.in/")
                    },
                    HomeItem("AKTU लखनऊ", "B.Tech, MBA, Pharmacy परिणाम", PortalMode.WEB) {
                        Screen.Web("AKTU Lucknow", "https://aktu.ac.in/")
                    },
                    HomeItem("लखनऊ यूनिवर्सिटी", "UG / PG / सेमेस्टर रिज़ल्ट", PortalMode.WEB) {
                        Screen.Web("Lucknow University", "https://www.lkouniv.ac.in/")
                    },
                    HomeItem("CSJMU कानपुर", "कानपुर यूनिवर्सिटी परीक्षा व रिज़ल्ट", PortalMode.WEB) {
                        Screen.Web("CSJMU Kanpur", "https://kanpuruniversity.org/")
                    },
                    HomeItem("VBSPU जौनपुर", "पूर्वांचल यूनिवर्सिटी परिणाम", PortalMode.WEB) {
                        Screen.Web("VBSPU Jaunpur", "https://www.vbspu.ac.in/")
                    },
                    HomeItem("MGKVP वाराणसी", "महात्मा गांधी काशी विद्यापीठ रिज़ल्ट", PortalMode.WEB) {
                        Screen.Web("MGKVP Varanasi", "https://www.mgkvp.ac.in/")
                    },
                    HomeItem("DDUGU गोरखपुर", "दीनदयाल उपाध्याय गोरखपुर Univ", PortalMode.WEB) {
                        Screen.Web("DDUGU Gorakhpur", "https://ddugu.ac.in/")
                    }
                ),
                "केंद्रीय यूनिवर्सिटी" to listOf(
                    HomeItem("इलाहाबाद यूनिवर्सिटी (रिज़ल्ट)", "AU आधिकारिक पोर्टल व परीक्षा परिणाम", PortalMode.WEB) {
                        Screen.Web("Allahabad Univ", "https://www.allduniv.ac.in/")
                    },
                    HomeItem("BHU (काशी हिंदू विश्वविद्यालय)", "BHU परीक्षा व छात्र पोर्टल", PortalMode.WEB) {
                        Screen.Web("BHU Exam Portal", "https://bhu.ucanapply.com/")
                    },
                    HomeItem("AMU (अलीगढ़ मुस्लिम Univ)", "AMU परीक्षा नियंत्रक रिज़ल्ट", PortalMode.WEB) {
                        Screen.Web("AMU Results", "https://www.amucontrollerexams.com/")
                    },
                    HomeItem("DU (दिल्ली यूनिवर्सिटी)", "DU सेमेस्टर व परीक्षा रिज़ल्ट", PortalMode.WEB) {
                        Screen.Web("DU Exam Portal", "https://exam.du.ac.in/")
                    },
                    HomeItem("JNU (नई दिल्ली)", "JNU आधिकारिक पोर्टल", PortalMode.WEB) {
                        Screen.Web("JNU", "https://www.jnu.ac.in/")
                    },
                    HomeItem("IGNOU (ओपन यूनिवर्सिटी)", "ग्रेड कार्ड व टर्म-एंड रिज़ल्ट", PortalMode.WEB) {
                        Screen.Web("IGNOU", "https://www.ignou.ac.in/")
                    }
                ),
                "ऑल-इंडिया राज्य बोर्ड रिज़ल्ट" to listOf(
                    HomeItem("CISCE (ICSE / ISC)", "10वीं व 12वीं बोर्ड पोर्टल", PortalMode.WEB) {
                        Screen.Web("CISCE", "https://www.cisce.org/")
                    },
                    HomeItem("बिहार बोर्ड (BSEB)", "मैट्रिक व इंटर परिणाम", PortalMode.WEB) {
                        Screen.Web("Bihar Board", "https://biharboardonline.bihar.gov.in/")
                    },
                    HomeItem("उत्तराखंड बोर्ड (UBSE)", "UBSE परीक्षा परिणाम", PortalMode.WEB) {
                        Screen.Web("UK Board", "https://ubse.uk.gov.in/")
                    },
                    HomeItem("मध्य प्रदेश (MPBSE)", "MP बोर्ड 10वीं/12वीं परिणाम", PortalMode.WEB) {
                        Screen.Web("MP Board", "https://mpbse.nic.in/")
                    },
                    HomeItem("राजस्थान (RBSE)", "अजमेर बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("Rajasthan Board", "https://rajeduboard.rajasthan.gov.in/")
                    },
                    HomeItem("छत्तीसगढ़ (CGBSE)", "CG बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("CG Board", "https://cgbse.nic.in/")
                    },
                    HomeItem("हरियाणा (BSEH)", "HBSE बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("Haryana Board", "https://bseh.org.in/")
                    },
                    HomeItem("झारखंड (JAC)", "JAC बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("Jharkhand Board", "https://jac.jharkhand.gov.in/")
                    },
                    HomeItem("पंजाब (PSEB)", "PSEB बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("Punjab Board", "https://www.pseb.ac.in/")
                    },
                    HomeItem("हिमाचल प्रदेश (HPBOSE)", "HP बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("HP Board", "https://hpbose.org/")
                    },
                    HomeItem("जम्मू-कश्मीर (JKBOSE)", "JK बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("JK Board", "https://jkbose.nic.in/")
                    },
                    HomeItem("महाराष्ट्र (MSBSHSE)", "SSC / HSC बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("Maharashtra Board", "https://mahahsscboard.in/")
                    },
                    HomeItem("गुजरात (GSEB)", "GSEB बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("Gujarat Board", "https://www.gseb.org/")
                    },
                    HomeItem("गोवा (GBSHSE)", "गोवा बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("Goa Board", "https://www.gbshse.in/")
                    },
                    HomeItem("पश्चिम बंगाल 10वीं (WBBSE)", "Madhyamik बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("WBBSE", "https://wbbse.wb.gov.in/")
                    },
                    HomeItem("पश्चिम बंगाल 12वीं (WBCHSE)", "HS बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("WBCHSE", "https://wbchse.wb.gov.in/")
                    },
                    HomeItem("ओडिशा 10वीं (BSE)", "BSE ओडिशा परिणाम", PortalMode.WEB) {
                        Screen.Web("BSE Odisha", "https://bseodisha.ac.in/")
                    },
                    HomeItem("ओडिशा 12वीं (CHSE)", "CHSE ओडिशा परिणाम", PortalMode.WEB) {
                        Screen.Web("CHSE Odisha", "https://chseodisha.nic.in/")
                    },
                    HomeItem("असम 12वीं (AHSEC)", "AHSEC बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("AHSEC Assam", "https://ahsec.assam.gov.in/")
                    },
                    HomeItem("आंध्र प्रदेश (BSEAP)", "AP बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("AP Board", "https://www.bse.ap.gov.in/")
                    },
                    HomeItem("तेलंगाना (TGBIE)", "TG इंटर परिणाम", PortalMode.WEB) {
                        Screen.Web("TGBIE Telangana", "https://tgbie.cgg.gov.in/")
                    },
                    HomeItem("कर्नाटक (KSEAB)", "SSLC / PUC परिणाम", PortalMode.WEB) {
                        Screen.Web("Karnataka Board", "https://kseab.karnataka.gov.in/")
                    },
                    HomeItem("केरल (Pareeksha Bhavan)", "SSLC परिणाम", PortalMode.WEB) {
                        Screen.Web("Kerala Board", "https://keralapareekshabhavan.in/")
                    },
                    HomeItem("तमिलनाडु (DGE)", "TN बोर्ड परिणाम", PortalMode.WEB) {
                        Screen.Web("TN Board", "https://dge.tn.gov.in/")
                    }
                )
            )
        ),
        HomeCategoryTab(
            id = "tools",
            title = "टूल्स व सेटिंग",
            subtitle = "PIN, IFSC, कैलकुलेटर व थीम",
            sections = listOf(
                "नागरिक टूल्स व सेटिंग" to listOf(
                    HomeItem("डाकघर / PIN कोड", "PIN या डाकघर नाम से ब्लॉक/जिला खोजें", PortalMode.NATIVE) { Screen.PostalPin },
                    HomeItem("बैंक IFSC खोज", "शाखा पता, MICR, UPI/NEFT/RTGS", PortalMode.NATIVE) { Screen.Ifsc },
                    HomeItem("क्षेत्रफल कैलकुलेटर", "हेक्टेयर / एकड़ / बीघा", PortalMode.LOCAL) { Screen.Tools },
                    HomeItem("सेटिंग / थीम", "लिक्विड ग्लास थीम व अपडेट", PortalMode.LOCAL) { Screen.Settings }
                )
            )
        )
    )
    val activeTab = categoryTabs.firstOrNull { it.id == selectedTabId } ?: categoryTabs.first()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AppBar(
                title = "UP Info Hub",
                onSearch = {
                    popupQuery = searchText.trim()
                    popupDistrict = null; popupTehsil = null; popupVillage = null
                    showSearchPopup = true
                },
                onSettings = { onOpen(Screen.Settings) }
            )
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            updateInfo?.let { info ->
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        onClick = {
                            val url = info.apkDownloadUrl ?: info.releaseUrl
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "नया अपडेट उपलब्ध: ${info.tagName}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Text("डाउनलोड →", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = searchText,
                                onValueChange = onSearchTextChange,
                                label = { Text("नाम खोजें") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                popupQuery = searchText.trim()
                                popupDistrict = null; popupTehsil = null; popupVillage = null
                                showSearchPopup = true
                            }) {
                                Text("खोजें", fontWeight = FontWeight.Bold)
                            }
                        }
                        if (favVillages.isNotEmpty() || favOwners.isNotEmpty()) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                favVillages.take(2).forEach { fv ->
                                    OutlinedButton(onClick = {
                                        popupQuery = ""
                                        popupDistrict = fv.district
                                        popupTehsil = fv.tehsil
                                        popupVillage = fv.village
                                        showSearchPopup = true
                                    }) { Text("★ ${fv.village.hindi}", fontSize = 11.5.sp) }
                                }
                                favOwners.take(1).forEach { fo ->
                                    OutlinedButton(onClick = {
                                        popupQuery = fo.name
                                        popupDistrict = fo.district
                                        popupTehsil = fo.tehsil
                                        popupVillage = fo.village
                                        showSearchPopup = true
                                    }) { Text("★ ${fo.name}", fontSize = 11.5.sp) }
                                }
                            }
                        }
                    }
                }
            }
            // Category Folder Tabs (future portals get their own tab cleanly)
            items(categoryTabs.chunked(2)) { pair ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (tab in pair) {
                        val selected = tab.id == activeTab.id
                        GlassCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(
                                    if (selected) Modifier.border(
                                        1.6.dp,
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(18.dp)
                                    ) else Modifier
                                ),
                            shape = RoundedCornerShape(18.dp),
                            onClick = {
                                if (selectedTabId != tab.id) {
                                    onSelectTab(tab.id)
                                    scope.launch { listState.scrollToItem(0) }
                                }
                            }
                        ) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text(
                                    "${tab.title} (${tab.itemCount})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    tab.subtitle,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            for ((section, items) in activeTab.sections) {
                item {
                    Text(
                        section, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 2.dp)
                    )
                }
                items(items.chunked(2)) { rowItems ->
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (item in rowItems) {
                            GlassCard(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                shape = RoundedCornerShape(18.dp),
                                onClick = { onOpen(item.action()) }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxHeight().padding(12.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            item.title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            item.subtitle, fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    PortalModeBadge(item.mode)
                                }
                            }
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            item {
                Text(
                    DISCLAIMER, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
        }
    }
    if (showSearchPopup) {
        GlobalSearchPopup(
            initialQuery = popupQuery,
            initialDistrict = popupDistrict,
            initialTehsil = popupTehsil,
            initialVillage = popupVillage,
            onDismiss = { showSearchPopup = false; refreshPins() },
            onOpenOfficialWeb = { title, url, js -> onOpen(Screen.Web(title, url, js)) },
            onOpenNaksha = { d, t, v, g -> onOpen(Screen.Naksha(d, t, v, g)) },
            onOpenVaadGata = { d, t, pg, v, g -> onOpen(Screen.Vaad(1, gata = g, districtName = d, tehsilName = t, parganaName = pg, villageName = v)) },
            onOpenVaadParty = { name -> onOpen(Screen.Vaad(2, partyName = name)) },
            onOpenRegistry = { d -> onOpen(Screen.Registry(d)) }
        )
    }
}

private fun saveRecent(context: Context, preset: Preset) {
    val json = JSONObject()
        .put("dc", preset.district.code).put("dh", preset.district.hindi).put("de", preset.district.english)
        .put("tc", preset.tehsil.code).put("th", preset.tehsil.hindi).put("te", preset.tehsil.english)
        .put("vc", preset.village.code).put("vh", preset.village.hindi).put("ve", preset.village.english)
        .put("vp", preset.village.pargana)
    context.getSharedPreferences("bhulekh", Context.MODE_PRIVATE)
        .edit().putString("recent", json.toString()).apply()
}

private fun loadRecent(context: Context): Preset? = try {
    val text = context.getSharedPreferences("bhulekh", Context.MODE_PRIVATE).getString("recent", null)
    if (text == null) null else {
        val o = JSONObject(text)
        Preset(
            District(o.getString("dc"), o.getString("dh"), o.getString("de")),
            Tehsil(o.getString("tc"), o.getString("th"), o.getString("te")),
            Village(o.getString("vc"), o.getString("vh"), o.getString("ve"), o.getString("vp"))
        )
    }
} catch (e: Exception) {
    null
}

// ---- "opened" tick marks (persisted per village) ----

private fun ownerKey(owner: Owner): String = "${owner.name}\u0001${owner.father}"

private fun loadOpened(context: Context, villageCode: String): Set<String> =
    context.getSharedPreferences("bhulekh", Context.MODE_PRIVATE)
        .getStringSet("opened_$villageCode", emptySet())?.toSet() ?: emptySet()

private fun saveOpened(context: Context, villageCode: String, opened: Set<String>) {
    context.getSharedPreferences("bhulekh", Context.MODE_PRIVATE)
        .edit().putStringSet("opened_$villageCode", opened).apply()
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

private enum class SearchMode(val hindi: String) {
    GATA("गाटा/खसरा द्वारा खोजें"),
    KHATA("खाता संख्या द्वारा खोजें"),
    NAME("खातेदार के नाम द्वारा खोजें")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhatauniScreen(preset: Preset?, khasraMode: Boolean = false, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var district by remember { mutableStateOf(preset?.district) }
    var tehsil by remember { mutableStateOf(preset?.tehsil) }
    var village by remember { mutableStateOf(preset?.village) }
    var tehsils by remember { mutableStateOf<List<Tehsil>>(emptyList()) }
    var villages by remember { mutableStateOf<List<Village>>(emptyList()) }
    var step by remember { mutableStateOf(if (preset != null) 2 else 1) }

    var picker by remember { mutableStateOf<String?>(null) } // district/tehsil/village
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var fasli by remember { mutableStateOf("") }
    var wholeVillage by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(SearchMode.GATA) }
    var input by remember { mutableStateOf("") }

    var records by remember { mutableStateOf<List<RecordRow>?>(null) }
    var owners by remember { mutableStateOf<List<Owner>?>(null) }
    var nameFilter by remember { mutableStateOf("") }
    var fatherFilter by remember { mutableStateOf("") }

    var openedOwners by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pdfBusyKey by remember { mutableStateOf<String?>(null) }
    var pdfProgress by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    var sheetOwner by remember { mutableStateOf<Owner?>(null) }
    var sheetRecords by remember { mutableStateOf<List<RecordRow>?>(null) }
    var ror by remember { mutableStateOf<RorDetail?>(null) }
    var rorRecord by remember { mutableStateOf<RecordRow?>(null) }

    fun run(block: suspend () -> Unit) {
        scope.launch {
            loading = true; error = null
            try {
                block()
            } catch (e: Exception) {
                error = "डेटा नहीं मिला। सर्वर धीमा है, कृपया फिर से कोशिश करें। (${e.message})"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(village) {
        val d = district; val v = village
        if (d != null && v != null) {
            // Start the slow whole-village owner fetch now, in the
            // background, so it is ready when the user asks for it.
            BhulekhApi.prefetchOwners(d.code, v.code)
            fasli = BhulekhApi.currentFasli(v.code, d.code)
        }
    }

    LaunchedEffect(village?.code) {
        openedOwners = village?.let { loadOpened(context, it.code) } ?: emptySet()
    }

    fun markOpened(owner: Owner) {
        val v = village ?: return
        val key = ownerKey(owner)
        if (key !in openedOwners) {
            openedOwners = openedOwners + key
            saveOpened(context, v.code, openedOwners)
        }
    }

    /**
     * Per-khata PDF in the original official portal format. Separate from
     * [downloadPdf] (easy-format combined PDF), which is unchanged.
     * [knownDetail] avoids refetching when the detail dialog is already open.
     */
    fun downloadOriginalPdf(
        owner: Owner?,
        record: RecordRow,
        knownDetail: RorDetail? = null
    ) {
        val d = district; val t = tehsil; val v = village
        if (d == null || t == null || v == null || pdfBusyKey != null) return
        pdfBusyKey = "original|${record.khata}|${record.uniqueCode}"
        pdfProgress = "मूल प्रारूप PDF बन रहा है..."
        scope.launch {
            try {
                val detail = knownDetail ?: BhulekhApi.rorDetail(
                    d.code, t.code, v.code, record.khata, record.uniqueCode
                )
                val uri = withContext(Dispatchers.IO) {
                    KhatauniPdf.saveToDownloads(
                        context, OriginalKhatauniPdf.fileName(v, record.khata)
                    ) { out ->
                        OriginalKhatauniPdf.writePdf(out, d, t, v, fasli, record, detail)
                    }
                }
                if (owner != null) markOpened(owner)
                val result = snackbarHostState.showSnackbar(
                    message = "PDF Downloads mein save ho gaya",
                    actionLabel = "खोलें",
                    withDismissAction = true
                )
                if (result == SnackbarResult.ActionPerformed) {
                    KhatauniPdf.openPdf(context, uri)
                }
            } catch (e: Exception) {
                snackbarHostState.showSnackbar(
                    message = "PDF नहीं बन सका। सर्वर धीमा है, फिर से कोशिश करें।",
                    withDismissAction = true
                )
            } finally {
                pdfBusyKey = null
                pdfProgress = null
            }
        }
    }

    fun downloadPdf(owner: Owner) {
        val d = district; val t = tehsil; val v = village
        if (d == null || t == null || v == null || pdfBusyKey != null) return
        pdfBusyKey = ownerKey(owner)
        pdfProgress = "PDF बन रहा है..."
        scope.launch {
            try {
                val ownerRecordList = BhulekhApi.ownerRecords(d.code, v.code, owner.name)
                if (ownerRecordList.isEmpty()) throw IllegalStateException("कोई रिकॉर्ड नहीं मिला")
                val distinct = ownerRecordList.distinctBy { "${it.khata}|${it.uniqueCode}" }
                // Fetch khata details in parallel (max 4 at a time); each
                // portal call takes ~2s+, so serial fetching was very slow.
                val doneCount = AtomicInteger(0)
                pdfProgress = "PDF बन रहा है... खाता 0/${distinct.size}"
                val semaphore = Semaphore(4)
                val details: Map<String, RorDetail> = coroutineScope {
                    distinct.map { record ->
                        async {
                            semaphore.withPermit {
                                val detail = try {
                                    BhulekhApi.rorDetail(
                                        d.code, t.code, v.code, record.khata, record.uniqueCode
                                    )
                                } catch (e: Exception) {
                                    // Summary row still goes into the PDF.
                                    null
                                }
                                pdfProgress =
                                    "PDF बन रहा है... खाता ${doneCount.incrementAndGet()}/${distinct.size}"
                                if (detail != null) "${record.khata}|${record.uniqueCode}" to detail
                                else null
                            }
                        }
                    }.awaitAll().filterNotNull().toMap()
                }
                val uri = withContext(Dispatchers.IO) {
                    KhatauniPdf.saveToDownloads(context, KhatauniPdf.fileName(v, owner)) { out ->
                        KhatauniPdf.writePdf(out, d, t, v, fasli, owner, ownerRecordList, details)
                    }
                }
                markOpened(owner)
                val result = snackbarHostState.showSnackbar(
                    message = "PDF Downloads mein save ho gaya",
                    actionLabel = "खोलें",
                    withDismissAction = true
                )
                if (result == SnackbarResult.ActionPerformed) {
                    KhatauniPdf.openPdf(context, uri)
                }
            } catch (e: Exception) {
                snackbarHostState.showSnackbar(
                    message = "PDF नहीं बन सका। सर्वर धीमा है, फिर से कोशिश करें।",
                    withDismissAction = true
                )
            } finally {
                pdfBusyKey = null
                pdfProgress = null
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar(if (khasraMode) "खसरा देखें" else "खतौनी (Real Time)", onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.fillMaxSize().padding(16.dp).imePadding().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step == 1) {
                    SelectField("जिला (Jila)", district?.hindi ?: "जिला चुनें") { picker = "district" }
                    SelectField(
                        "तहसील (Tehsil)", tehsil?.hindi ?: "तहसील चुनें",
                        enabled = district != null
                    ) {
                        val d = district ?: return@SelectField
                        if (tehsils.isEmpty()) run { tehsils = BhulekhApi.tehsils(d.code); picker = "tehsil" }
                        else picker = "tehsil"
                    }
                    SelectField(
                        "ग्राम (Gram)", village?.hindi ?: "ग्राम चुनें",
                        enabled = tehsil != null
                    ) {
                        val d = district ?: return@SelectField
                        val t = tehsil ?: return@SelectField
                        if (villages.isEmpty()) run {
                            villages = BhulekhApi.villages(d.code, t.code); picker = "village"
                        } else picker = "village"
                    }
                    Button(
                        onClick = {
                            val d = district; val t = tehsil; val v = village
                            if (d != null && t != null && v != null) {
                                saveRecent(context, Preset(d, t, v))
                                step = 2
                            }
                        },
                        enabled = district != null && tehsil != null && village != null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("आगे बढ़ें (Next)", fontSize = 17.sp) }
                } else {
                    val d = district; val t = tehsil; val v = village
                    if (d != null && t != null && v != null) {
                        Text(
                            "${v.hindi} (${t.hindi})", fontSize = 20.sp, fontWeight = FontWeight.Bold
                        )
                        Text("जिला: ${d.hindi} • ग्राम कोड: ${v.code}", fontSize = 14.sp)
                        TextButton(onClick = { step = 1; records = null; owners = null }) {
                            Text("← ग्राम बदलें")
                        }

                        if (khasraMode) {
                            Text(
                                "गाटा/खसरा संख्या डालें — उस गाटे का खाता, खातेदार और क्षेत्रफल दिखेगा।",
                                fontSize = 15.sp
                            )
                        }
                        if (!khasraMode) SelectField(
                            "फसली वर्ष",
                            if (fasli.isNotBlank()) "वर्तमान फसली ($fasli)" else "वर्तमान फसली"
                        ) { /* only current fasli in app */ }

                        if (!khasraMode) Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(wholeVillage, { wholeVillage = it })
                            Text("पूरे ग्राम का विवरण", fontSize = 16.sp)
                        }

                        if (!wholeVillage) {
                            if (!khasraMode) for (m in SearchMode.values()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().clickable { mode = m }
                                ) {
                                    RadioButton(mode == m, { mode = m })
                                    Text(m.hindi, fontSize = 16.sp)
                                }
                            }
                            OutlinedTextField(
                                value = input, onValueChange = { input = it },
                                label = {
                                    Text(
                                        when (mode) {
                                            SearchMode.GATA -> "गाटा/खसरा संख्या दर्ज करें..."
                                            SearchMode.KHATA -> "खाता संख्या दर्ज करें..."
                                            SearchMode.NAME -> "खातेदार का नाम दर्ज करें (हिंदी)..."
                                        }
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = if (mode == SearchMode.NAME) KeyboardType.Text
                                    else KeyboardType.Number
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Button(
                            onClick = {
                                records = null; owners = null
                                run {
                                    if (wholeVillage) {
                                        owners = BhulekhApi.allOwners(d.code, v.code)
                                    } else {
                                        records = when (mode) {
                                            SearchMode.GATA -> BhulekhApi.searchByGata(d.code, v.code, input)
                                            SearchMode.KHATA -> BhulekhApi.searchByKhata(d.code, v.code, input)
                                            SearchMode.NAME -> BhulekhApi.searchByName(d.code, v.code, input)
                                        }
                                    }
                                }
                            },
                            enabled = wholeVillage || input.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) { Text("खोजें", fontSize = 17.sp) }

                        owners?.let { list ->
                            Text(
                                "ग्राम के समस्त खातेदार (कुल: ${list.size})",
                                fontSize = 17.sp, fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    nameFilter, { nameFilter = it },
                                    label = { Text("नाम खोजें...") }, singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    fatherFilter, { fatherFilter = it },
                                    label = { Text("पिता खोजें...") }, singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            val filtered = list.filter {
                                (nameFilter.isBlank() || HindiMatcher.matches(nameFilter.trim(), it.name, it.father)) &&
                                    (fatherFilter.isBlank() || HindiMatcher.matches(fatherFilter.trim(), it.father))
                            }
                            Text("दिख रहे हैं: ${filtered.size}", fontSize = 13.sp)
                            LazyColumn(
                                Modifier.fillMaxWidth().heightIn(max = 560.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                            itemsIndexed(filtered) { _, owner ->
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp)
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(owner.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                            Text("पिता/पति: ${owner.father}", fontSize = 14.sp)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        OutlinedButton(
                                            onClick = { downloadPdf(owner) },
                                            enabled = pdfBusyKey == null,
                                            modifier = Modifier.heightIn(min = 44.dp)
                                        ) {
                                            Text(
                                                "PDF",
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFC62828)
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        val isOpened = ownerKey(owner) in openedOwners
                                        Button(
                                            onClick = {
                                                markOpened(owner)
                                                sheetOwner = owner; sheetRecords = null
                                                run {
                                                    val recs =
                                                        BhulekhApi.ownerRecords(d.code, v.code, owner.name)
                                                    sheetRecords = recs
                                                    // Prefetch khata details in the
                                                    // background so देखें/PDF open fast.
                                                    scope.launch {
                                                        for (rec in recs.distinctBy {
                                                            "${it.khata}|${it.uniqueCode}"
                                                        }.take(6)) {
                                                            runCatching {
                                                                BhulekhApi.rorDetail(
                                                                    d.code, t.code, v.code,
                                                                    rec.khata, rec.uniqueCode
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                            colors = if (isOpened) {
                                                ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFFDFF5E1),
                                                    contentColor = Color(0xFF1B7A2E)
                                                )
                                            } else {
                                                ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFFE3F0FC),
                                                    contentColor = Color(0xFF1565C0)
                                                )
                                            },
                                            modifier = Modifier.width(60.dp).heightIn(min = 44.dp)
                                        ) {
                                            Text(
                                                if (isOpened) "✓" else "+",
                                                fontSize = 20.sp, fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                            }
                        }

                        records?.let { list ->
                            if (list.isEmpty()) {
                                Text("कोई डेटा नहीं मिला (No Data Found)", fontSize = 16.sp)
                            } else {
                                Text(
                                    "परिणाम (कुल रिकॉर्ड: ${list.size})",
                                    fontSize = 17.sp, fontWeight = FontWeight.Bold
                                )
                                for (record in list) {
                                    RecordCard(record) {
                                        rorRecord = record
                                        run {
                                            ror = BhulekhApi.rorDetail(
                                                d.code, t.code, v.code, record.khata, record.uniqueCode
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp)
                }
                Text(
                    DISCLAIMER, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(24.dp))
            }

            if (loading || pdfBusyKey != null) {
                LoadingOverlay(pdfProgress)
            }
        }
    }

    when (picker) {
        "district" -> PickerDialog(
            "जिला चुनें", BhulekhApi.districts,
            { "${it.hindi} (${it.english})" },
            onDismiss = { picker = null }
        ) {
            district = it; tehsil = null; village = null
            tehsils = emptyList(); villages = emptyList(); picker = null
            BhulekhApi.prefetchTehsils(it.code)
        }
        "tehsil" -> PickerDialog(
            "तहसील चुनें", tehsils,
            { "${it.hindi} (${it.english})" },
            onDismiss = { picker = null }
        ) {
            tehsil = it; village = null; villages = emptyList(); picker = null
            district?.let { d -> BhulekhApi.prefetchVillages(d.code, it.code) }
        }
        "village" -> PickerDialog(
            "ग्राम चुनें", villages,
            { "${it.hindi} (${it.english})" },
            onDismiss = { picker = null }
        ) {
            village = it; picker = null
        }
    }

    val owner = sheetOwner
    if (owner != null) {
        val g = LocalGlassPalette.current
        val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ModalBottomSheet(
            onDismissRequest = { sheetOwner = null },
            containerColor = Color.Transparent,
            scrimColor = g.scrim,
            tonalElevation = 0.dp,
            shape = sheetShape,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(sheetShape)
                    .background(
                        Brush.verticalGradient(listOf(g.dialogTop, g.dialogBottom)),
                        sheetShape
                    )
                    .border(
                        width = 1.25.dp,
                        brush = Brush.linearGradient(
                            listOf(g.dialogBorderTop, g.dialogBorderBottom)
                        ),
                        shape = sheetShape
                    )
                    .padding(horizontal = 16.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    GlassDragHandle()
                }
                Text(
                    "खातेदार विवरण: ${owner.name}",
                    fontSize = 18.sp, fontWeight = FontWeight.Bold
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "पिता/पति: ${owner.father}", fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { downloadPdf(owner) },
                        enabled = pdfBusyKey == null
                    ) {
                        Text("PDF डाउनलोड", fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                    }
                }
                val list = sheetRecords
                if (list == null) {
                    CircularProgressIndicator()
                } else {
                    Text("कुल रिकॉर्ड: ${list.size}", fontSize = 15.sp)
                    val d = district; val t = tehsil; val v = village
                    for (record in list) {
                        RecordCard(
                            record,
                            onOriginalPdf = { downloadOriginalPdf(owner, record) },
                            originalPdfBusy =
                                pdfBusyKey == "original|${record.khata}|${record.uniqueCode}",
                            originalPdfEnabled = pdfBusyKey == null
                        ) {
                            if (d != null && t != null && v != null) {
                                markOpened(owner)
                                sheetOwner = null
                                rorRecord = record
                                run {
                                    ror = BhulekhApi.rorDetail(
                                        d.code, t.code, v.code, record.khata, record.uniqueCode
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    ror?.let { detail ->
        GlassDialog(
            onDismissRequest = { ror = null },
            title = { Text("खतौनी विवरण - खाता ${detail.khata}", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            buttons = {
                val record = rorRecord
                if (record != null) {
                    OutlinedButton(
                        onClick = {
                            ror = null
                            downloadOriginalPdf(null, record, knownDetail = detail)
                        },
                        enabled = pdfBusyKey == null
                    ) {
                        Text(
                            if (pdfBusyKey == "original|${record.khata}|${record.uniqueCode}")
                                "बन रहा है..." else "मूल PDF",
                            fontWeight = FontWeight.Bold, color = Color(0xFFC62828)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                TextButton(onClick = { ror = null }) { Text("बंद करें") }
            }
        ) {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("यूनीक कोड: ${detail.uniqueCode}", fontSize = 13.sp)
                if (detail.landTypes.isNotEmpty()) {
                    Text("भूमि का प्रकार", fontWeight = FontWeight.Bold)
                    detail.landTypes.forEach { Text(it, fontSize = 14.sp) }
                }
                if (detail.khasras.isNotEmpty()) {
                    Text("गाटा/खसरा व क्षेत्रफल", fontWeight = FontWeight.Bold)
                    detail.khasras.forEach { (khasra, area) ->
                        Text("गाटा $khasra — $area हेक्टेयर", fontSize = 15.sp)
                    }
                }
                if (detail.owners.isNotEmpty()) {
                    Text("खातेदार", fontWeight = FontWeight.Bold)
                    detail.owners.forEach { o ->
                        Column {
                            Text(
                                "${o.name}, पिता/पति: ${o.father}",
                                fontSize = 15.sp, fontWeight = FontWeight.Bold
                            )
                            Text(
                                "पता: ${o.address}" +
                                    (if (o.share.isNotBlank() && o.share != "-") " • अंश: ${o.share}" else "") +
                                    (if (o.hissa.isNotBlank()) " • क्षेत्रफल: ${o.hissa} हे." else ""),
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                if (detail.revenuePayable.isNotBlank()) {
                    Text("भू-राजस्व देय: ₹${detail.revenuePayable}", fontSize = 15.sp)
                }
                if (detail.remarks.isNotEmpty()) {
                    Text("टिप्पणी / आदेश", fontWeight = FontWeight.Bold)
                    detail.remarks.forEach { Text(it, fontSize = 14.sp) }
                }
                Text(DISCLAIMER, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LoadingOverlay(progressText: String?) {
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
            .background(g.scrim),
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
private fun RecordCard(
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
                            fontWeight = FontWeight.Bold, color = Color(0xFFC62828)
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebScreen(title: String, url: String, jsAfterLoad: String? = null, onBack: () -> Unit) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var currentUrl by remember(url) { mutableStateOf(url) }
    var pageTitle by remember(title) { mutableStateOf(title) }
    var loadProgress by remember { mutableStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun openExternal(targetUrl: String) {
        try {
            val safe = if (targetUrl.startsWith("http://") || targetUrl.startsWith("https://")) targetUrl else url
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safe)))
        } catch (_: Exception) {
        }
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

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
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
                    modifier = Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 2.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    IconButton(onClick = { stepBack() }, modifier = Modifier.size(32.dp)) {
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
                        modifier = Modifier.size(30.dp)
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
                        modifier = Modifier.size(30.dp)
                    ) {
                        Text("↻", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = g.bannerContent)
                    }
                    IconButton(
                        onClick = { openExternal(currentUrl) },
                        modifier = Modifier.size(30.dp)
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
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 5.dp)
                    ) {
                        Text("PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = g.bannerContent)
                    }
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Text("✕", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = g.bannerContent)
                    }
                }
                if (loadProgress in 1..99) {
                    androidx.compose.material3.LinearProgressIndicator(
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { openExternal(currentUrl) }) {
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
            AndroidView(
                modifier = Modifier.fillMaxSize().weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        val cookieMgr = android.webkit.CookieManager.getInstance()
                        cookieMgr.setAcceptCookie(true)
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
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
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
                                request: android.webkit.WebResourceRequest
                            ): Boolean {
                                val u = request.url.toString()
                                if (u.startsWith("http://") || u.startsWith("https://")) {
                                    return false
                                }
                                return try {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, request.url))
                                    true
                                } catch (_: Exception) {
                                    true
                                }
                            }

                            override fun onPageStarted(view: WebView, loadedUrl: String, favicon: android.graphics.Bitmap?) {
                                errorMessage = null
                                currentUrl = loadedUrl
                                syncNavState(view)
                            }

                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                syncNavState(view)
                            }

                            override fun onPageFinished(view: WebView, loadedUrl: String) {
                                currentUrl = loadedUrl
                                syncNavState(view)
                                val t = view.title?.trim()
                                if (!t.isNullOrEmpty() && !t.startsWith("http")) {
                                    pageTitle = t
                                }
                                if (jsAfterLoad != null) view.evaluateJavascript(jsAfterLoad, null)
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: android.webkit.WebResourceRequest,
                                error: android.webkit.WebResourceError
                            ) {
                                if (request.isForMainFrame) {
                                    val desc = error.description?.toString() ?: "लोड त्रुटि"
                                    errorMessage = "यह पेज ऐप के अंदर नहीं खुल सका ($desc)। कृपया \"Chrome में खोलें\" दबाएं।"
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView,
                                handler: android.webkit.SslErrorHandler,
                                error: android.net.http.SslError
                            ) {
                                handler.cancel()
                                errorMessage = "इस वेबसाइट के SSL सर्टिफ़िकेट में समस्या है (कुछ सरकारी/यूनिवर्सिटी साइटों का सर्टिफ़िकेट सिर्फ़ Chrome स्वीकार करता है)। कृपया \"Chrome में खोलें\" दबाएं।"
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: android.os.Message?
                            ): Boolean {
                                // Redirect target="_blank" / window.open() links into the same WebView
                                val tempWv = WebView(ctx)
                                tempWv.webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        v: WebView,
                                        req: android.webkit.WebResourceRequest
                                    ): Boolean {
                                        val nextUrl = req.url.toString()
                                        if (nextUrl.startsWith("http://") || nextUrl.startsWith("https://")) {
                                            this@apply.loadUrl(nextUrl)
                                        } else {
                                            openExternal(nextUrl)
                                        }
                                        return true
                                    }
                                }
                                val transport = resultMsg?.obj as? WebView.WebViewTransport
                                transport?.webView = tempWv
                                resultMsg?.sendToTarget()
                                return true
                            }
                        }
                        loadUrl(url)
                    }
                }
            )
        }
    }
}

@Composable
private fun ToolsScreen(onBack: () -> Unit) {
    var hectare by remember { mutableStateOf("") }
    val value = hectare.toDoubleOrNull()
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
            if (value != null) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("$value हेक्टेयर =", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("${value * 10000} वर्ग मीटर", fontSize = 16.sp)
                        Text("${value * 2.47105} एकड़", fontSize = 16.sp)
                        Text("लगभग ${value * 3.95} बीघा (UP, क्षेत्र अनुसार बदल सकता है)", fontSize = 16.sp)
                        Text("${value * 107639} वर्ग फुट", fontSize = 16.sp)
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
