package com.kilotube.app.data

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.Localization

enum class AppLanguage(val code: String, val nativeName: String, val shortLabel: String) {
    INDONESIAN("id", "Bahasa Indonesia", "ID"),
    ENGLISH("en", "English", "EN"),
    JAPANESE("ja", "日本語", "JA");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: INDONESIAN
    }
}

data class AppStrings(
    // Common
    val back: String,
    val cancel: String,
    val save: String,
    val create: String,
    val delete: String,
    val retry: String,
    val close: String,
    val refresh: String,
    val language: String,
    val chooseLanguage: String,
    val appSettings: String,
    // Mode & Home
    val tabVideo: String,
    val tabShorts: String,
    val searchVideos: String,
    val library: String,
    val login: String,
    val logout: String,
    val switchAccount: String,
    val relogin: String,
    val connectedEncrypted: String,
    val openAccountLibrary: String,
    val loadingCategory: String,
    val loadFailedTitle: String,
    // Home Categories
    val catForYou: String,
    val catTrending: String,
    val catLive: String,
    val catMusic: String,
    val catGaming: String,
    val catTech: String,
    val catPodcast: String,
    // Library
    val connectedToLibrary: String,
    val libHistory: String,
    val libWatchLater: String,
    val libLiked: String,
    val libPlaylists: String,
    val libSubscriptions: String,
    val newPlaylist: String,
    val createNewPlaylist: String,
    val editPlaylist: String,
    val editNamePrivacy: String,
    val deletePlaylist: String,
    val deletePlaylistTitle: String,
    val deletePlaylistBodyPrefix: String,
    val deletePlaylistBodySuffix: String,
    val playlistName: String,
    val playlistDescOptional: String,
    val privacy: String,
    val privacyPrivate: String,
    val privacyUnlisted: String,
    val privacyPublic: String,
    val emptyLibraryPrefix: String,
    val emptyPlaylistHint: String,
    val pullToRefreshHint: String,
    val emptyPlaylistBadge: String,
    val saveToPlaylist: String,
    val removeFromPlaylist: String,
    val saveToOtherPlaylist: String,
    val createAndSave: String,
    val loadingPlaylists: String,
    val loginLibraryTitle: String,
    val loginLibraryDesc: String,
    val loginGoogle: String,
    val playlistCreated: String,
    val playlistUpdated: String,
    val playlistDeleted: String,
    val videoRemoved: String,
    val videoCountSuffix: String,
    // Player & MiniPlayer
    val play: String,
    val pause: String,
    val preparing: String,
    val playingVideo: String,
    val comments: String,
    val saveAction: String,
    val bgAudio: String,
    val liveChat: String,
    val description: String,
    val upNext: String,
    val playerSettings: String,
    val quality: String,
    val playbackSpeed: String,
    val subtitles: String,
    val audioTrack: String,
    val bgAudioTitle: String,
    val bgAudioDesc: String,
    val pipTitle: String,
    val open: String,
    val off: String,
    val unavailable: String,
    val normalSpeed: String,
    // Membership
    val memberBadge: String,
    val membersOnlyTitle: String,
    val membersOnlyNotJoinedDesc: String,
    val membersOnlyLoginDesc: String,
    val joinOnYouTube: String,
    val openInYouTube: String,
    val checkAgain: String,
    val memberAccessActive: String
)

