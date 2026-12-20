# UP Bhulekh App (Unofficial)

Android app jo UP Bhulekh portal (upbhulekh.gov.in) ka Real Time Khatauni data
seedha app ke andar dikhata hai — website kholne ki zaroorat nahi.

## Features

- **खतौनी (Real Time)**: जिला → तहसील → ग्राम चुनें, phir
  - गाटा/खसरा संख्या se search
  - खाता संख्या se search
  - खातेदार ke naam se search
  - पूरे ग्राम का विवरण (saare khatedaar list, naam/pita filter, + dabane par
    us khatedaar ke saare gata records)
  - "देखें" dabane par poori khatauni detail: khatedaar, ansh, gata, kshetrafal,
    bhoomi prakar, tippani/aadesh, bhu-rajswa
- **पिछली देखी गई खतौनी**: aakhri dekha gaya gram ek tap par khulta hai
- **भू-नक्शा, वाद, रजिस्ट्री, ई-डिस्ट्रिक्ट, सर्कल रेट**: official portal WebView mein
- **क्षेत्रफल कैलकुलेटर**: hectare → varg meter / acre / bigha

## Data ke baare mein

- Data seedha `https://upbhulekh.gov.in/PublicBhuApi/api` se aata hai
  (wahi API jo portal website use karti hai). Internet zaroori hai.
- Captcha nahi hai — website ka captcha sirf browser mein check hota hai,
  server API par captcha nahi maangta.
- Portal server aksar HTTP 500 deta hai; app khud retry kar leta hai,
  isliye kabhi-kabhi data aane mein kuch seconds lag sakte hain.
- **Yeh uddharan khatauni ki apraamanit prati (uncertified extract) hai,
  keval jaankari hetu.** Nyayalaya/bank/sarkari kaam ke liye pramanit prati
  hi maanya hai.

## Build

```bash
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

GitHub par push karne se Actions workflow debug APK banakar Release mein
bhi upload kar deta hai.

## Tech

Kotlin + Jetpack Compose (Material3), OkHttp, org.json. Koi Hilt/Room/
Retrofit nahi — code jaan-boojh kar simple rakha hai taaki build na toote.
