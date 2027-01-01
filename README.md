<p align="center">
  <img src="assets/brand_logo.png" width="220" alt="UP Info Hub Logo" />
</p>

# UP Info Hub (Unofficial Android App)

[![Build & Release Android APK](https://github.com/Vrbx84/up-info-hub/actions/workflows/build.yml/badge.svg)](https://github.com/Vrbx84/up-info-hub/actions/workflows/build.yml)
[![Latest Release](https://img.shields.io/github/v/release/Vrbx84/up-info-hub?label=Release)](https://github.com/Vrbx84/up-info-hub/releases/latest)
[![Total Downloads](https://img.shields.io/github/downloads/Vrbx84/up-info-hub/total?label=Total%20Downloads&color=3DDC84)](https://github.com/Vrbx84/up-info-hub/releases)
[![Latest Downloads](https://img.shields.io/github/downloads/Vrbx84/up-info-hub/latest/total?label=Latest%20Downloads&color=0EA5E9)](https://github.com/Vrbx84/up-info-hub/releases/latest)
[![Android](https://img.shields.io/badge/Android-API%2024%2B%20(Target%2035)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

<p align="center">
  <a href="https://t.me/up_info_hub">
    <img src="https://img.shields.io/badge/Join%20Telegram%20Channel-%40up__info__hub-26A5E4?style=for-the-badge&logo=telegram&logoColor=white" height="42" alt="Join Telegram Channel @up_info_hub" />
  </a>
</p>

<p align="center">
  <a href="https://rookieenough.github.io/Orion-Data/app/?id=up-info-hub"><img src="https://raw.githubusercontent.com/RookieEnough/Orion-Store/main/assets/orion-badge.png" alt="Get it on Orion Store" height="48"></a>
</p>

Uttar Pradesh ki zameen, kisan aur nagrik sewayein — **Khatauni, Bhu-Naksha, Vaad, Varasat, Jansunwai/IGRS, Mandi Rate, Kisan Weather, Registry, Circle Rate, GPS Land Camera, PIN Code, Bank IFSC, UP Police & eCourts** — ek hi clean **Liquid Glass** Android app ke andar.

An unofficial Android app for Uttar Pradesh land records & everyday citizen services — organized into **6 Category Folder Tabs** (3×2 grid) with **106 total cards (`98` unique; 8 shared across tabs)** — **`18` Native / `5` Hybrid / `12` Offline / `59` Web / `12` Chrome Tab** — preserved scroll/tab state, pull-to-refresh everywhere, **Smart On-Demand Cache (50 MB LRU)**, **Quick Access Pins (max 6)**, live connectivity banner, **Global Bilingual Pop-up Search** (Hindi ↔ English), and **zero `CAMERA` permission** GPS Land Camera.

> **Windows Desktop Companion:** [Vrbx84/up-info-hub-windows](https://github.com/Vrbx84/up-info-hub-windows)

---

## Screenshots

| Home — भूमि रिकॉर्ड | खतौनी (Real Time) | नाम खोजें | मंडी भाव (दैनिक) |
|:---:|:---:|:---:|:---:|
| <img src="assets/screenshot-home.jpg" width="180" alt="UP Info Hub Home - Land Records" /> | <img src="assets/screenshot-khatauni.jpg" width="180" alt="Khatauni real-time district tehsil village picker" /> | <img src="assets/screenshot-search-popup.jpg" width="180" alt="UP Info Hub name search popup" /> | <img src="assets/screenshot-mandi-bhav.jpg" width="180" alt="Daily mandi bhav rates" /> |

| भर्ती व परीक्षा बोर्ड | रिज़ल्ट व यूनिवर्सिटी | शिकायत व सरकारी सेवाएं |
|:---:|:---:|:---:|
| <img src="assets/screenshot-bharti.jpg" width="180" alt="UP recruitment and exam board portals" /> | <img src="assets/screenshot-results.jpg" width="180" alt="Results and university portals" /> | <img src="assets/screenshot-portals.jpg" width="180" alt="Jansunwai, certificates and citizen service portals" /> |

---

## Features (6 Category Folder Tabs)

### 1. भूमि रिकॉर्ड (18)
- **खतौनी / खसरा देखें** (`Native`) — Real-time `upbhulekh.gov.in` lookup (District → Tehsil → Village, Gata / Khata / Name / Full Village list), opened-owner ticks ✓, offline disk cache (`2h fresh / 30d stale`), UTF-8 BOM CSV export, and **2 Hindi PDF formats** (Combined Owner PDF & Official Landscape ROR PDF).
- **पिछली देखी गई खतौनी** (`Native`) & **खतौनी मॉनिटर** (`Native`) — Pin favorite villages/owners, save khata snapshots, and detect live changes.
- **भू-नक्शा** (`Native`) — Live `upbhunaksha.gov.in` cadastral plot map + details.
- **वाद स्थिति / गाटा द्वारा / वादी-प्रतिवादी** (`Native`) — Live `vaad.up.gov.in` (RCCMS) court case lookup.
- **वरासत स्थिति** (`Native`) — Captcha-free `rccms.up.gov.in` JSON status (`ISRG Root YR` strict TLS).
- **जमीन की रजिस्ट्री** (`Hybrid`) — `igrsup.gov.in` native SRO/village/captcha lookup + in-app WebView fallback.
- **सर्कल रेट** (`Native`) — `igrsup.gov.in` evaluation rate list PDF download & cache.
- **GPS लैंड कैमरा** (`Hybrid`) — System camera (`TakePicture`, **zero `CAMERA` permission**) with translucent Hindi land/GPS card stamp (`Noto Sans Devanagari`), EXIF GPS tags, reverse geocoding, local save under `filesDir/gps_land_photos/`, and 1-tap share.
- **सेव PDF** (`Offline`), **दस्तावेज़ स्कैनर / OCR** (`Offline`), **स्टाम्प ड्यूटी कैलकुलेटर** (`Offline`), **UP जिला मानचित्र (75)** (`Offline`), **भूमि शब्दकोश / गाइड** (`Offline`) & **क्षेत्रफल कैलकुलेटर** (`Offline`).

### 2. मंडी व मौसम (2)
- **मंडी भाव (दैनिक)** (`Native`) — Live Agmarknet (`data.gov.in`) daily mandi prices across 28 states with offline cache & optional custom API key.
- **किसान मौसम (7-दिन)** (`Native`) — Live Open-Meteo weather (temperature, feels-like, humidity, wind, rain chance + 7-day forecast) for all 75 UP districts.

### 3. सरकारी पोर्टल (17)
- **जनसुनवाई / IGRS** (`Native`) — Complaint tracker (`jansunwai.up.nic.in`, `Sectigo Root R46` strict TLS).
- **UP पुलिस जनहित सेवाएं** (`Hybrid`) — 1-tap dial helplines (`112`, `1090`, `1930`, `1076`, `181`, `1098`, `108`) + in-app WebView links (`uppolice.gov.in`, `e-FIR`, `View FIR`, `Character`, `Tenant/PG`, `Employee`).
- **eCourts ज़िला न्यायालय** (`Hybrid`) — 16-char CNR search (`services.ecourts.gov.in/ecourtindia_v6/`, rotating `app_token`, `SERVICES_SESSID` cookie jar, Securimage captcha, `@raw/isrg_root_yr` TLS anchor) + 1-tap `WebScreen` fallback.
- **राजस्व अधिकारी संपर्क** (`Native`) — Live S3WaaS WordPress directory parser (`*.nic.in`) with offline cache, search filter, 1-tap Call/Email, and `WebScreen` fallback.
- **आय/जाति/निवास (Status)** (`Web`) — SRN vs Certificate Number guide, 8 standard Hindi application stages, Janhit Guarantee Act 2011 SLA (20/30 days), helpline `0522-2304706`, and `WebScreen` status launcher.
- **In-App WebView Portals** (`Web`): eDistrict/eSathi UP, PM-Kisan, UP राशन कार्ड (FCS), eGramSwaraj, परिवार आईडी, UP छात्रवृत्ति, UP पेंशन (SSPY), UP रोजगार संगम, UP बिजली बिल (UPPCL), वोटर पोर्टल (ECI), जनसुनवाई (वेब), UP भूलेख (ऑफिशियल वेब).

### 4. शिक्षा व नौकरी (17 — 100% Official Govt Portals)
- **UP भर्ती व परीक्षा बोर्ड (6):** `UPPRPB`, `UPSSSC`, `UPPSC`, `JEECUP`, `UPMSP`, `Sewayojan`.
- **केंद्रीय भर्ती व परीक्षा (6):** `SSC`, `UPSC`, `RRB Apply`, `NTA`, `IBPS`, `NCS (National Career Service)`.
- **स्कूल, छात्रवृत्ति व पढ़ाई (5):** `CBSE`, `UP Scholarship`, `NSP (National Scholarship)`, `NCERT किताबें` (`Native` direct chapter PDFs from `ncert.nic.in`), `DIKSHA`.

### 5. रिज़ल्ट व यूनिवर्सिटी (42 — 100% Official Portals)
- **प्रमुख रिज़ल्ट व मार्कशीट (5):** `upresults.nic.in`, `results.digilocker.gov.in`, `boardresults.education.gov.in`, `results.cbse.nic.in`, `employmentnews.gov.in`.
- **UP सरकारी यूनिवर्सिटी (7):** `PRSU प्रयागराज`, `AKTU`, `लखनऊ Univ`, `CSJMU कानपुर`, `VBSPU जौनपुर`, `MGKVP वाराणसी`, `DDUGU गोरखपुर`.
- **केंद्रीय यूनिवर्सिटी (6):** `इलाहाबाद यूनिवर्सिटी (रिज़ल्ट)`, `BHU`, `AMU`, `DU`, `JNU`, `IGNOU`.
- **ऑल-इंडिया राज्य बोर्ड रिज़ल्ट (24):** `CISCE (ICSE/ISC)` + Bihar, Uttarakhand, MP, Rajasthan, Chhattisgarh, Haryana, Jharkhand, Punjab, HP, J&K, Maharashtra, Gujarat, Goa, West Bengal (10/12), Odisha (10/12), Assam, AP, Telangana, Karnataka, Kerala, Tamil Nadu.

### 6. टूल्स व सेटिंग (8)
- **डाकघर / PIN कोड खोज** (`Native`) — Online `api.postalpincode.in` lookup by 6-digit PIN or post office name (Block, District, Division).
- **बैंक IFSC खोज** (`Native`) — Online `ifsc.razorpay.com` lookup (Bank, Branch, Address, MICR, Contact, `UPI`/`IMPS`/`NEFT`/`RTGS`, `razorpay/ifsc` MIT / RBI-NPCI).
- **स्टाम्प ड्यूटी कैलकुलेटर (2026)** (`Offline`) — UP Male `7%`, Female `6%` (1% rebate up to ₹1 Cr), Joint M+F `6.5%`, Joint F+F `6%` + `1%` registration fee, Area×Circle Rate, WhatsApp Share & TTS + `igrsup.gov.in` verify link.
- **भूमि शब्दकोश / गाइड** (`Offline`) — 22 UP land & revenue terms in plain Hindi (`धारा 24/34/80/116`, वरासत, दाखिल-खारिज, etc.) with bilingual `HindiMatcher` search & Hindi TTS.
- **दस्तावेज़ स्कैनर व हिंदी OCR** (`Offline`) — Zero-`CAMERA` Play Services ML Kit Document Scanner (multi-page PDF export into `Downloads`) + unbundled Play Services Devanagari/Latin OCR with regex chips (SRN, CNR, IFSC, PIN, Khata/Gata).
- **UP जिला मानचित्र (75 जिले)** (`Offline`) — Simplified GeoJSON (`DataMeet Maps`, CC BY 2.5 India) on Compose `Canvas` with pinch-zoom/pan, tap hit-test, and quick actions (Weather, Khatauni, Officers, Circle Rate, Registry).
- **क्षेत्रफल कैलकुलेटर** (`Offline`) — Hectare ↔ Sq. meter / Acre / Bigha / Sq. ft.
- **सेटिंग / थीम** (`Offline`) — 8 Liquid Glass themes, JSON backup/restore, open-source licenses & in-app GitHub Release update checker.

### Offline-First, Typography, Audio & Animation Highlights
- **Bundled `Noto Sans Devanagari` Fonts (SIL OFL 1.1)** — Regular & Bold `.ttf` wired into Compose `Typography` and both Hindi PDF generators (`KhatauniPdf` & `OriginalKhatauniPdf`) for crisp matra rendering on every Android phone.
- **Persistent Geography Cache (`GeoCacheDb`)** — SQLite cache storing UP districts (75 pre-seeded), fetched tehsils, and villages for offline bilingual lookup. (Bank IFSC & Postal PIN use lightweight online APIs to keep the APK ultra-slim.)
- **Built-in Hindi Audio Read-Aloud (`TextToSpeech`, 0 MB)** — `सुनें 🔊` button on Khatauni/ROR summary, Mandi Rate highlights, Kisan Weather forecast, Stamp Duty summary, OCR output, and Glossary entries (`hi-IN` with default fallback & `DisposableEffect` cleanup).
- **Lightweight Lottie Weather & State Animations** — Bundled `res/raw/*.json` weather/success animations (`lottie-compose`), respecting `LocalInspectionMode` and Android reduced-motion settings.

### UX, Reliability & Platform Highlights
- **Chrome Custom Tabs (`androidx.browser:browser`)** — Login/OTP/JS-SPA portals (`DigiLocker`, `ECI Voters`, `UP/NSP Scholarship`, `Sewayojan`, `NCS`, `Family ID`, `RRB Apply`, `IBPS`, `Employment News`, `CCTNS UP`) open in a theme-styled Custom Tab (with `WebScreen` error card fallback).
- **Built-in In-App PDF Viewer (`PdfRenderer`)** — Zero-dependency PDF viewer for Saved PDFs, Circle Rate lists, and NCERT chapters with lazy vertical scroll, pinch-to-zoom & pan, page indicator (`पृष्ठ X / N`), Share, and external-app fallback.
- **Background Khatauni Monitor Alerts (Optional, Default OFF)** — `WorkManager` periodic checker (Daily / Weekly, Wi-Fi-only toggle) requesting `POST_NOTIFICATIONS` strictly when enabled; grouped Hindi notifications tap directly into `MonitorScreen`.
- **Hindi / English Voice Search** — Built-in `RecognizerIntent` (`hi-IN`, zero `RECORD_AUDIO` permission) mic button inside `GlobalSearchPopup`.
- **Local Backup & Restore (`.json`)** — SAF Export/Import (`schemaVersion = 1`) for pinned villages/owners, monitored snapshots, recent record, and theme (JWT/API keys excluded).
- **1-Tap WhatsApp / Share Summary** — Formatted Hindi summaries on Khatauni/ROR, Mandi Rate, and Kisan Weather cards.
- **Accessibility & Large Fonts** — Meaningful TalkBack `contentDescription` labels on icon/symbol controls and flexible `heightIn(min = ...)` banners for `1.3×–1.5×` font scaling.
- **Android 15 Ready (`compileSdk 35` / `targetSdk 35`)** — `enableEdgeToEdge()`, `android:enableOnBackInvokedCallback="true"` (Predictive Back), `launchMode="singleTop"`, zero deprecated `onBackPressed()`. *(Android 16 / SDK 36 awaits AGP `8.9+` + Kotlin `2.x` migration.)*
- **Global Bilingual Pop-up Search** — Plain **`नाम खोजें`** bar, blank District/Tehsil/Village defaults, Roman↔Devanagari fuzzy matching (`HindiMatcher`), inline full ROR, land summary, pre-filled `नक्शा`/`वाद`/`रजिस्ट्री`, CSV, and PDF.
- **Scroll & Tab Persistence** — Returning from any screen keeps your exact active tab and scroll position.
- **Mode Badges** — Every card clearly shows **`Native`**, **`Hybrid`**, **`Web`**, **`Chrome Tab`**, or **`Offline`**.
- **In-App WebView Browser (`WebScreen`)** — Step-by-step **Back (`←`) / Forward (`→`) / Reload (`↻`) / External Browser (`↗`) / Print PDF / Close (`✕`)** toolbar + Android hardware/gesture Back button properly steps back one page at a time before closing! Includes progress bar, safe URL validation, popup cleanup, `MIXED_CONTENT_NEVER_ALLOW`, and Hindi SSL/error fallback card with **`Chrome Tab में खोलें`** & **`Chrome में खोलें ↗`**.

---

## System Requirements

| Requirement | Details |
|---|---|
| **Android Version** | **Android 7.0+ (`minSdk 24`, `targetSdk 35`)** |
| **Internet** | Required for live APIs (saved PDFs, cached records & calculator work offline) |
| **Permissions** | `INTERNET`, `ACCESS_NETWORK_STATE`, and optional `POST_NOTIFICATIONS` (requested at runtime only when background alerts are enabled) |

---

## Security & Privacy

- Minimal permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, and optional runtime `POST_NOTIFICATIONS` (no `REQUEST_INSTALL_PACKAGES`, no `RECORD_AUDIO`, no storage permission needed).
- `usesCleartextTraffic="false"` — HTTPS enforced across all connections.
- Strict domain-scoped TLS anchors (16 entries total in `app/src/main/res/xml/network_security_config.xml`, full TLS verification preserved):
  - **`@raw/isrg_root_yr` (9 domains):** `rccms.up.gov.in`, `upbhulekh.gov.in`, `services.ecourts.gov.in`, `jeecup.admissions.nic.in`, `www.upsc.gov.in`, `upsc.gov.in`, `www.amucontrollerexams.com`, `www.cbse.gov.in`, `www.gbshse.in`
  - **`@raw/sectigo_r46` (7 domains):** `jansunwai.up.nic.in`, `nta.ac.in`, `sewayojan.up.nic.in`, `uppbpb.gov.in`, `uppsc.up.nic.in`, `ncs.gov.in`, `www.ncs.gov.in`
- `WebScreen` enforces `MIXED_CONTENT_NEVER_ALLOW`, cancels SSL errors (`handler.cancel()` — never bypasses TLS), and checks `http`/`https` schemes before opening links. Third-party cookies remain enabled solely because several government SSO/DigiLocker/captcha portals require cross-subdomain session cookies.
- `android:allowBackup="false"` and `FileProvider` `exported="false"`.
- Release APKs are signed via GitHub Actions Secrets (`RELEASE_KEYSTORE_B64`).

---

## Installation & SHA-256 Verification (APK)

1. Download the latest signed release `UPInfoHub-v*.apk` and `UPInfoHub-v*.apk.sha256` from [Releases](https://github.com/Vrbx84/up-info-hub/releases/latest).
2. Verify integrity: `sha256sum -c UPInfoHub-v*.apk.sha256` (also printed inside the Release notes).
3. Install on any Android 7.0+ device (updates in-place over previous signed builds).

---

## Building from Source

```bash
git clone https://github.com/Vrbx84/up-info-hub.git
cd up-info-hub

# Debug build
./gradlew assembleDebug

# Signed Release build (requires keystore & env vars)
./gradlew assembleRelease -PappVersionCode=1 -PappVersionName=1.12.0
```

- **JDK:** 17 | **AGP:** 8.5.0 | **Kotlin:** 1.9.24 | **Gradle Wrapper:** 8.7
- GitHub Actions (`.github/workflows/build.yml`) automatically builds, verifies the signing certificate, and publishes a signed APK on every push to `main`.

---

## Project Structure

```text
app/src/main/java/com/upbhulekh/app/
├── data/
│   ├── AppStore.kt            # Favorites, Khatauni Monitor diffs & update checker
│   ├── AreaConverter.kt       # Pure hectare <-> sq.m / acre / bigha / sq.ft converter
│   ├── BhulekhApi.kt          # Real-time Khatauni API + offline disk cache
│   ├── CitizenApis.kt         # Open-Meteo Weather, India Post PIN & Bank IFSC APIs
│   ├── EcourtsApi.kt          # Hybrid eCourts CNR status (rotating app_token + captcha)
│   ├── EdistrictStatusHelper.kt # 8-stage Hindi status labels, SLA & helpline metadata
│   ├── HindiMatcher.kt        # Roman <-> Devanagari fuzzy matcher
│   ├── IgrsApi.kt             # Registry index & Circle Rate API
│   ├── JansunwaiApi.kt        # Native Jansunwai / IGRS tracker
│   ├── MandiApi.kt            # Agmarknet daily mandi prices (data.gov.in)
│   ├── NakshaApi.kt           # Bhu-Naksha cadastral map API
│   ├── NcertApi.kt            # Live NCERT textbook.php catalog & direct PDF URLs
│   ├── OfficerDirectoryApi.kt # Native S3WaaS UP district contact directory + cache
│   ├── SharedHttp.kt          # Shared OkHttpClient connection/thread pool
│   ├── VaadApi.kt             # Revenue court (RCCMS/Vaad) API
│   └── VarasatApi.kt          # Captcha-free Varasat JSON API
└── ui/
    ├── MainActivity.kt        # Activity host, theme, saveable back stack router
    ├── Screen.kt              # Screen sealed class, Preset & JSON ScreenStackSaver
    ├── CommonUi.kt            # AppBar, PickerDialog, SelectField, LoadingOverlay, RecordCard
    ├── SafeIntent.kt          # isSafeHttpUrl, safeStartActivity, safeOpenUrl, safeDial, safeEmail
    ├── HomeScreen.kt          # 6 Category Tabs, mode badges & pinned chips
    ├── KhatauniScreen.kt      # Real-time Khatauni/Khasra search, PDF & ROR dialog
    ├── WebScreen.kt           # Hardened in-app WebView (←/→/↻/↗/PDF/✕, popup cleanup)
    ├── ToolsScreen.kt         # Offline land area converter UI
    ├── GlobalSearchPopup.kt   # Bilingual popup search + inline ROR/PDF/CSV/jumps
    ├── MonitorScreen.kt       # Pinned villages/owners & Khatauni change alerts
    ├── KhatauniPdf.kt         # Simple Hindi combined owner PDF generator
    ├── OriginalKhatauniPdf.kt # Official landscape format PDF generator
    ├── MandiRate.kt           # Daily mandi rate screen
    ├── WeatherScreen.kt       # 7-day UP Kisan weather screen
    ├── PostalPinScreen.kt     # India Post PIN / post office lookup screen
    ├── IfscScreen.kt          # Bank IFSC lookup screen
    ├── UpPoliceScreen.kt      # UP Police helplines & CCTNS portal hub
    ├── EcourtsScreen.kt       # Hybrid eCourts CNR search UI + WebScreen fallback
    ├── NcertScreen.kt         # Native NCERT Class/Subject/Book PDF browser
    ├── Jansunwai.kt           # Native Jansunwai tracker UI
    ├── Varasat.kt             # Native Varasat status UI
    ├── Registry.kt            # Registry lookup UI
    ├── Vaad.kt                # Revenue court cases UI
    ├── Naksha.kt              # Bhu-Naksha viewer UI
    ├── SavedPdfs.kt           # Offline saved PDFs list
    ├── Services.kt            # eDistrict, Officer contacts & Circle Rate UI
    ├── Settings.kt            # 8 Liquid Glass themes & update checker
    ├── CsvExport.kt           # UTF-8 BOM Excel CSV exporter
    └── theme/                 # Theme.kt & Glass.kt Liquid Glass primitives
```

---

## Performance, Smart Cache & Permissions

- **Smart On-Demand Persistent Cache (`data/OnDemandCache.kt`):** Only live responses actually viewed by the user are saved inside `cacheDir/api_cache/` with SHA-256 filenames, atomic `.tmp` writes, and a hard **50 MB LRU eviction** cap. Blank/failed responses and captcha images are never cached.
  - Manage or clear cache anytime from **Settings → कैश प्रबंधन (Smart Cache)** (deletes *only* `api_cache/`; never touches saved PDFs, favorites, monitored Khatas, theme, GPS photos, or backups).
- **Pull-to-Refresh & Smooth Navigation:** `SwipeRefreshLayout` in `WebScreen` (enabled only at `scrollY == 0`) with initial loading overlay, Material 3 `PullToRefreshContainer` on Mandi Rate, Weather, Officer Contacts & Monitor screens, live `NetworkMonitor` offline banner, `AnimatedContent` screen transitions, and scoped `LazyColumn` keys (`activeTab.id`).
- **Quick Access Pins (`data/PinnedServices.kt`):** Star up to 6 favorite services on Home (`★`/`☆`) with backwards-compatible `pinnedServiceIds` backup/restore (`schemaVersion = 1`).
- **Minimal Permissions:** `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, and `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` (only for GPS Land Camera). Still **NO `CAMERA`**, `RECORD_AUDIO`, `REQUEST_INSTALL_PACKAGES`, or broad storage permissions.
- **Optional Portals Status (Live Probe 2026-12-28):** `fcs.up.gov.in`, `sspy-up.gov.in`, and `egramswaraj.gov.in` all timed out (`curl` exit 28 after 8s) from the probe host, so they intentionally remain in `WebScreen` without fabricated selectors.
- **Android 16 (`targetSdk 36`) Readiness:** Stays on `compileSdk = 35` / `targetSdk = 35` to avoid breaking AGP `8.5.0` / Kotlin `1.9.24` / Compose Compiler `1.5.14`. To upgrade to API 36 later: bump AGP to `8.9+`, Kotlin to `2.0+` with the Compose Compiler Gradle plugin, update `compileSdk`/`targetSdk = 36`, and re-test edge-to-edge + predictive back insets.

---

## Data & Disclaimer

- Yeh **unofficial** app hai, kisi sarkari vibhag se sambandhit nahi.
- Live sources: `upbhulekh.gov.in`, `igrsup.gov.in`, `vaad.up.gov.in`, `rccms.up.gov.in`, `jansunwai.up.nic.in`, `upbhunaksha.gov.in`, `data.gov.in`, `api.open-meteo.com`, `api.postalpincode.in`, `ifsc.razorpay.com`, `uppolice.gov.in`, `services.ecourts.gov.in`.
- Khatauni records shown are **uncertified extracts** for informational use only. Obtain certified copies from a Tehsil / CSC for court, bank, or official use.

---

## Support This Project (UPI)

Agar **UP Info Hub** aapke kaam aata hai, toh aap voluntarily support kar sakte hain:

<p align="center">
  <img src="assets/upi_support_qr.jpg" width="220" alt="Support UP Info Hub via UPI QR" />
</p>

<p align="center">
  <strong>UPI ID:</strong> <code>firoz.fa505-2@okhdfcbank</code><br/>
  <sub>Scan with Google Pay, PhonePe, Paytm, BHIM, or any UPI app (voluntary support only).</sub>
</p>

---

## Licenses & Open-Source Attribution

- **App License:** [MIT License](LICENSE)
- **Noto Sans Devanagari** (`app/src/main/res/font/`) — SIL Open Font License 1.1 (OFL)
- **Bank IFSC API** — RBI / NPCI public data via [`razorpay/ifsc`](https://github.com/razorpay/ifsc) (`ifsc.razorpay.com`, MIT License)
- **Postal PIN API** — India Post / `api.postalpincode.in`
- **UP District Boundaries GeoJSON** (`res/raw/up_districts.geojson`) — Simplified from [DataMeet Maps](https://github.com/datameet/maps) / `udit-001/india-maps-data` (CC BY 2.5 India)
- **ML Kit Document Scanner & Devanagari Text Recognition** — Google ML Kit
- **Lottie Compose** — Airbnb (Apache License 2.0)

---

## License

This project is licensed under the [MIT License](LICENSE).