private val ID_STRINGS = AppStrings(
    back = "Kembali",
    cancel = "Batal",
    save = "Simpan",
    create = "Buat",
    delete = "Hapus",
    retry = "Coba lagi",
    close = "Tutup",
    refresh = "Muat ulang",
    language = "Bahasa",
    chooseLanguage = "Pilih Bahasa Aplikasi",
    appSettings = "Pengaturan Aplikasi",
    tabVideo = "Video",
    tabShorts = "Shorts",
    searchVideos = "Cari video",
    library = "Library",
    login = "Login",
    logout = "Logout",
    switchAccount = "Login ulang / Ganti akun",
    relogin = "Login ulang",
    connectedEncrypted = "Tersambung • Sesi terenkripsi lokal",
    openAccountLibrary = "Buka Library Akun",
    loadingCategory = "Memuat",
    loadFailedTitle = "Waduh, gagal memuat video",
    catForYou = "Untuk Kamu",
    catTrending = "Trending",
    catLive = "Live",
    catMusic = "Musik",
    catGaming = "Gaming",
    catTech = "Teknologi",
    catPodcast = "Podcast",
    connectedToLibrary = "Tersambung ke Library YouTube",
    libHistory = "Riwayat",
    libWatchLater = "Tonton Nanti",
    libLiked = "Disukai",
    libPlaylists = "Playlist",
    libSubscriptions = "Subscription",
    newPlaylist = "Playlist Baru",
    createNewPlaylist = "Buat Playlist Baru",
    editPlaylist = "Edit Playlist",
    editNamePrivacy = "Edit nama & privasi",
    deletePlaylist = "Hapus playlist",
    deletePlaylistTitle = "Hapus Playlist?",
    deletePlaylistBodyPrefix = "Playlist \"",
    deletePlaylistBodySuffix = "\" akan dihapus permanen dari akun YouTube kamu.",
    playlistName = "Nama playlist",
    playlistDescOptional = "Deskripsi (opsional)",
    privacy = "Privasi",
    privacyPrivate = "Pribadi",
    privacyUnlisted = "Tidak publik",
    privacyPublic = "Publik",
    emptyLibraryPrefix = "Belum ada item di",
    emptyPlaylistHint = "Tekan \"Playlist Baru\" untuk membuat playlist pertama kamu.",
    pullToRefreshHint = "Tarik ke bawah untuk menyegarkan dari akun YouTube kamu.",
    emptyPlaylistBadge = "Kosong",
    saveToPlaylist = "Simpan ke Playlist",
    removeFromPlaylist = "Hapus dari playlist",
    saveToOtherPlaylist = "Simpan ke playlist lain...",
    createAndSave = "Buat & Simpan",
    loadingPlaylists = "Memuat daftar playlist...",
    loginLibraryTitle = "Library Akun YouTube",
    loginLibraryDesc = "Login dengan akun Google / YouTube kamu untuk menyinkronkan Riwayat tontonan, Tonton Nanti, Video Disukai, Playlist, dan Subscription.",
    loginGoogle = "Login Akun Google",
    playlistCreated = "berhasil dibuat",
    playlistUpdated = "Playlist diperbarui menjadi",
    playlistDeleted = "dihapus",
    videoRemoved = "Video dihapus",
    videoCountSuffix = "video",
    play = "Putar",
    pause = "Jeda",
    preparing = "Menyiapkan...",
    playingVideo = "Memutar video...",
    comments = "Komentar",
    saveAction = "Simpan",
    bgAudio = "Audio BG",
    liveChat = "Live Chat",
    description = "Deskripsi",
    upNext = "Berikutnya",
    playerSettings = "Pengaturan Player",
    quality = "Kualitas / Resolusi",
    playbackSpeed = "Kecepatan putar",
    subtitles = "Subtitle / Caption",
    audioTrack = "Trek audio",
    bgAudioTitle = "Audio latar belakang",
    bgAudioDesc = "Tetap putar suara saat keluar aplikasi",
    pipTitle = "Picture-in-Picture (PiP)",
    open = "Buka",
    off = "Nonaktif",
    unavailable = "Tidak tersedia",
    normalSpeed = "Normal (1.0x)",
    memberBadge = "MEMBER",
    membersOnlyTitle = "Video Khusus Member",
    membersOnlyNotJoinedDesc = "Akun kamu belum berlangganan membership channel ini. Gabung membership di YouTube untuk menonton video ini.",
    membersOnlyLoginDesc = "Login dengan akun Google yang berlangganan membership channel ini, atau buka langsung di YouTube.",
    joinOnYouTube = "Gabung di YouTube",
    openInYouTube = "Buka di YouTube",
    checkAgain = "Cek lagi",
    memberAccessActive = "Akses Member"
)

