# KiloTube — Android YouTube Client (Agile Blueprint)

Dibangun dari nol menggunakan pendekatan **Agile** (iterasi pendek, fitur utama jalan dulu di HP fisik).

## Device Target (Test)
- **Model:** POCO F4 (`22021211RG` / `munch`)
- **OS:** Android 16 (LineageOS 23.2, `arm64-v8a`)

## Tech Stack (Pilihan #1 — Native Android Modern)
- **Bahasa & UI:** Kotlin + Jetpack Compose + Material 3 (Dynamic Color / Material You)
- **Image Loader:** Coil 3 (`coil-compose` + `coil-network-okhttp`)
- **YouTube Data & Stream Extractor:** `NewPipeExtractor` (`com.github.TeamNewPipe:NewPipeExtractor:v0.27.2` via JitPack)
- **HTTP Client:** OkHttp (custom `Downloader` untuk NewPipeExtractor)
- **Video & Audio Player:** AndroidX Media3 / ExoPlayer (`MergingMediaSource` untuk 1080p+ adaptive video+audio, fallback muxed)
- **Navigasi & State:** Navigation Compose + ViewModel + StateFlow (Coroutines)
- **Desugaring:** `desugar_jdk_libs_nio` (agar API Java modern NewPipeExtractor aman di semua versi Android)

## Catatan Arsitektur & Tantangan
1. **Stream Adaptif (1080p+):** Di atas 720p, YouTube mengirim stream video dan audio secara terpisah — player wajib menggabungkannya dengan `MergingMediaSource` (atau fallback ke muxed video+audio bila stream adaptif tidak tersedia).
2. **Perubahan YouTube (throttling / signature / PO token):** Mengandalkan `NewPipeExtractor` supaya cukup update versi dependency ketika komunitas merilis patch.
3. **Inisialisasi NewPipeExtractor:** Cukup sekali di `Application.onCreate()` dengan custom `OkHttpDownloader` + `Localization("ID", "id")` / `ContentCountry("ID")`.
4. **Distribusi:** Khusus belajar / pemakaian pribadi / open-source (tidak untuk Google Play Store).

---

## Backlog Agile (Sprint Roadmap)

### Sprint 0 — Foundation & Toolchain
- [x] Siapkan JDK 21, Gradle 8.14.9, & Android SDK API 36 lokal tanpa merusak sistem
- [x] Catat blueprint & backlog (`PROJECT_NOTES.md`)
- [x] Scaffold proyek Gradle + Kotlin `2.5.0` + AGP `8.13.2` + Compose BOM `2026.02.01` + Material 3

### Sprint 1 — MVP Core (Target: Jalan di HP!)
- [x] Layer data: `OkHttpDownloader` + `YouTubeRepository` (Trending, Search, Stream Details via `NewPipeExtractor v0.27.2`)
- [x] Layar **Home / Trending** dengan thumbnail Coil 3, judul, channel, durasi, views, & chip kategori
- [x] Layar **Search** (query YouTube + chip saran cepat)
- [x] Layar **Player**: Media3 / ExoPlayer memutar video + audio (adaptive merge + fallback muxed), kontrol play/pause/seek, fullscreen toggle, pilih kualitas dasar, detail video & daftar *Up Next / Related*
- [x] Build `app-debug.apk` (25 MB, `BUILD SUCCESSFUL`) → `adb install` ke POCO F4 (`Success`)
- [x] Fix HTTP 403 pada video reguler (`/videoplayback`) via `youtubePlaybackInterceptor` (`rn`, `range` query param, VisionOS/Web headers & UA, `TE: trailers`, POST 2-byte sentinel `{0x78, 0x00}`) + fallback muxed/HLS

### Sprint 2 — Akun (Login, Logout & Home Personal)
- [x] `SessionManager`: penyimpanan cookie lokal terenkripsi via **Android Keystore AES-256-GCM** + `SAPISIDHASH` header builder + **Logout** bersih
- [x] `InnerTubeClient`: ambil profil akun (`account_menu`) & feed **Home personal (`FEwhat_to_watch`)** tanpa iklan/Shorts
- [x] `LoginScreen`: WebView login resmi Google, auto-capture sesi saat tiba di `youtube.com`
- [x] `HomeScreen`: tombol Login / avatar akun di TopBar, bottom sheet profil (Ganti Akun & Logout), chip **Untuk Kamu** otomatis aktif saat login

### Sprint 3 — Gabungan YouTube + YouTube Music (1 APK)
- [x] Bottom Navigation terpadu (`Beranda` | `Musik` | `Cari`) dengan sesi akun yang sama
- [x] `YouTubeMusicRepository`: cari lagu via `MUSIC_SONGS` (`music.youtube.com`), stream audio-only hemat kuota, & **lirik sync LRCLIB**
- [x] `MusicPlayerController` + `MusicPlaybackService` (`MediaSessionService`): background play, kontrol notifikasi/lockscreen, shuffle, repeat, auto-next, otomatis jeda saat putar video
- [x] `MusicMiniPlayer` (docked di atas nav bar) + `FullMusicPlayerSheet` (blur artwork, tab Sampul / Lirik sync tap-to-seek, slider, sheet Antrean)
- [x] Upgrade **Better Lyrics** (`lyrics-api.boidu.dev/getLyrics` — parser TTML word-by-word + smooth 60ms ticker + highlight per kata + badge sumber, fallback otomatis ke LRCLIB)

