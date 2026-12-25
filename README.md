<table>
  <tr>
    <td>
      <h1>Dr Data</h1>
      <p><strong>Dr Data</strong> (<code>com.drdata.app</code>) is a Nigerian VTU and bills payment app available for <strong>Android</strong> (Kotlin &amp; Jetpack Compose) and <strong>Web</strong> (React, TypeScript &amp; Vite). It lets users buy data bundles, airtime, electricity tokens, cable TV subscriptions, and exam PINs from live pricing.</p>
    </td>
    <td>
      <img src="web/public/dr-data-icon.png" alt="Dr Data Logo" width="220" height="220" />
    </td>
  </tr>
</table>

- **Current Version:** `17.0.0` (`versionCode = 18`)
- **Application ID:** `com.drdata.app`
- **Support:** `juddynwobi@gmail.com` • `07025070367` (WhatsApp & Telegram)

---

## Features

- **Data Bundles:** Live plans from `vtu_prices` for **MTN**, **Airtel**, **GLO**, and **9mobile** with SME Data, Corporate, Gifting, Monthly, and Daily/Weekly tabs. If a network has no Corporate rows of its own, the Corporate tab automatically shows its live SME Data plans. Full plan names wrap cleanly on up to two lines with the data size highlighted and a sticky **Select a Bundle** bar.
- **Airtime Top-Up:** Instant recharge with automatic Nigerian network prefix detection (checking 5-digit prefixes such as `07025`/`07026` before 4-digit prefixes).
- **Electricity Bills:** Prepaid/postpaid payments across 10 DisCos (AEDC, BEDC, EEDC, EKEDC, IBEDC, IKEDC, JED, KAEDCO, KEDCO, PHED).
- **Cable TV:** Renew **DStv**, **GOtv**, **Showmax**, and **StarTimes** packages.
- **Education PINs:** Purchase **WAEC**, **NECO**, **JAMB**, and **NABTEB** exam PINs.
- **Wallet & Transactions:** Virtual account funding links, quick links to major Nigerian bank apps, transaction history, copyable/shareable receipts, and transaction alerts.
- **Security & Session Control:**
  - Instant splash screen transitioning to sign-in or active session.
  - Automatic session expiry **30 minutes** after signing in (re-prompts sign-in without resetting on token refresh).
  - 4-digit Transaction PIN with a secure built-in numeric keypad on the payment confirmation sheet across all services, plus optional **Fingerprint Payment** on Android.
- **Profile & Community:** Profile picture uploads up to **20 MB** (automatically resized to max `1024 px` while preserving orientation/format) and a built-in Developer Forum.

---

## Tech Stack

- **Android (`/app`):** Kotlin, Jetpack Compose, Material 3, ViewModel & StateFlow, Coroutines, Navigation Compose, BiometricPrompt, Coil, OkHttp/Retrofit, Kotlinx Serialization, DataStore, Room
- **Web (`/web`):** React 18, TypeScript, Vite, Tailwind CSS, Lucide React
- **Backend Routing:** All requests route through the server-side Edge Function gateway; no frontend Supabase keys are stored in the client (see `.env.example`).

---

## Project Structure

```text
.
├── app/                          # Native Android app (Kotlin + Jetpack Compose)
│   ├── build.gradle.kts          # App config (versionName = "17.0.0", versionCode = 18)
│   └── src/main/
│       ├── java/com/example/     # core/, data/, ui/, MainActivity.kt
│       └── res/                  # Strings, themes, icons, drawables
├── web/                          # Companion React + TypeScript + Vite web app
│   ├── package.json              # version = "17.0.0"
│   └── src/                      # App.tsx, components/, lib/
├── .github/workflows/
│   └── build-apk.yml             # Automated Android build & GitHub Release workflow
├── docs/                         # Additional documentation
└── .env.example                  # Environment configuration notes
```

---

## Getting Started

### Prerequisites

- **Android:** JDK 21 and Android SDK (configured via `ANDROID_SDK_ROOT` / `ANDROID_HOME`)
- **Web:** Node.js 18+ and npm

### Build Android App

```bash
# Compile and build debug APK
./gradlew :app:assembleDebug

# Run unit tests
./gradlew :app:testDebugUnitTest
```

### Run Web App

```bash
cd web
npm install
npm run dev
```

To create a production web build:

```bash
cd web
npm run build
```

---

## Automated Releases (GitHub Actions)

Pushing to any branch or creating a `v*` tag triggers `.github/workflows/build-apk.yml` (**Build & Release Dr Data v17.0.0**), which:

1. Reads `versionName` from `app/build.gradle.kts` (`17.0.0` → tag `v17.0.0`).
2. Builds the Android artifacts and generates `SHA256SUMS.txt`:
   - If `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` are configured under **Settings → Secrets and variables → Actions**, it builds and attaches a **signed release APK** (`Dr-Data-v17.0.0.apk`) and **AAB** (`Dr-Data-v17.0.0.aab`).
   - Otherwise, it builds and attaches an installable **debug APK** (`Dr-Data-v17.0.0-debug.apk`).
3. Uploads workflow artifacts and creates/updates the corresponding **GitHub Release**.

---

## Support

For help, feedback, or bug reports:

- **Email:** `juddynwobi@gmail.com`
- **Phone / WhatsApp / Telegram:** `07025070367`