private val EN_STRINGS = AppStrings(
    back = "Back",
    cancel = "Cancel",
    save = "Save",
    create = "Create",
    delete = "Delete",
    retry = "Retry",
    close = "Close",
    refresh = "Refresh",
    language = "Language",
    chooseLanguage = "Choose App Language",
    appSettings = "App Settings",
    tabVideo = "Video",
    tabShorts = "Shorts",
    searchVideos = "Search videos",
    library = "Library",
    login = "Sign in",
    logout = "Sign out",
    switchAccount = "Re-login / Switch account",
    relogin = "Sign in again",
    connectedEncrypted = "Connected • Locally encrypted session",
    openAccountLibrary = "Open Account Library",
    loadingCategory = "Loading",
    loadFailedTitle = "Oops, failed to load videos",
    catForYou = "For You",
    catTrending = "Trending",
    catLive = "Live",
    catMusic = "Music",
    catGaming = "Gaming",
    catTech = "Tech",
    catPodcast = "Podcast",
    connectedToLibrary = "Connected to YouTube Library",
    libHistory = "History",
    libWatchLater = "Watch Later",
    libLiked = "Liked",
    libPlaylists = "Playlists",
    libSubscriptions = "Subscriptions",
    newPlaylist = "New Playlist",
    createNewPlaylist = "Create New Playlist",
    editPlaylist = "Edit Playlist",
    editNamePrivacy = "Edit name & privacy",
    deletePlaylist = "Delete playlist",
    deletePlaylistTitle = "Delete Playlist?",
    deletePlaylistBodyPrefix = "Playlist \"",
    deletePlaylistBodySuffix = "\" will be permanently deleted from your YouTube account.",
    playlistName = "Playlist name",
    playlistDescOptional = "Description (optional)",
    privacy = "Privacy",
    privacyPrivate = "Private",
    privacyUnlisted = "Unlisted",
    privacyPublic = "Public",
    emptyLibraryPrefix = "No items in",
    emptyPlaylistHint = "Tap \"New Playlist\" to create your first playlist.",
    pullToRefreshHint = "Pull down to refresh from your YouTube account.",
    emptyPlaylistBadge = "Empty",
    saveToPlaylist = "Save to Playlist",
    removeFromPlaylist = "Remove from playlist",
    saveToOtherPlaylist = "Save to another playlist...",
    createAndSave = "Create & Save",
    loadingPlaylists = "Loading playlists...",
    loginLibraryTitle = "YouTube Account Library",
    loginLibraryDesc = "Sign in with your Google / YouTube account to sync your Watch History, Watch Later, Liked Videos, Playlists, and Subscriptions.",
    loginGoogle = "Sign in with Google",
    playlistCreated = "created",
    playlistUpdated = "Playlist updated to",
    playlistDeleted = "deleted",
    videoRemoved = "Video removed",
    videoCountSuffix = "videos",
    play = "Play",
    pause = "Pause",
    preparing = "Preparing...",
    playingVideo = "Playing video...",
    comments = "Comments",
    saveAction = "Save",
    bgAudio = "BG Audio",
    liveChat = "Live Chat",
    description = "Description",
    upNext = "Up next",
    playerSettings = "Player Settings",
    quality = "Quality / Resolution",
    playbackSpeed = "Playback speed",
    subtitles = "Subtitles / Captions",
    audioTrack = "Audio track",
    bgAudioTitle = "Background audio",
    bgAudioDesc = "Keep playing audio when leaving app",
    pipTitle = "Picture-in-Picture (PiP)",
    open = "Open",
    off = "Off",
    unavailable = "Unavailable",
    normalSpeed = "Normal (1.0x)",
    memberBadge = "MEMBER",
    membersOnlyTitle = "Members-Only Video",
    membersOnlyNotJoinedDesc = "Your account does not have an active membership for this channel. Join on YouTube to watch this video.",
    membersOnlyLoginDesc = "Sign in with a Google account that has membership for this channel, or open directly in YouTube.",
    joinOnYouTube = "Join on YouTube",
    openInYouTube = "Open in YouTube",
    checkAgain = "Check again",
    memberAccessActive = "Member Access"
)

