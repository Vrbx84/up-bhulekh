<p align="center">
  <img src="assets/icon.png" width="96" alt="Bhulekh Unofficial icon" />
</p>

# UP Bhulekh (Unofficial Android App)

[![Build & Release Android APK](https://github.com/Vrbx84/up-bhulekh/actions/workflows/build.yml/badge.svg)](https://github.com/Vrbx84/up-bhulekh/actions/workflows/build.yml)
[![Latest Release](https://img.shields.io/github/v/release/Vrbx84/up-bhulekh?label=Release)](https://github.com/Vrbx84/up-bhulekh/releases/latest)
[![Android](https://img.shields.io/badge/Android-API%2024%2B%20(Target%2034)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

Uttar Pradesh ki zameen ka record — **khatauni, registry, vaad, naksha, circle rate** — seedha app ke andar, website khole bina. Data live official portals se aata hai.

An unofficial Android app for Uttar Pradesh land records: real-time khatauni (record of rights), property registration index, revenue court cases (vaad), cadastral map (bhu-naksha), and circle rates — fetched live from the official UP government portals in simple Hindi.

---

## Screenshots

| Home — भूमि रिकॉर्ड | Home — सरकारी पोर्टल | Global Search Popup | Picker | Khatedaar List & PDF |
|:---:|:---:|:---:|:---:|:---:|
| <img src="assets/screenshot-home.jpg" width="180" alt="UP Info Hub Home - Land Records" /> | <img src="assets/screenshot-portals.jpg" width="180" alt="UP Info Hub Home - Govt Portals" /> | <img src="assets/screenshot-search-popup.png" width="180" alt="UP Info Hub Global Search Popup" /> | <img src="assets/screenshot-picker.jpg" width="180" alt="Khatauni district tehsil village picker" /> | <img src="assets/screenshot-list.jpg" width="180" alt="Khatedaar list with PDF download" /> |

---

## System Requirements

| Requirement | Details |
|---|---|
| **Android Version** | **Android 7.0+ (`minSdk 24`, `targetSdk 34`)** |
| **Internet** | Required for live UP portal data (saved PDFs work offline) |
| **Permissions** | `INTERNET`, `ACCESS_NETWORK_STATE` only |

---

## Features

- **खतौनी (Real Time Khatauni)** — जिला → तहसील → ग्राम चुनें, फिर गाटा/खसरा, खाता संख्या या खातेदार के नाम से सर्च; पूरे ग्राम के सारे खातेदारों की लिस्ट, खुले हुए नाम पर green tick ✓, और हर नाम के पास **PDF download** बटन (कुल जमीन हेक्टेयर + लगभग बीघा में)।
- **जमीन की रजिस्ट्री (Registry)** — जिला → SRO → ग्राम → वर्ष, portal captcha app के अंदर ही, registry list simple cards में।
- **वाद / खारिज दाखिल (Revenue court cases)** — वाद संख्या, गाटा या वादी/प्रतिवादी के नाम से सर्च।
- **भू-नक्शा (Cadastral map)** — गाटा का नक्शा फोटो और प्लॉट जानकारी।
- **खसरा देखें**, **मूल्यांकन सूची (सर्कल रेट)**, **सेव PDF**, **राजस्व अधिकारी संपर्क**, **वरासत स्थिति**, **आय/जाति/निवास status**।
- **क्षेत्रफल कैलकुलेटर** — हेक्टेयर → वर्ग मीटर / एकड़ / बीघा।
- तेज़ लोडिंग: ग्राम/खातेदार लिस्ट लोकल कैश होती है।

---

## Security & Privacy

- Minimal permissions: only `INTERNET` and `ACCESS_NETWORK_STATE` (no `REQUEST_INSTALL_PACKAGES`, no storage permission needed).
- `usesCleartextTraffic="false"` — HTTPS enforced across all connections.
- `android:allowBackup="false"` — saved local files are not backed up to cloud automatically.
- `FileProvider` is `exported="false"` (used only for sharing/opening generated PDFs).
- Release builds are signed via GitHub Actions Secrets (`RELEASE_KEYSTORE_B64`).

---

## Installation (APK)

1. Download the latest signed release `UPBhulekh-v*.apk` from [Releases](https://github.com/Vrbx84/up-bhulekh/releases/latest).
2. Install on any Android 7.0+ device.

---

## Building from Source

This repository includes the **Gradle Wrapper** (`gradlew` / `gradlew.bat`).

### Requirements
- **JDK:** 17
- **AGP:** 8.5.0 | **Kotlin:** 1.9.24
- **Android SDK:** `compileSdk 34`, `minSdk 24`, `targetSdk 34`

### Build Steps

```bash
git clone https://github.com/Vrbx84/up-bhulekh.git
cd up-bhulekh

# Debug build
./gradlew assembleDebug

# Signed Release build (requires keystore & env vars)
./gradlew assembleRelease -PappVersionCode=1 -PappVersionName=1.12.0
```

GitHub Actions automatically builds a signed release APK on every push to `main` and publishes it to [Releases](https://github.com/Vrbx84/up-bhulekh/releases).

---

## Project Structure

```text
app/src/main/java/com/upbhulekh/app/
├── data/
│   ├── BhulekhApi.kt          # Real-time Khatauni / village data API
│   ├── IgrsApi.kt             # Registry index API
│   ├── NakshaApi.kt           # Bhu-Naksha cadastral map API
│   └── VaadApi.kt             # Revenue court (RCCMS/Vaad) API
└── ui/
    ├── MainActivity.kt        # Main Compose UI & navigation
    ├── KhatauniPdf.kt         # Simple Hindi Khatauni PDF generator
    ├── OriginalKhatauniPdf.kt # Original format PDF view/export
    ├── Registry.kt            # Registry lookup UI
    ├── Vaad.kt                # Revenue court cases UI
    ├── Naksha.kt              # Map viewer UI
    ├── SavedPdfs.kt           # Offline saved PDFs list
    └── Services.kt            # Extra UP citizen services & calculator
```

---

## Data & Disclaimer

- Yeh **unofficial** app hai, kisi sarkari vibhag se sambandhit nahi.
- Data live official portals se aata hai: `upbhulekh.gov.in`, `igrsup.gov.in`, `vaad.up.gov.in`, `upbhunaksha.gov.in`.
- Khatauni **उद्धरण खतौनी की अप्रमाणित प्रति (uncertified extract)** hai, keval jaankari hetu. Nyayalaya/bank/sarkari kaam ke liye pramanit (certified) prati hi maanya hai — CSC/tehsil se lein.

---

## License

This project is licensed under the [MIT License](LICENSE).
