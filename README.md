# PrivateConnect

> **Chat Freely. Stay Private.**

Privacy-first Android messaging application built with Kotlin, Jetpack Compose, Google-only Sign-In, Firebase Cloud Firestore, and client-side End-to-End Encryption (P-256 ECDH + HKDF-SHA256 + AES-256-GCM).

---

## Direct App Download (Android APK)

[![Download PrivateConnect APK](https://img.shields.io/badge/Download_APK-PrivateConnect.apk-36D9FF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/OWNER/REPO/releases/latest/download/PrivateConnect.apk)

- **Direct APK Link:** [`https://github.com/OWNER/REPO/releases/latest/download/PrivateConnect.apk`](https://github.com/OWNER/REPO/releases/latest/download/PrivateConnect.apk)
- **All Releases:** Open the **Releases** tab on the right side of this GitHub repository and tap **`PrivateConnect.apk`**.

> **Automatic Build & Release:** Pushing this repository to GitHub automatically triggers [`.github/workflows/android-apk-release.yml`](.github/workflows/android-apk-release.yml), which builds `PrivateConnect.apk`, attaches it to the `latest` Release, and updates the `OWNER/REPO` download button above to point directly to your repository. You can also trigger a build manually anytime from **Actions -> Build & Publish Direct APK -> Run workflow**.

### How to Install on Android

1. Download **`PrivateConnect.apk`** on your Android device (Android 7.0 / API 24 or higher).
2. Open the downloaded APK file from your browser or Downloads folder.
3. If prompted, tap **Settings -> Allow from this source** ("Install unknown apps") and confirm **Install**.
4. Open **PrivateConnect** and tap **Continue with Google** to create or restore your private `@username` and `PC-XXXXXX` identity.

### Optional: GitHub Pages Download Landing Page

A Glassmorphism download landing page is included in [`docs/index.html`](docs/index.html):

1. Open your repository **Settings -> Pages**.
2. Set **Source** to **Deploy from a branch**, select **`main`** and folder **`/docs`**, then click **Save**.
3. Your shareable download page (`https://<username>.github.io/<repo>/`) will automatically serve a 1-click download button linked to your latest `PrivateConnect.apk` release.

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

# 2. Build the installable APK
./gradlew assembleDebug
```

The compiled APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.
