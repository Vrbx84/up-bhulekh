package com.upbhulekh.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upbhulekh.app.data.AppStore
import com.upbhulekh.app.data.BhulekhApi
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.PinnedServices
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.UpdateInfo
import com.upbhulekh.app.data.Village
import com.upbhulekh.app.ui.theme.GlassCard
import com.upbhulekh.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.launch

private enum class PortalMode(val label: String) {
    NATIVE("Native"),
    HYBRID("Hybrid"),
    WEB("Web"),
    CUSTOM_TAB("Chrome Tab"),
    LOCAL("Offline")
}

private data class HomeItem(
    val title: String,
    val subtitle: String,
    val mode: PortalMode,
    val action: () -> Screen
) {
    val pinId: String get() = title.replace(Regex("""\s*\(\d+\)$"""), "").trim()
}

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
        PortalMode.CUSTOM_TAB -> if (isDark) {
            Triple(Color(0x2EA78BFA), Color(0x73A78BFA), Color(0xFFC4B5FD))
        } else {
            Triple(Color(0x1F6D28D9), Color(0x556D28D9), Color(0xFF6D28D9))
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
internal fun HomeScreen(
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
    var pinnedIds by remember { mutableStateOf(PinnedServices.load(context)) }

    fun refreshPins() {
        favVillages = AppStore.loadFavoriteVillages(context)
        favOwners = AppStore.loadFavoriteOwners(context)
        alertCount = AppStore.loadMonitored(context).count { it.lastChanges.isNotEmpty() }
        pinnedIds = PinnedServices.load(context)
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
    val categoryTabs: List<HomeCategoryTab> = remember(recent, alertCount) { listOf(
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
                    HomeItem("स्टाम्प ड्यूटी कैलकुलेटर", "2026 UP दरें: पुरुष/महिला/संयुक्त", PortalMode.LOCAL) { Screen.StampDuty },
                    HomeItem("UP जिला मानचित्र (75)", "नक्शे से मौसम/खतौनी/अधिकारी खोलें", PortalMode.LOCAL) { Screen.DistrictMap },
                    HomeItem("भूमि शब्दकोश / गाइड", "खाता, वरासत, धारा 24/34/80/116", PortalMode.LOCAL) { Screen.Glossary },
                    HomeItem("दस्तावेज़ स्कैनर / OCR", "PDF स्कैन व ऑफ़लाइन हिंदी OCR", PortalMode.LOCAL) { Screen.OcrScanner },
                    HomeItem("GPS लैंड कैमरा", "खेत फ़ोटो पर हिंदी भूमि व GPS स्टैम्प", PortalMode.HYBRID) { Screen.GpsLandCamera },
                    HomeItem("सेव PDF", "डाउनलोड व स्कैन की गई PDF", PortalMode.LOCAL) { Screen.SavedPdfs },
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
                    HomeItem("किसान मौसम (7-दिन)", "UP के 75 जिलों का लाइव मौसम व बारिश", PortalMode.NATIVE) { Screen.Weather() }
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
                    HomeItem("आय/जाति/निवास (Status)", "SRN स्थिति, 8 चरण व हेल्पलाइन", PortalMode.WEB) { Screen.EdistrictStatus },
                    HomeItem("राजस्व अधिकारी संपर्क", "जिला अधिकारी कॉल/ईमेल व ऑफलाइन कैश", PortalMode.NATIVE) { Screen.Officers() },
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
                    HomeItem("परिवार आईडी (Family ID)", "एक परिवार एक पहचान पंजीकरण", PortalMode.CUSTOM_TAB) {
                        Screen.Web("परिवार आईडी (Family ID)", "https://familyid.up.gov.in/")
                    }
                ),
                "शिक्षा, पेंशन व रोजगार" to listOf(
                    HomeItem("UP छात्रवृत्ति (Scholarship)", "छात्रवृत्ति आवेदन व भुगतान स्टेटस", PortalMode.CUSTOM_TAB) {
                        Screen.Web("UP छात्रवृत्ति", "https://scholarship.up.gov.in/")
                    },
                    HomeItem("UP पेंशन पोर्टल (SSPY)", "वृद्धावस्था, विधवा व दिव्यांग पेंशन", PortalMode.WEB) {
                        Screen.Web("UP पेंशन पोर्टल (SSPY)", "https://sspy-up.gov.in/")
                    },
                    HomeItem("UP रोजगार संगम (Sewayojan)", "सरकारी/प्राइवेट नौकरी पंजीकरण", PortalMode.CUSTOM_TAB) {
                        Screen.Web("UP रोजगार संगम", "https://sewayojan.up.nic.in/")
                    }
                ),
                "न्यायालय व पुलिस" to listOf(
                    HomeItem("eCourts ज़िला न्यायालय", "16-अंकीय CNR स्थिति व कैप्चा", PortalMode.HYBRID) {
                        Screen.Ecourts
                    },
                    HomeItem("UP पुलिस जनहित सेवाएं", "112/1090 हेल्पलाइन, e-FIR व सत्यापन", PortalMode.HYBRID) {
                        Screen.UpPolice
                    }
                ),
                "अन्य उपयोगी पोर्टल" to listOf(
                    HomeItem("UP बिजली बिल (UPPCL)", "बिजली बिल देखें और भुगतान करें", PortalMode.WEB) {
                        Screen.Web("UP बिजली बिल (UPPCL)", "https://uppcl.org/")
                    },
                    HomeItem("वोटर पोर्टल (ECI)", "मतदाता सूची, EPIC व फॉर्म स्थिति", PortalMode.CUSTOM_TAB) {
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
                    HomeItem("UP रोजगार संगम (Sewayojan)", "सरकारी/प्राइवेट नौकरी पंजीकरण", PortalMode.CUSTOM_TAB) {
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
                    HomeItem("रेलवे भर्ती (RRB Apply)", "Group D, NTPC, ALP व JE आवेदन", PortalMode.CUSTOM_TAB) {
                        Screen.Web("RRB Apply", "https://www.rrbapply.gov.in/")
                    },
                    HomeItem("NTA परीक्षा", "NEET, JEE Main व CUET पोर्टल", PortalMode.WEB) {
                        Screen.Web("NTA", "https://nta.ac.in/")
                    },
                    HomeItem("बैंक भर्ती (IBPS)", "PO, Clerk व RRB बैंक परीक्षा", PortalMode.CUSTOM_TAB) {
                        Screen.Web("IBPS", "https://www.ibps.in/")
                    },
                    HomeItem("National Career Service (NCS)", "भारत सरकार रोजगार पोर्टल", PortalMode.CUSTOM_TAB) {
                        Screen.Web("NCS Portal", "https://ncs.gov.in/")
                    }
                ),
                "स्कूल, छात्रवृत्ति व पढ़ाई" to listOf(
                    HomeItem("CBSE बोर्ड / रिज़ल्ट", "CBSE नोटिस, 10वीं/12वीं परिणाम", PortalMode.WEB) {
                        Screen.Web("CBSE", "https://www.cbse.gov.in/")
                    },
                    HomeItem("UP छात्रवृत्ति (Scholarship)", "छात्रवृत्ति आवेदन व भुगतान स्टेटस", PortalMode.CUSTOM_TAB) {
                        Screen.Web("UP छात्रवृत्ति", "https://scholarship.up.gov.in/")
                    },
                    HomeItem("राष्ट्रीय छात्रवृत्ति (NSP)", "केंद्रीय छात्रवृत्ति आवेदन पोर्टल", PortalMode.CUSTOM_TAB) {
                        Screen.Web("National Scholarship", "https://scholarships.gov.in/")
                    },
                    HomeItem("NCERT किताबें", "कक्षा 1–12 अध्याय PDF (ncert.nic.in)", PortalMode.NATIVE) {
                        Screen.Ncert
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
                    HomeItem("DigiLocker मार्कशीट", "डिजिटल प्रमाण-पत्र व मार्कशीट", PortalMode.CUSTOM_TAB) {
                        Screen.Web("DigiLocker Results", "https://results.digilocker.gov.in/")
                    },
                    HomeItem("भारत सरकार बोर्ड रिज़ल्ट", "केंद्रीय व राज्य बोर्ड पोर्टल", PortalMode.WEB) {
                        Screen.Web("Govt Board Results", "https://boardresults.education.gov.in/")
                    },
                    HomeItem("CBSE रिज़ल्ट", "आधिकारिक CBSE वेबसाइट व परिणाम", PortalMode.WEB) {
                        Screen.Web("CBSE Results", "https://www.cbse.gov.in/")
                    },
                    HomeItem("रोज़गार समाचार (Official)", "भारत सरकार की साप्ताहिक भर्ती सूचना", PortalMode.CUSTOM_TAB) {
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
                    HomeItem("डाकघर / PIN कोड", "PIN या डाकघर नाम से ऑनलाइन खोजें", PortalMode.NATIVE) { Screen.PostalPin() },
                    HomeItem("बैंक IFSC खोज", "ऑनलाइन शाखा पता, MICR, UPI/NEFT", PortalMode.NATIVE) { Screen.Ifsc() },
                    HomeItem("स्टाम्प ड्यूटी कैलकुलेटर", "2026 UP दरें व महिला छूट गणना", PortalMode.LOCAL) { Screen.StampDuty },
                    HomeItem("भूमि शब्दकोश / गाइड", "22 राजस्व शब्द व धाराएँ (सरल हिंदी)", PortalMode.LOCAL) { Screen.Glossary },
                    HomeItem("दस्तावेज़ स्कैनर / OCR", "PDF स्कैन व ऑफ़लाइन हिंदी OCR", PortalMode.LOCAL) { Screen.OcrScanner },
                    HomeItem("GPS लैंड कैमरा", "खेत फ़ोटो पर हिंदी भूमि व GPS स्टैम्प", PortalMode.HYBRID) { Screen.GpsLandCamera },
                    HomeItem("UP जिला मानचित्र (75)", "इंटरैक्टिव ऑफ़लाइन मानचित्र", PortalMode.LOCAL) { Screen.DistrictMap },
                    HomeItem("क्षेत्रफल कैलकुलेटर", "हेक्टेयर / एकड़ / बीघा", PortalMode.LOCAL) { Screen.Tools },
                    HomeItem("सेटिंग / थीम", "लिक्विड ग्लास थीम, बैकअप व लाइसेंस", PortalMode.LOCAL) { Screen.Settings }
                )
            )
        )
    ) }
    val allItemsByPinId = remember(categoryTabs) {
        val map = LinkedHashMap<String, HomeItem>()
        for (tab in categoryTabs) {
            for ((_, list) in tab.sections) {
                for (item in list) {
                    map.putIfAbsent(item.pinId, item)
                }
            }
        }
        map
    }
    val pinnedItems = remember(pinnedIds, allItemsByPinId) {
        pinnedIds.mapNotNull { allItemsByPinId[it] }
    }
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
                item(key = "update_banner", contentType = "banner") {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        onClick = {
                            val url = info.apkDownloadUrl?.takeIf { it.isNotBlank() } ?: info.releaseUrl
                            safeOpenUrl(context, url)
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
            item(key = "global_search_card", contentType = "search") {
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
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    imeAction = androidx.compose.ui.text.input.ImeAction.Search
                                ),
                                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                    onSearch = {
                                        popupQuery = searchText.trim()
                                        popupDistrict = null; popupTehsil = null; popupVillage = null
                                        showSearchPopup = true
                                    }
                                ),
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
            if (pinnedItems.isNotEmpty()) {
                item(key = "quick_access_pins", contentType = "pins") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "पसंदीदा (Quick Access)",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 2.dp, top = 2.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(pinnedItems, key = { "pin_${it.pinId}" }) { item ->
                                GlassCard(
                                    shape = RoundedCornerShape(14.dp),
                                    onClick = { onOpen(item.action()) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            "★",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 13.sp,
                                            modifier = Modifier
                                                .semantics { contentDescription = "${item.title} को पसंदीदा से हटाएं" }
                                                .clickable {
                                                    pinnedIds = PinnedServices.toggle(context, item.pinId)
                                                }
                                        )
                                        Text(
                                            item.title,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // Category Folder Tabs (future portals get their own tab cleanly)
            items(
                items = categoryTabs.chunked(2),
                key = { pair -> "tabrow_${pair.joinToString("_") { it.id }}" },
                contentType = { "tab_row" }
            ) { pair ->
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
                item(
                    key = "sec_${activeTab.id}_$section",
                    contentType = "section_header"
                ) {
                    Text(
                        section, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 2.dp)
                    )
                }
                items(
                    items = items.chunked(2),
                    key = { rowItems -> "row_${activeTab.id}_${section}_${rowItems.joinToString("_") { it.title }}" },
                    contentType = { "service_row" }
                ) { rowItems ->
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (item in rowItems) {
                            val isPinned = item.pinId in pinnedIds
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
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Text(
                                                item.title,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = if (isPinned) "★" else "☆",
                                                fontSize = 17.sp,
                                                color = if (isPinned) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .padding(start = 6.dp)
                                                    .semantics {
                                                        contentDescription = if (isPinned) {
                                                            "${item.title} को पसंदीदा से हटाएं"
                                                        } else {
                                                            "${item.title} को पसंदीदा में जोड़ें"
                                                        }
                                                    }
                                                    .clickable {
                                                        val wasPinned = item.pinId in pinnedIds
                                                        if (!wasPinned && pinnedIds.size >= PinnedServices.MAX_PINS) {
                                                            Toast.makeText(
                                                                context,
                                                                "अधिकतम ${PinnedServices.MAX_PINS} सेवाएँ पिन की जा सकती हैं।",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        } else {
                                                            pinnedIds = PinnedServices.toggle(context, item.pinId)
                                                        }
                                                    }
                                            )
                                        }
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
            item(key = "home_disclaimer", contentType = "disclaimer") {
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
