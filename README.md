# Wristify — Native Wear OS App (Kotlin + Jetpack Compose)

A real native Wear OS smartwatch app:
- **Watch Audio (100% phone-free):** Scans and plays MP3/WAV/M4A files stored on the watch using **Media3 ExoPlayer**.
- **Spotify Connect Remote (Premium):** OAuth 2.0 PKCE login using the watch's web browser (`wristify://callback`), browse playlists, Play/Pause/Next/Prev, and volume control on active Spotify devices via the Spotify Web API.
- **Circular Wear OS UI:** Built with **Jetpack Compose for Wear OS** (`ScalingLazyColumn`, circular progress ring, `TimeText`).

## Build a Real `.apk` With NO PC (GitHub Actions)

1. Create a free repository on [github.com](https://github.com) from your phone.
2. Upload the contents of this zip (make sure `.github/workflows/build-apk.yml` is included).
3. *(Optional for Spotify Connect)* Create an app in the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard) and add `wristify://callback` under **Redirect URIs**. A Client ID is public; never enter or share a Client Secret.
4. Open the **Actions** tab in your GitHub repo → **Build Wear OS APK** → when it finishes (~3 min), download `Wristify-WearOS-debug-apk` (`app-debug.apk`).
5. Install `app-debug.apk` on your Wear OS watch using **Wear Installer 2** or **Bugjaeger** on your Android phone. Start Spotify sign-in from the **Spotify Connect** screen on the watch.

## Build on a PC (Android Studio)

Open this folder in **Android Studio**, let Gradle sync, and click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
