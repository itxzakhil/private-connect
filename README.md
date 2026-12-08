# PrivateConnect

> **Chat Freely. Stay Private.**

Privacy-first Android messaging application built with Kotlin, Jetpack Compose, Google-only Sign-In, Firebase Cloud Firestore, and client-side End-to-End Encryption (P-256 ECDH + HKDF-SHA256 + AES-256-GCM).

---

## Direct App Download (Android APK)

[![Download PrivateConnect APK](https://img.shields.io/badge/Download_APK-PrivateConnect.apk_(26.8_MB)-36D9FF?style=for-the-badge&logo=android&logoColor=white)](downloads/PrivateConnect.apk?raw=true)

- **1-Click Direct Download:** [**Download `PrivateConnect.apk`**](downloads/PrivateConnect.apk?raw=true)
- **APK File Page (GitHub Raw Download):** [`downloads/PrivateConnect.apk`](downloads/PrivateConnect.apk)

> Both links above work automatically on any GitHub repository name or branch without 404 errors. An automated workflow ([`.github/workflows/android-apk-release.yml`](.github/workflows/android-apk-release.yml)) is also included to build fresh APKs under **Actions** and **Releases** on future pushes.

### How to Install on Android

1. Tap [**Download `PrivateConnect.apk`**](downloads/PrivateConnect.apk?raw=true) on your Android device (Android 7.0 / API 24 or higher).
2. Open the downloaded `.apk` file from your browser or **Downloads** folder.
3. If prompted, tap **Settings -> Allow from this source** (*Install unknown apps*) and confirm **Install**.
4. Open **PrivateConnect** and tap **Continue with Google** to claim your private `@username` and `PC-XXXXXX` identity.

### Optional: GitHub Pages Download Landing Page

A Glassmorphism download landing page is included in [`docs/index.html`](docs/index.html):

1. Open your repository **Settings -> Pages**.
2. Set **Source** to **Deploy from a branch**, choose your default branch and folder **`/docs`**, then click **Save**.
3. Your shareable download page (`https://<username>.github.io/<repo>/`) will provide a 1-click APK download button linked directly to `downloads/PrivateConnect.apk`.

---

## Core Privacy & Features

- **Google-Only Sign-In:** Authentic Google OAuth / Credential Manager login with zero phone numbers or password logins.
- **Hidden Personal Identity:** Gmail addresses are stored strictly in owner-only `/users/{uid}` documents and are never visible to other users.
- **Username & Private ID Discovery:** Search and connect exclusively via `@username`, `PC-XXXXXX` Private ID, or QR code.
- **Client-Side E2EE:** Messages and attachments are encrypted on-device with ephemeral P-256 ECDH key agreement, HKDF-SHA256, and AES-256-GCM.
- **Messaging, Statuses & Calls:** Direct & group chats, 24-hour status updates, safety number verification, App Lock PIN, and Firestore call signaling + call history.

---

## Building Locally from Source

```bash
# 1. Decode the included debug keystore (matches registered Firebase SHA-1)
base64 -d debug.keystore.base64 > debug.keystore

# 2. Build the installable APK and refresh downloads/PrivateConnect.apk
./gradlew assembleDebug syncGithubApk
```
