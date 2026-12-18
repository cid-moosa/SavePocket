# SavePocket

**Save videos and music straight to your Android phone for offline viewing—100% on-device, private, and customizable.**

[![Latest Release](https://img.shields.io/github/v/release/cid-moosa/SavePocket?label=Download%20APK&color=brightgreen)](https://github.com/cid-moosa/SavePocket/releases/latest)
[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

---

## Quick Download (Android APK)

Want to install SavePocket right away without building from source?

1. Go to the **[Latest Release](https://github.com/cid-moosa/SavePocket/releases/latest)** page and tap **`SavePocket-v1.0.0.apk`** to download it.
2. Open the downloaded `.apk` file on your Android phone (allow *"Install from this source"* if prompted).
3. Launch **SavePocket** and pick your preferred download folder & theme in the Fresh Start setup.

> **Requirements:** Android 7.0 (API 24) or newer. Works completely offline after saving—no server or account required.

---

## What SavePocket Can Do

- **Download from Anywhere**: Paste or share links from YouTube (videos, Shorts, and playlists) as well as 1,000+ other video/music sites supported by `yt-dlp`. An inline indicator immediately tells you whether a link is valid or invalid before you download.
- **Pick Your Quality or Audio Only**: Save in **4K**, **1080p HD**, **720p Data Saver**, **480p**, or extract **Audio Only** (`MP3`, `M4A`, `OPUS`, `FLAC`, `WAV`, `AAC`, `OGG`).
- **Built-in FFmpeg Converter**: Convert or fast-remux videos (`MP4`, `MOV`, `MKV`, `WEBM`, `M4A`, `MP3`) without leaving duplicate files behind. Use simple one-tap presets or fine-tune codecs, CRF quality, speed, resolution cap, and custom CLI flags.
- **Play Inside or Outside the App**: Watch or listen offline with the built-in **Media3 ExoPlayer** (with seek bar, 10s skip, and `1x–2x` playback speed), or tap **External** to open directly in VLC, MX Player, or your phone's default player.
- **Smart Network Routing**: Automatically uses **Wi-Fi** whenever connected and falls back smoothly to mobile data when Wi-Fi is off—never getting stuck waiting if you switch networks.
- **Seamless Protected Link Sign-In**: Need to download an age-restricted or member video? Toggle **Use Browser Cookies** and sign in right inside the app—SavePocket syncs session cookies privately with zero manual file setup.
- **Make Every Color Yours**: Customize **Dark / Light / Auto**, **10+ Accent Colors** (+ custom hue slider), **Independent Button Colors** (+ custom hue slider), **8 Background Themes** (+ custom tint), and **4 Card Surface Styles**, with a safe **Reset All Settings** button at the bottom of Settings.

---

## Inside the App

| Tab | What You Do There |
|---|---|
| **Home** | Paste or share any link, check instant link validation, pick video/audio quality, configure `yt-dlp` or FFmpeg options, and start saving. |
| **Downloads** | Watch live monotonic progress with speed & ETA, pause/resume/cancel queued items, filter/search saved files, play in-app or externally, and convert existing downloads. |
| **Settings** | Customize accent/button/background/card themes, switch default player mode, pick any phone folder via Storage Access Framework, update the `yt-dlp` engine, or reset settings to defaults. |

---

## Privacy & Security

- **100% On-Device**: All downloading (`yt-dlp` + `aria2c`) and conversion (`FFmpeg`) happen directly on your phone. Nothing is sent to an external server.
- **Private Cookie Storage**: In-app WebView login cookies stay inside app-private storage (`filesDir/ytdlp/cookies.txt`).
- See [SECURITY.md](SECURITY.md) for more details or to report a vulnerability.

---

## For Developers (Build & Test)

<details>
<summary>Tech stack, project layout, and Gradle commands</summary>

### Tech Stack
- **Language & UI**: Kotlin, Jetpack Compose, Material 3, Navigation Compose, Coil
- **Background & Storage**: AndroidX WorkManager (`dataSync` foreground service), Room (v3 schema with non-destructive migrations), DataStore Preferences, Storage Access Framework (`DocumentFile` / `MediaStore`)
- **Media Engines**: `youtubedl-android` (`library`, `ffmpeg`, `aria2c`), AndroidX Media3 (`ExoPlayer`, `PlayerView`)

### Project Layout
- `app/src/main/java/com/example/data/` — Room database/entities/DAOs, repositories, `MediaLinkParser`, `YtDlpOptions`, `FfmpegOptions`
- `app/src/main/java/com/example/engine/` — `DownloadOrchestrator`, `MediaPipelineWorker`, `MediaMetadataExtractor`, `StorageExporter`, `CookieSyncManager`, `EngineInitializer`, `EngineUpdateWorker`
- `app/src/main/java/com/example/ui/` — `SavePocketViewModel`, `SavePocketApp`, screens (`HomeScreen`, `DownloadsScreen`, `FfmpegConfigScreen`, `SettingsScreen`), UI components, and dynamic Material 3 theme
- `app/src/test/java/com/example/` — Unit tests & Robolectric Compose UI tests

### Build Commands
Prerequisites: **JDK 17+**, **Android SDK** (`compileSdk = 36`, `minSdk = 24`, `targetSdk = 36`), and `local.properties` (`sdk.dir=...`).

```bash
# Run unit & Robolectric Compose UI tests
./gradlew :app:testDebugUnitTest

# Run Android Lint
./gradlew :app:lintDebug

# Build the debug APK
./gradlew :app:assembleDebug
```

On Windows, use `.\gradlew.bat` instead of `./gradlew`.

</details>

---

## Contributing & License

- Contributions are welcome—check out [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.
- Licensed under the [MIT License](LICENSE).
