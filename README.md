# Bhulekh Unofficial

<p align="center">
  <img src="assets/icon.png" width="128" alt="Bhulekh Unofficial icon">
</p>

Uttar Pradesh ki zameen ka record — **khatauni, registry, vaad, naksha,
circle rate** — seedha app ke andar, website khole bina. Data live official
portals se aata hai.

An unofficial Android app for Uttar Pradesh land records: real-time khatauni
(record of rights), property registration index, revenue court cases (vaad),
cadastral map (bhu-naksha) and circle rates — fetched live from the official
UP government portals, in simple Hindi.

## Download

Latest APK: **[Releases](https://github.com/Vrbx84/up-bhulekh/releases/latest)**
(`app-debug.apk`)

## Features

- **खतौनी (Real Time Khatauni)** — जिला → तहसील → ग्राम चुनें, phir
  गाटा/खसरा, खाता संख्या ya खातेदार ke naam se search; पूरे ग्राम ke saare
  khatedaar ki list, khule hue naam par green tick ✓, aur har naam ke paas
  **PDF download** button — khatauni PDF aasan Hindi mein, kul zameen
  hectare + lagbhag beegha mein.
- **जमीन की रजिस्ट्री (Registry)** — जिला → SRO → ग्राम → वर्ष, portal captcha
  app ke andar hi, registry list simple cards mein.
- **वाद / खारिज दाखिल (Revenue court cases)** — वाद संख्या, गाटा ya
  वादी/प्रतिवादी ke naam se search.
- **भू-नक्शा (Cadastral map)** — गाटा ka naksha photo aur plot jaankari.
- **खसरा देखें**, **मूल्यांकन सूची (सर्कल रेट)**, **सेव PDF** (banaye gaye
  PDF ki list), **राजस्व अधिकारी संपर्क**, **वरासत स्थिति**,
  **आय/जाति/निवास status**.
- **क्षेत्रफल कैलकुलेटर** — hectare → varg meter / acre / bigha.
- Tez loading: login aur gaon/khatedaar list cache hoti hai, repeat open
  turant hota hai.

## Screenshots

<p>
  <img src="assets/screenshot-khatauni.jpg" width="240" alt="Home screen - Bhulekh Unofficial">
  <img src="assets/screenshot-vaad.jpg" width="240" alt="Khatauni district tehsil village picker">
  <img src="assets/screenshot-registry.jpg" width="240" alt="Khatedaar list with PDF download">
</p>

## Data aur disclaimer

- Yeh **unofficial** app hai, kisi sarkari vibhag se sambandhit nahi.
- Data live official portals se aata hai: `upbhulekh.gov.in`
  (PublicBhuApi), `igrsup.gov.in`, `vaad.up.gov.in`, `upbhunaksha.gov.in`.
  Internet zaroori hai. Portal server kabhi slow/error deta hai; app khud
  retry kar leta hai.
- Khatauni **उद्धरण खतौनी की अप्रमाणित प्रति (uncertified extract)** hai,
  keval jaankari hetu. Nyayalaya/bank/sarkari kaam ke liye pramanit
  (certified) prati hi maanya hai — CSC/tehsil se lein.

## Build

```bash
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. GitHub par push karne se
Actions workflow APK banakar Release mein upload kar deta hai.

Tech: Kotlin + Jetpack Compose (Material3), OkHttp, org.json.

## License

[MIT](LICENSE)