private val JA_STRINGS = AppStrings(
    back = "戻る",
    cancel = "キャンセル",
    save = "保存",
    create = "作成",
    delete = "削除",
    retry = "再試行",
    close = "閉じる",
    refresh = "更新",
    language = "言語",
    chooseLanguage = "アプリの言語を選択",
    appSettings = "アプリ設定",
    tabVideo = "動画",
    tabShorts = "ショート",
    searchVideos = "動画を検索",
    library = "ライブラリ",
    login = "ログイン",
    logout = "ログアウト",
    switchAccount = "再ログイン / アカウント切替",
    relogin = "再ログイン",
    connectedEncrypted = "接続済み • ローカル暗号化",
    openAccountLibrary = "ライブラリを開く",
    loadingCategory = "読み込み中",
    loadFailedTitle = "動画を読み込めませんでした",
    catForYou = "おすすめ",
    catTrending = "急上昇",
    catLive = "ライブ",
    catMusic = "音楽",
    catGaming = "ゲーム",
    catTech = "テクノロジー",
    catPodcast = "ポッドキャスト",
    connectedToLibrary = "YouTubeライブラリに同期済み",
    libHistory = "履歴",
    libWatchLater = "後で見る",
    libLiked = "高く評価",
    libPlaylists = "再生リスト",
    libSubscriptions = "登録チャンネル",
    newPlaylist = "新規リスト",
    createNewPlaylist = "再生リストを作成",
    editPlaylist = "再生リストを編集",
    editNamePrivacy = "名前と公開設定を編集",
    deletePlaylist = "再生リストを削除",
    deletePlaylistTitle = "再生リストを削除しますか？",
    deletePlaylistBodyPrefix = "再生リスト「",
    deletePlaylistBodySuffix = "」はYouTubeアカウントから完全に削除されます。",
    playlistName = "再生リスト名",
    playlistDescOptional = "説明（任意）",
    privacy = "公開設定",
    privacyPrivate = "非公開",
    privacyUnlisted = "限定公開",
    privacyPublic = "公開",
    emptyLibraryPrefix = "項目がありません:",
    emptyPlaylistHint = "「新規リスト」をタップして作成しましょう。",
    pullToRefreshHint = "下にスワイプして最新情報を取得します。",
    emptyPlaylistBadge = "空",
    saveToPlaylist = "再生リストに保存",
    removeFromPlaylist = "リストから削除",
    saveToOtherPlaylist = "別のリストに保存...",
    createAndSave = "作成して保存",
    loadingPlaylists = "再生リストを読み込み中...",
    loginLibraryTitle = "YouTubeライブラリ",
    loginLibraryDesc = "Google / YouTubeアカウントでログインすると、履歴・後で見る・高く評価した動画・再生リスト・登録チャンネルが同期されます。",
    loginGoogle = "Googleでログイン",
    playlistCreated = "を作成しました",
    playlistUpdated = "を更新しました:",
    playlistDeleted = "を削除しました",
    videoRemoved = "動画を削除しました",
    videoCountSuffix = "本",
    play = "再生",
    pause = "一時停止",
    preparing = "準備中...",
    playingVideo = "再生中...",
    comments = "コメント",
    saveAction = "保存",
    bgAudio = "BG再生",
    liveChat = "チャット",
    description = "概要",
    upNext = "次の動画",
    playerSettings = "プレーヤー設定",
    quality = "画質 / 解像度",
    playbackSpeed = "再生速度",
    subtitles = "字幕 / CC",
    audioTrack = "音声トラック",
    bgAudioTitle = "バックグラウンド再生",
    bgAudioDesc = "アプリを閉じても音声を再生",
    pipTitle = "ピクチャ イン ピクチャ (PiP)",
    open = "開く",
    off = "オフ",
    unavailable = "利用不可",
    normalSpeed = "標準 (1.0x)",
    memberBadge = "メンバー",
    membersOnlyTitle = "メンバー限定動画",
    membersOnlyNotJoinedDesc = "このチャンネルのメンバーシップにまだ加入していません。YouTubeでメンバーに参加すると視聴できます。",
    membersOnlyLoginDesc = "メンバーシップに加入済みのGoogleアカウントでログインするか、YouTubeで直接開いてください。",
    joinOnYouTube = "YouTubeで参加",
    openInYouTube = "YouTubeで開く",
    checkAgain = "再確認",
    memberAccessActive = "メンバー限定"
)

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.INDONESIAN -> ID_STRINGS
    AppLanguage.ENGLISH -> EN_STRINGS
    AppLanguage.JAPANESE -> JA_STRINGS
}

