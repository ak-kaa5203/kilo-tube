package com.kilotube.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppThemeMode(val prefValue: String) {
    SYSTEM("system"),
    DARK("dark"),
    OLED("oled"),
    LIGHT("light");

    companion object {
        fun fromPref(value: String?): AppThemeMode =
            entries.firstOrNull { it.prefValue == value } ?: SYSTEM
    }
}

enum class AppColorPalette(val prefValue: String, val label: String) {
    DEFAULT("default", "Default"),
    DYNAMIC("dynamic", "Sistem"),
    COFFEE("coffee", "Kopi"),
    VIOLET("violet", "Violet"),
    EMERALD("emerald", "Mint"),
    AMBER("amber", "Amber");

    companion object {
        fun fromPref(value: String?): AppColorPalette =
            entries.firstOrNull { it.prefValue == value } ?: DEFAULT
    }
}

enum class AvatarEffect(val prefValue: String, val label: String) {
    CAT_EARS("cat_ears", "Telinga"),
    SPIN_RING("spin_ring", "Cincin"),
    ORBIT_STARS("orbit_stars", "Bintang"),
    PULSE_AURA("pulse_aura", "Aura"),
    HALO("halo", "Halo"),
    NONE("none", "Polos");

    companion object {
        fun fromPref(value: String?): AvatarEffect =
            entries.firstOrNull { it.prefValue == value } ?: CAT_EARS
    }
}

enum class ProfileBannerStyle(val prefValue: String, val label: String) {
    CHOMPCAT("chompcat", "ChompCat"),
    AURORA("aurora", "Aurora"),
    COFFEE("coffee", "Kopi"),
    SUNSET("sunset", "Sunset"),
    MONO_DOTS("mono_dots", "Minimal"),
    NONE("none", "Polos");

    companion object {
        fun fromPref(value: String?): ProfileBannerStyle =
            entries.firstOrNull { it.prefValue == value } ?: CHOMPCAT
    }
}

enum class SwipeTransitionStyle(val prefValue: String, val label: String) {
    CHOMPCAT("chompcat", "ChompCat"),
    PORTAL("portal", "Portal"),
    MINIMAL("minimal", "Halus");

    companion object {
        fun fromPref(value: String?): SwipeTransitionStyle =
            entries.firstOrNull { it.prefValue == value } ?: CHOMPCAT
    }
}

enum class MascotAnimPref(val prefValue: String, val label: String) {
    RANDOM("random", "Acak"),
    BOUNCE("bounce", "Lompat"),
    WIGGLE("wiggle", "Goyang"),
    PEEK("peek", "Ngintip"),
    ZOOMIES("zoomies", "Lari"),
    SLEEPY("sleepy", "Ngantuk"),
    SPIN("spin", "Mutar");

    companion object {
        fun fromPref(value: String?): MascotAnimPref =
            entries.firstOrNull { it.prefValue == value } ?: RANDOM
    }
}

val ALL_SPONSOR_CATEGORIES = listOf(
    "sponsor" to "Sponsor",
    "intro" to "Intro",
    "outro" to "Outro",
    "selfpromo" to "Promosi",
    "interaction" to "Ajakan Subscribe",
    "music_offtopic" to "Non-musik"
)

val DEFAULT_SPONSOR_CATEGORIES: Set<String> = ALL_SPONSOR_CATEGORIES.map { it.first }.toSet()

enum class EqPreset(val index: Int, val label: String) {
    FLAT(0, "Normal"),
    BASS(1, "Bass"),
    VOCAL(2, "Vokal"),
    TREBLE(3, "Treble"),
    PODCAST(4, "Podcast");

    companion object {
        fun fromIndex(idx: Int): EqPreset = entries.firstOrNull { it.index == idx } ?: FLAT
    }
}

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val colorPalette: AppColorPalette = AppColorPalette.DEFAULT,
    val avatarEffect: AvatarEffect = AvatarEffect.CAT_EARS,
    val profileBannerStyle: ProfileBannerStyle = ProfileBannerStyle.CHOMPCAT,
    val swipeTransitionStyle: SwipeTransitionStyle = SwipeTransitionStyle.CHOMPCAT,
    val mascotAnimPref: MascotAnimPref = MascotAnimPref.RANDOM,
    val showPeekMascot: Boolean = true,
    val rydEnabled: Boolean = true,
    val defaultQuality: Int = 720,
    val sponsorBlockEnabled: Boolean = true,
    val sponsorCategories: Set<String> = DEFAULT_SPONSOR_CATEGORIES,
    val autoOpenLiveChat: Boolean = true,
    val autoPlayNext: Boolean = true,
    val ambientModeEnabled: Boolean = true,
    val motionBlurEnabled: Boolean = true,
    val autoPipEnabled: Boolean = true,
    val liveAlertsEnabled: Boolean = false,
    val subtitleScale: Float = 1.0f,
    val subtitleBgOpacity: Float = 0.65f,
    val audioBoostDb: Int = 0, // gain in mB (0, 300, 600, 900)
    val eqPreset: Int = EqPreset.FLAT.index
)

