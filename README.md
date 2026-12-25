# FekaTube

A clean, lightweight, ad-free Android YouTube client *(formerly KiloTube)* built with **Kotlin + Jetpack Compose + Material 3 + Media3 (ExoPlayer) + NewPipeExtractor + InnerTube**.

> **Disclaimer:** This project is for educational and personal use only. It is not affiliated with or endorsed by Google or YouTube.

## Tech Stack
- **UI:** Kotlin, Jetpack Compose, Material 3 (System / Dark / OLED `#000000` / Light themes)
- **Motion:** Unified `CubicBezierEasing` system ([`KiloMotion.kt`](app/src/main/java/com/kilotube/app/ui/theme/KiloMotion.kt)) + toggleable hardware **GPU Motion Blur** (Android 12+ `RenderEffect`)
- **Navigation & Async:** Navigation Compose, Kotlin Coroutines
- **Image Loading:** Coil 3 (`coil-compose`, `coil-network-okhttp`)
- **Data Extraction:** [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) `v0.27.2` + authenticated YouTube **InnerTube API**
- **HTTP Client:** OkHttp `4.12.0`
- **Playback:** AndroidX Media3 ExoPlayer (`1.8.0`) — adaptive HD video+audio merge (`MergingMediaSource`), chunked anti-buffering DataSource, muxed/HLS fallback, native `Equalizer` & `LoudnessEnhancer`
- **Build:** AGP `8.13.2`, Kotlin `2.5.0`, Gradle `8.14.x`, `compileSdk 36`, `minSdk 26`

## Key Features
- **Algorithmic Home Feeds**: `For You` (`FEwhat_to_watch`), `Trending` (non-live popular VODs), **`Live`** with **`Subscribe`** (`FEsubscriptions`) & **`Random`** (`UC4R8DWoMoI7CAwX8_LjQHig`) modes, **`New to you`** off-algorithm discovery tab, plus `Music`, `Gaming`, `Tech`, and `Podcast` hubs.
- **Shorts (Interactive & Lightweight)**: Personalized `FEwhat_to_watch` reel shelves + rotating fallback pool with seen-URL dedup, `64 MB` cache & prefetch, `RESIZE_MODE_FIT`, isolated progress bar, double-tap Like, Comments sheet with composer, and Save to Playlist.
- **Full-Featured Video Player**:
  - **Ambient Mode** (tiny `12×7` bitmap color wash, ~336 bytes RAM)
  - **Video Chapters** (seekbar boundary ticks, live chapter label, chapter jump sheet)
  - **Player Controls & Gestures**: hold `2.0x` speed boost, cumulative double-tap seek, horizontal swipe-to-seek, vertical swipe fullscreen/minimize, pinch-to-zoom, Loop, Sleep Timer, Queue/Shuffle/Auto-Play Next, Resume Position
  - **PiP `RemoteAction` Controls (`-10s`, Play/Pause, `+10s`)** & toggleable **Auto-PiP**
  - **Audio Equalizer & Loudness Boost** (`Normal`, `Bass`, `Vokal`, `Treble`, `Podcast` + `+3/+6/+9 dB`)
  - **SponsorBlock** with per-category toggles & **Subtitle Styling** (size & background opacity)
  - **Interactive Like/Dislike, Subscribe, Comment Posting**, Return YouTube Dislike, and flicker-free **Live Chat** (`TextureView` + keep-alive)
  - **Offline Downloads** (`Downloads/FekaTube/`) with in-app **Offline** tab for playback & deletion
- **Account-Linked Library & Channel Pages**:
  - Full playlist CRUD (`History`, `Watch Later`, `Liked`, `Playlists`, `Subscriptions`, `Offline`)
  - **Channel tabs**: `Videos` | `Shorts` | `Live`
  - **Subscribed Live Alerts**: zero-dependency `JobScheduler` (`LiveAlertJobService`) checking every 30 minutes
- **Multi-Language (`ID` / `EN` / `JA`)**: live switching without app restart
- **Smart Search**: debounced YouTube autocomplete, local search history, and duration/live filter chips
- **Security**: Google WebView login with local **Android Keystore AES-256-GCM** encrypted session storage

## Build from Source
1. Install **JDK 21**, **Gradle 8.14+**, and **Android SDK API 36** (`platform-tools`, `platforms;android-36`, `build-tools;36.0.0`).
2. Create `local.properties` pointing to your Android SDK:
   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```
3. Build the debug APK:
   ```bash
   gradle assembleDebug
   ```
4. Install to a connected device:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
