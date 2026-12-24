# KiloTube

A clean, lightweight, ad-free Android YouTube client built from scratch using **Kotlin + Jetpack Compose + Material 3 + Media3 (ExoPlayer) + NewPipeExtractor**, developed iteratively with an **Agile** sprint workflow.

> **Disclaimer:** This project is for educational and personal use only. It is not affiliated with or endorsed by Google or YouTube.

## Tech Stack
- **UI:** Kotlin, Jetpack Compose, Material 3 (Dynamic Color / Material You)
- **Navigation & Async:** Navigation Compose, Kotlin Coroutines
- **Image Loading:** Coil 3 (`coil-compose`, `coil-network-okhttp`)
- **Data Extraction:** [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) `v0.27.2` (via JitPack)
- **HTTP Client:** OkHttp `4.12.0`
- **Video / Audio Playback:** AndroidX Media3 ExoPlayer (`1.8.0`) — adaptive video+audio merge (`MergingMediaSource`) with automatic muxed fallback
- **Build:** AGP `8.13.2`, Kotlin `2.5.0`, Gradle `8.14.x`, `compileSdk 36`, `minSdk 26`

## Current Status — Sprint 1 (MVP Core)
- [x] **Home / Trending** feed with category filter chips (`Trending`, `Musik`, `Gaming`, `Tech`, `Podcast`)
- [x] **YouTube Search** with quick suggestion chips
- [x] **Media3 Player** with adaptive HD video + audio merging, automatic muxed fallback, quality picker (`ModalBottomSheet`), fullscreen landscape toggle, channel details, expandable description, and related videos

See [`PROJECT_NOTES.md`](PROJECT_NOTES.md) for the full Agile sprint backlog (Sprint 2: background play / `MediaSessionService` / PiP / gestures, Sprint 3: Room DB local history & subscriptions, Sprint 4: SponsorBlock / RYD / DeArrow / LRCLIB).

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