object AppSettingsManager {
    private const val PREFS_NAME = "kilotube_app_prefs"
    private const val KEY_THEME = "pref_theme_mode"
    private const val KEY_PALETTE = "pref_color_palette"
    private const val KEY_AVATAR_EFFECT = "pref_avatar_effect"
    private const val KEY_BANNER_STYLE = "pref_profile_banner"
    private const val KEY_SWIPE_STYLE = "pref_swipe_transition"
    private const val KEY_MASCOT_ANIM = "pref_mascot_anim"
    private const val KEY_SHOW_PEEK = "pref_show_peek_mascot"
    private const val KEY_RYD = "pref_ryd_enabled"
    private const val KEY_QUALITY = "pref_default_quality"
    private const val KEY_SPONSORBLOCK = "pref_sponsorblock_enabled"
    private const val KEY_SPONSOR_CATS = "pref_sponsorblock_categories"
    private const val KEY_AUTO_CHAT = "pref_auto_open_live_chat"
    private const val KEY_AUTO_PLAY = "pref_auto_play_next"
    private const val KEY_AMBIENT = "pref_ambient_mode_enabled"
    private const val KEY_MOTION_BLUR = "pref_motion_blur_enabled"
    private const val KEY_AUTO_PIP = "pref_auto_pip_enabled"
    private const val KEY_LIVE_ALERTS = "pref_live_alerts_enabled"
    private const val KEY_SUB_SCALE = "pref_subtitle_scale"
    private const val KEY_SUB_BG_ALPHA = "pref_subtitle_bg_opacity"
    private const val KEY_AUDIO_BOOST = "pref_audio_boost_mb"
    private const val KEY_EQ_PRESET = "pref_eq_preset"