### Sprint 4 — Download Offline ala Spotify (Opt-in)
- [x] `OfflineMusicManager`: chunked download 4 MB via `playbackClient` (anti-throttle & anti-403) + progress real-time + simpan audio, sampul, & lirik Better Lyrics/LRCLIB di `filesDir/offline_music/`
- [x] Auto-offline playback di `MusicPlayerController` (0 KB kuota, jalan di mode pesawat)
- [x] Tombol Download/Hapus di tiap baris lagu & Full Player + label **`Offline • 0 KB kuota`**
- [x] Chip **`Tersimpan (N)`** di tab `Musik` dengan total MB terpakai, hapus satuan, & dialog hapus semua

### Sprint 5 — Full YouTube Polish + Top Pill Navigation
- [x] Hapus bottom nav bar → ganti **`ModePillSwitcher`** (`Video` | `Musik`) compact di `TopAppBar`
- [x] **Paket A (Player):** Subtitle / CC (`SingleSampleMediaSource` + picker bahasa), Playback Speed (`0.5x–2.0x`), Double-tap seek ±10s, Fullscreen swipe Brightness/Volume (auto-reset), Auto-PiP & tombol PiP, toggle **`BG Audio`**
- [x] **Paket B (Sosial & Jelajah):** **Live Chat** di livestream (ikut sesi login Google), **Komentar** (pinned, hearted, badge creator, reply count), **Halaman Channel** (banner, avatar, verified, sub count, deskripsi, video terbaru)
- [x] **Paket C (Integrasi):** **SponsorBlock** auto-skip + toast, **Return YouTube Dislike**, & **Deep Link / Share Intent** (`youtube.com`, `youtu.be`, `music.youtube.com`, `shorts`)

### Sprint 6 — Reactive Keep-Alive Feed & Manual Refresh
- [x] `FeedStore` (`StateFlow` singleton): cache feed **Video** & **Musik** per kategori/mood + posisi scroll agar kembali dari Player/Channel/Search instan tanpa re-fetch
- [x] Refresh manual lewat **pull-to-refresh** (`PullToRefreshBox` Material 3) atau **tap logo / tab aktif** di TopAppBar (+ auto-scroll ke atas)
- [x] Fix **original audio track** (`AudioTrackType.ORIGINAL` prioritas utama dibanding auto-dubbed) + **Audio Track Picker** di player (muncul jika >1 bahasa)
- [x] Fix **deskripsi, komentar, & bio channel** dari tag HTML mentah (`HtmlCompat.fromHtml`)
- [x] **Infinite scroll pagination** di semua feed (`Untuk Kamu` via InnerTube `continuationToken`, `Trending`, kategori video, & tab `Musik` via NewPipeExtractor `nextPage`) + dedup & spinner bawah

### Sprint 7 — Custom Loading Animation & Persistent Video Mini-Player
- [x] `VideoStageLoader` (pulsing halo + equalizer wave bars) & `VideoDetailSkeleton` (shimmer skeleton judul, channel, chips, deskripsi, & related videos)
- [x] `VideoPlayerController` singleton + `PlayerScreen` sebagai overlay persistent di atas `NavHost` (Home/Musik/Search tidak pernah hancur/refresh saat buka video)
- [x] `VideoMiniPlayer`: tekan Back/panah bawah mengecilkan video ke mini-player bawah (thumbnail, progress bar, Play/Pause, Close `X`); tap untuk kembali ke frame yang sama secara instan!

### Sprint 8 — Playback Stability, Keep-Screen-On & Player UI/UX Polish
- [x] `YoutubeChunkedDataSource` (9.5 MB chunk loop, transparan `clen`) + `retryOnConnectionFailure` → anti-throttle, anti-buffer, anti-403 mid-stream
- [x] `DefaultLoadControl` lega (`25s–90s` video, `20s–60s` musik) + `C.WAKE_MODE_NETWORK` + `MergingMediaSource(false, ...)` → bebas audio pecah/crackle
- [x] Auto-re-extract 1x dengan URL segar saat `Source error` sambil mempertahankan `positionMs`
- [x] `keepScreenOn` + `FLAG_KEEP_SCREEN_ON` selama video diputar/buffer
- [x] Redesign UI/UX Player: top overlay auto-hide sinkron `PlayerView` + scrim gelap, **Creator Card**, **`ActionPill`** seragam, kartu **Deskripsi** `animateContentSize()`
- [ ] *Background playback* dengan `MediaSessionService` + notifikasi kontrol media
- [ ] *Picture-in-Picture (PiP)* otomatis saat keluar layar player
- [ ] Gesture player (double-tap seek ±10s, swipe volume/brightness)
- [ ] Mini-player yang tetap jalan saat browsing

### Sprint 3 — Data Lokal (Tanpa Login Google)
- [ ] Room DB: History tontonan, Subscriptions / Bookmark channel lokal, Playlist lokal
- [ ] DataStore: preferensi kualitas default, tema gelap/dinamis, negara konten
- [ ] Import subscription dari Google Takeout / NewPipe JSON

### Sprint 4 — Ekosistem API Publik (Bonus)
- [ ] SponsorBlock API (auto-skip sponsor, intro, outro)
- [ ] Return YouTube Dislike API
- [ ] DeArrow API (judul & thumbnail anti-clickbait)
- [ ] Mode Audio / Musik + LRCLIB (lirik tersinkronisasi)
