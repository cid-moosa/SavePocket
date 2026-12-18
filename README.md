# SavePocket

SavePocket is an offline-first Android media downloader, FFmpeg converter, and media player built with **Kotlin** and **Jetpack Compose (Material 3)**. Everything runs 100% on-device with no companion server required.

## Features

- **Universal Link Support & Inline Validation**: Paste or share links from YouTube (videos, Shorts, playlists with `&list=`) and 1,000+ `yt-dlp`-supported platforms, with real-time inline valid/invalid URL feedback (`MediaLinkParser` + `MediaMetadataExtractor`).
- **On-Device Download Engine (`yt-dlp` + `aria2c`)**: Powered by `youtubedl-android` inside `WorkManager` foreground services (`MediaPipelineWorker`), featuring monotonic progress tracking, pause/resume, queue management, SponsorBlock, subtitles, chapter embedding/splitting, clip ranges, and speed/fragment controls.
- **Automated Session Cookies**: Embedded `WebView` sign-in (`InAppAuthSheet`) paired with `CookieSyncManager` to sync cookies into app-private storage automatically when needed—no manual cookie file management.
- **FFmpeg Remux & Transcode**: Built-in `FFmpegConfigScreen` supporting fast lossless remuxing (`-c copy`) and re-encoding (`H.264`, `H.265`, `VP9`, `AV1`, `AAC`, `MP3`, `Opus`, `FLAC`) with container/codec validation, CRF quality/speed presets, resolution caps, and live CLI command previews.
- **Internal & External Playback**: Built-in **Media3 ExoPlayer** sheet (`TextureView` video rendering, audio artwork mode, seek/10s skip, `1x–2x` playback speed) plus 1-tap launch into external players (`ACTION_VIEW` with `FileProvider`) and system Share.
- **Best-Network Routing**: Automatically uses Wi-Fi when available and falls back seamlessly to mobile data without blocking downloads, showing live network transport badges.
- **Fresh-Start Setup & Storage Access Framework**: First-launch onboarding dialog (`FreshStartSetupDialog`) to pick preset folders or any device folder via SAF (`OpenDocumentTree` with persistent URI permissions).
- **Full Theme Customization & Reset**: Customize Dark/Light/Auto mode, 10+ Accent Colors (+ custom hue/richness slider), independent Button Colors (+ custom hue slider), 8 Background Themes (+ custom tint), and 4 Card Surface Styles, plus a confirmed **Reset All Settings** option in Settings.

## Tech Stack

- **UI**: Jetpack Compose, Material 3, Navigation Compose, Coil
- **Async & Background**: Kotlin Coroutines/Flow, AndroidX WorkManager (`dataSync` foreground service)
- **Persistence**: Room (`SavePocketDatabase`, v3 schema with migrations), Jetpack DataStore Preferences
- **Media Engines**: `youtubedl-android` (`library`, `ffmpeg`, `aria2c`), AndroidX Media3 (`ExoPlayer`, `PlayerView`)

## Project Structure

- `app/src/main/java/com/example/data/` — Room entities/DAOs, repositories, `MediaLinkParser`, `YtDlpOptions`, `FfmpegOptions`
- `app/src/main/java/com/example/engine/` — `DownloadOrchestrator`, `MediaPipelineWorker`, `MediaMetadataExtractor`, `StorageExporter`, `CookieSyncManager`, `EngineInitializer`, `EngineUpdateWorker`
- `app/src/main/java/com/example/ui/` — `SavePocketViewModel`, `SavePocketApp`, screens (`HomeScreen`, `DownloadsScreen`, `FfmpegConfigScreen`, `SettingsScreen`), components, and Material 3 themes
- `app/src/test/java/com/example/` — Unit and Robolectric Compose UI tests

## Building & Testing

### Prerequisites
- JDK 17+
- Android SDK (`compileSdk = 36`, `minSdk = 24`, `targetSdk = 36`)
- Configure `local.properties` (excluded from Git) with `sdk.dir=...`

### Gradle Commands

```bash
# Run all unit & Robolectric Compose UI tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Run Android Lint
./gradlew :app:lintDebug
```

On Windows, use `.\gradlew.bat` in place of `./gradlew`.