    private lateinit var appContext: Context
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedCats = prefs.getStringSet(KEY_SPONSOR_CATS, null)
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_SPONSOR_CATEGORIES
        _settings.value = AppSettings(
            themeMode = AppThemeMode.fromPref(prefs.getString(KEY_THEME, AppThemeMode.SYSTEM.prefValue)),
            colorPalette = AppColorPalette.fromPref(prefs.getString(KEY_PALETTE, AppColorPalette.DEFAULT.prefValue)),
            avatarEffect = AvatarEffect.fromPref(prefs.getString(KEY_AVATAR_EFFECT, AvatarEffect.CAT_EARS.prefValue)),
            profileBannerStyle = ProfileBannerStyle.fromPref(prefs.getString(KEY_BANNER_STYLE, ProfileBannerStyle.CHOMPCAT.prefValue)),
            swipeTransitionStyle = SwipeTransitionStyle.fromPref(prefs.getString(KEY_SWIPE_STYLE, SwipeTransitionStyle.CHOMPCAT.prefValue)),
            mascotAnimPref = MascotAnimPref.fromPref(prefs.getString(KEY_MASCOT_ANIM, MascotAnimPref.RANDOM.prefValue)),
            showPeekMascot = prefs.getBoolean(KEY_SHOW_PEEK, true),
            rydEnabled = prefs.getBoolean(KEY_RYD, true),
            defaultQuality = prefs.getInt(KEY_QUALITY, 720),
            sponsorBlockEnabled = prefs.getBoolean(KEY_SPONSORBLOCK, true),
            sponsorCategories = savedCats,
            autoOpenLiveChat = prefs.getBoolean(KEY_AUTO_CHAT, true),
            autoPlayNext = prefs.getBoolean(KEY_AUTO_PLAY, true),
            ambientModeEnabled = prefs.getBoolean(KEY_AMBIENT, true),
            motionBlurEnabled = prefs.getBoolean(KEY_MOTION_BLUR, true),
            autoPipEnabled = prefs.getBoolean(KEY_AUTO_PIP, true),
            liveAlertsEnabled = prefs.getBoolean(KEY_LIVE_ALERTS, false),
            subtitleScale = prefs.getFloat(KEY_SUB_SCALE, 1.0f).coerceIn(0.75f, 1.6f),
            subtitleBgOpacity = prefs.getFloat(KEY_SUB_BG_ALPHA, 0.65f).coerceIn(0f, 1f),
            audioBoostDb = prefs.getInt(KEY_AUDIO_BOOST, 0).coerceIn(0, 1200),
            eqPreset = prefs.getInt(KEY_EQ_PRESET, EqPreset.FLAT.index)
        )
    }

    fun setThemeMode(mode: AppThemeMode) {
        _settings.update { it.copy(themeMode = mode) }
        save { putString(KEY_THEME, mode.prefValue) }
    }

    fun setColorPalette(palette: AppColorPalette) {
        _settings.update { it.copy(colorPalette = palette) }
        save { putString(KEY_PALETTE, palette.prefValue) }
    }

    fun setAvatarEffect(effect: AvatarEffect) {
        _settings.update { it.copy(avatarEffect = effect) }
        save { putString(KEY_AVATAR_EFFECT, effect.prefValue) }
    }

    fun setProfileBannerStyle(style: ProfileBannerStyle) {
        _settings.update { it.copy(profileBannerStyle = style) }
        save { putString(KEY_BANNER_STYLE, style.prefValue) }
    }

    fun setSwipeTransitionStyle(style: SwipeTransitionStyle) {
        _settings.update { it.copy(swipeTransitionStyle = style) }
        save { putString(KEY_SWIPE_STYLE, style.prefValue) }
    }

    fun setMascotAnimPref(pref: MascotAnimPref) {
        _settings.update { it.copy(mascotAnimPref = pref) }
        save { putString(KEY_MASCOT_ANIM, pref.prefValue) }
    }

    fun setShowPeekMascot(enabled: Boolean) {
        _settings.update { it.copy(showPeekMascot = enabled) }
        save { putBoolean(KEY_SHOW_PEEK, enabled) }
    }

    fun setRydEnabled(enabled: Boolean) {
        _settings.update { it.copy(rydEnabled = enabled) }
        save { putBoolean(KEY_RYD, enabled) }
    }

    fun setDefaultQuality(height: Int) {
        _settings.update { it.copy(defaultQuality = height) }
        save { putInt(KEY_QUALITY, height) }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        _settings.update { it.copy(sponsorBlockEnabled = enabled) }
        save { putBoolean(KEY_SPONSORBLOCK, enabled) }
    }

    fun toggleSponsorCategory(category: String) {
        val current = _settings.value.sponsorCategories
        val next = if (category in current) current - category else current + category
        _settings.update { it.copy(sponsorCategories = next) }
        save { putStringSet(KEY_SPONSOR_CATS, next) }
    }

    fun setAutoOpenLiveChat(enabled: Boolean) {
        _settings.update { it.copy(autoOpenLiveChat = enabled) }
        save { putBoolean(KEY_AUTO_CHAT, enabled) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        _settings.update { it.copy(autoPlayNext = enabled) }
        save { putBoolean(KEY_AUTO_PLAY, enabled) }
    }

    fun setAmbientModeEnabled(enabled: Boolean) {
        _settings.update { it.copy(ambientModeEnabled = enabled) }
        save { putBoolean(KEY_AMBIENT, enabled) }
    }

    fun setMotionBlurEnabled(enabled: Boolean) {
        _settings.update { it.copy(motionBlurEnabled = enabled) }
        save { putBoolean(KEY_MOTION_BLUR, enabled) }
    }

    fun setAutoPipEnabled(enabled: Boolean) {
        _settings.update { it.copy(autoPipEnabled = enabled) }
        save { putBoolean(KEY_AUTO_PIP, enabled) }
    }

    fun setLiveAlertsEnabled(enabled: Boolean) {
        _settings.update { it.copy(liveAlertsEnabled = enabled) }
        save { putBoolean(KEY_LIVE_ALERTS, enabled) }
        if (::appContext.isInitialized) {
            if (enabled) LiveAlertJobService.schedule(appContext)
            else LiveAlertJobService.cancel(appContext)
        }
    }

    fun setSubtitleScale(scale: Float) {
        val clamped = scale.coerceIn(0.75f, 1.6f)
        _settings.update { it.copy(subtitleScale = clamped) }
        save { putFloat(KEY_SUB_SCALE, clamped) }
    }

    fun setSubtitleBgOpacity(alpha: Float) {
        val clamped = alpha.coerceIn(0f, 1f)
        _settings.update { it.copy(subtitleBgOpacity = clamped) }
        save { putFloat(KEY_SUB_BG_ALPHA, clamped) }
    }

    fun setAudioBoostDb(gainMb: Int) {
        val clamped = gainMb.coerceIn(0, 1200)
        _settings.update { it.copy(audioBoostDb = clamped) }
        save { putInt(KEY_AUDIO_BOOST, clamped) }
    }

    fun setEqPreset(presetIndex: Int) {
        _settings.update { it.copy(eqPreset = presetIndex) }
        save { putInt(KEY_EQ_PRESET, presetIndex) }
    }

    private fun save(block: android.content.SharedPreferences.Editor.() -> Unit) {
        if (!::appContext.isInitialized) return
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply(block).apply()
    }
}