fun LibraryTab.localizedLabel(s: AppStrings): String = when (this) {
    LibraryTab.HISTORY -> s.libHistory
    LibraryTab.WATCH_LATER -> s.libWatchLater
    LibraryTab.LIKED -> s.libLiked
    LibraryTab.PLAYLISTS -> s.libPlaylists
    LibraryTab.SUBSCRIPTIONS -> s.libSubscriptions
    LibraryTab.DOWNLOADS -> "Offline"
}

fun PlaylistPrivacy.localizedLabel(s: AppStrings): String = when (this) {
    PlaylistPrivacy.PRIVATE -> s.privacyPrivate
    PlaylistPrivacy.UNLISTED -> s.privacyUnlisted
    PlaylistPrivacy.PUBLIC -> s.privacyPublic
}

fun homeCategoryLabel(categoryKey: String, s: AppStrings): String = when (categoryKey) {
    FeedStore.CATEGORY_PERSONAL -> s.catForYou
    FeedStore.CATEGORY_TRENDING -> s.catTrending
    FeedStore.CATEGORY_LIVE -> s.catLive
    FeedStore.CATEGORY_NEW_TO_YOU -> when (s) {
        ID_STRINGS -> "Baru Untukmu"
        JA_STRINGS -> "新しい発見"
        else -> "New to you"
    }
    "Musik" -> s.catMusic
    "Gaming" -> s.catGaming
    "Tech" -> s.catTech
    "Podcast" -> s.catPodcast
    else -> categoryKey
}

val LocalAppStrings = staticCompositionLocalOf { ID_STRINGS }

object AppLanguageManager {
    private const val PREFS_NAME = "kilotube_app_prefs"
    private const val KEY_LANG = "app_language_code"

    private lateinit var appContext: Context
    private val _language = MutableStateFlow(AppLanguage.INDONESIAN)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = AppLanguage.fromCode(prefs.getString(KEY_LANG, AppLanguage.INDONESIAN.code))
        _language.value = saved
        applyToClients(saved)
    }

    fun setLanguage(lang: AppLanguage) {
        if (_language.value == lang) return
        _language.value = lang
        if (::appContext.isInitialized) {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANG, lang.code)
                .apply()
        }
        applyToClients(lang)
    }

    private fun applyToClients(lang: AppLanguage) {
        InnerTubeClient.languageCode = lang.code
        runCatching {
            val country = when (lang) {
                AppLanguage.INDONESIAN -> "ID"
                AppLanguage.ENGLISH -> "US"
                AppLanguage.JAPANESE -> "JP"
            }
            NewPipe.setupLocalization(Localization(lang.code, country))
        }
    }
}
