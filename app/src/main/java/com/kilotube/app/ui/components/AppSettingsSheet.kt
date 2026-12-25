package com.kilotube.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import com.kilotube.app.data.ALL_SPONSOR_CATEGORIES
import com.kilotube.app.data.AppColorPalette
import com.kilotube.app.data.AvatarEffect
import com.kilotube.app.data.MascotAnimPref
import com.kilotube.app.data.ProfileBannerStyle
import com.kilotube.app.data.SwipeTransitionStyle
import com.kilotube.app.data.AppLanguageManager
import com.kilotube.app.data.AppSettingsManager
import com.kilotube.app.data.AppThemeMode
import com.kilotube.app.data.AudioEffectsManager
import com.kilotube.app.data.EqPreset
import com.kilotube.app.data.LocalAppStrings

private val DEFAULT_QUALITIES = listOf(360, 480, 720, 1080)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppSettingsSheet(
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val settings by AppSettingsManager.settings.collectAsState()
    val currentLang by AppLanguageManager.language.collectAsState()
    var showLanguageSheet by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = s.appSettings,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            // Theme picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        when (currentLang.code) {
                            "en" -> "Display Theme"
                            "ja" -> "表示テーマ"
                            else -> "Tema Tampilan"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        AppThemeMode.SYSTEM to "Auto",
                        AppThemeMode.DARK to "Dark",
                        AppThemeMode.OLED to "OLED",
                        AppThemeMode.LIGHT to "Light"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { AppSettingsManager.setThemeMode(mode) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    when (currentLang.code) {
                        "en" -> "Color Palette"
                        "ja" -> "カラーパレット"
                        else -> "Palet Warna"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppColorPalette.entries.forEach { pal ->
                        val label = when (pal) {
                            AppColorPalette.DYNAMIC -> when (currentLang.code) {
                                "en" -> "System"
                                "ja" -> "システム"
                                else -> "Sistem"
                            }
                            AppColorPalette.COFFEE -> when (currentLang.code) {
                                "en" -> "Coffee"
                                "ja" -> "コーヒー"
                                else -> "Kopi"
                            }
                            else -> pal.label
                        }
                        FilterChip(
                            selected = settings.colorPalette == pal,
                            onClick = { AppSettingsManager.setColorPalette(pal) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            // Discord-style Customizable Avatar Decoration with live preview
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AvatarWithEffect(
                        avatarSize = 36.dp,
                        effect = settings.avatarEffect
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "F",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Column {
                        Text(
                            when (currentLang.code) {
                                "en" -> "Avatar Effect"
                                "ja" -> "アバターデコレーション"
                                else -> "Efek Foto Profil"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            when (currentLang.code) {
                                "en" -> "Animated decoration behind your profile photo"
                                "ja" -> "プロフィールアイコン背面のアニメーション"
                                else -> "Animasi lucu di belakang foto profil"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AvatarEffect.entries.forEach { fx ->
                        val label = when (currentLang.code) {
                            "en" -> when (fx) {
                                AvatarEffect.CAT_EARS -> "Cat Ears"
                                AvatarEffect.SPIN_RING -> "Ring"
                                AvatarEffect.ORBIT_STARS -> "Orbit"
                                AvatarEffect.PULSE_AURA -> "Aura"
                                AvatarEffect.HALO -> "Halo"
                                AvatarEffect.NONE -> "None"
                            }
                            "ja" -> when (fx) {
                                AvatarEffect.CAT_EARS -> "猫耳"
                                AvatarEffect.SPIN_RING -> "リング"
                                AvatarEffect.ORBIT_STARS -> "星"
                                AvatarEffect.PULSE_AURA -> "オーラ"
                                AvatarEffect.HALO -> "ヘイロー"
                                AvatarEffect.NONE -> "なし"
                            }
                            else -> fx.label
                        }
                        FilterChip(
                            selected = settings.avatarEffect == fx,
                            onClick = { AppSettingsManager.setAvatarEffect(fx) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            // FekaStudio: Banner Profil, Transisi Swipe & Animasi Maskot
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "FekaStudio • Banner Profil",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FekaProfileBanner(
                    style = settings.profileBannerStyle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProfileBannerStyle.entries.forEach { b ->
                        FilterChip(
                            selected = settings.profileBannerStyle == b,
                            onClick = { AppSettingsManager.setProfileBannerStyle(b) },
                            label = { Text(b.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Transisi Swipe (Video ↔ Shorts)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SwipeTransitionStyle.entries.forEach { st ->
                        FilterChip(
                            selected = settings.swipeTransitionStyle == st,
                            onClick = { AppSettingsManager.setSwipeTransitionStyle(st) },
                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Animasi ChompCat Default",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MascotAnimPref.entries.forEach { anim ->
                        FilterChip(
                            selected = settings.mascotAnimPref == anim,
                            onClick = { AppSettingsManager.setMascotAnimPref(anim) },
                            label = { Text(anim.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            SettingsSwitchRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Mini ChompCat di Bar Atas",
                subtitle = "Kucing pengintip di atas tombol Video | Shorts",
                checked = settings.showPeekMascot,
                onCheckedChange = { AppSettingsManager.setShowPeekMascot(it) }
            )

            SettingsSwitchRow(
                icon = Icons.Rounded.HighQuality,
                title = "Return YouTube Dislike",
                subtitle = "Tampilkan estimasi jumlah dislike di player",
                checked = settings.rydEnabled,
                onCheckedChange = { AppSettingsManager.setRydEnabled(it) }
            )

            // Default Resolution
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.HighQuality, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        when (currentLang.code) {
                            "en" -> "Default Resolution"
                            "ja" -> "デフォルト画質"
                            else -> "Resolusi Default"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DEFAULT_QUALITIES.forEach { q ->
                        FilterChip(
                            selected = settings.defaultQuality == q,
                            onClick = { AppSettingsManager.setDefaultQuality(q) },
                            label = { Text("${q}p", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Language row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showLanguageSheet = true }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(s.language, style = MaterialTheme.typography.bodyLarge)
                }
                Text(
                    text = currentLang.nativeName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SettingsSwitchRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Ambient Mode",
                subtitle = when (currentLang.code) {
                    "en" -> "Soft thumbnail color glow behind player"
                    "ja" -> "プレーヤー背面のアンビエントグロー"
                    else -> "Cahaya warna thumbnail di belakang player"
                },
                checked = settings.ambientModeEnabled,
                onCheckedChange = { AppSettingsManager.setAmbientModeEnabled(it) }
            )

            SettingsSwitchRow(
                icon = Icons.Rounded.BlurOn,
                title = "Motion Blur",
                subtitle = when (currentLang.code) {
                    "en" -> "Lightweight GPU blur on transitions & swipes (Android 12+)"
                    "ja" -> "遷移とスワイプ時の軽量GPUブラー (Android 12+)"
                    else -> "Blur halus berbasis GPU saat transisi & swipe (Android 12+)"
                },
                checked = settings.motionBlurEnabled,
                onCheckedChange = { AppSettingsManager.setMotionBlurEnabled(it) }
            )

            SettingsSwitchRow(
                icon = Icons.Rounded.PictureInPictureAlt,
                title = "Auto PiP",
                subtitle = when (currentLang.code) {
                    "en" -> "Enter Picture-in-Picture automatically on Home"
                    "ja" -> "ホーム移動時に自動でPiP表示"
                    else -> "Otomatis masuk Picture-in-Picture saat tekan Home"
                },
                checked = settings.autoPipEnabled,
                onCheckedChange = { AppSettingsManager.setAutoPipEnabled(it) }
            )

            SettingsSwitchRow(
                icon = Icons.Rounded.NotificationsActive,
                title = when (currentLang.code) {
                    "en" -> "Subscribed Live Alerts"
                    "ja" -> "登録チャンネルのライブ通知"
                    else -> "Notifikasi Live Subscription"
                },
                subtitle = when (currentLang.code) {
                    "en" -> "Check every 30 min via lightweight JobScheduler"
                    "ja" -> "30分ごとに軽量チェックして通知"
                    else -> "Cek setiap 30 menit (hemat baterai)"
                },
                checked = settings.liveAlertsEnabled,
                onCheckedChange = { AppSettingsManager.setLiveAlertsEnabled(it) }
            )

            SettingsSwitchRow(
                icon = Icons.Rounded.PlayCircleOutline,
                title = "Putar otomatis berikutnya",
                subtitle = "Lanjut video terkait saat selesai",
                checked = settings.autoPlayNext,
                onCheckedChange = { AppSettingsManager.setAutoPlayNext(it) }
            )

            SettingsSwitchRow(
                icon = Icons.Rounded.ChatBubbleOutline,
                title = "Auto buka Live Chat",
                subtitle = "Langsung buka chat saat livestream",
                checked = settings.autoOpenLiveChat,
                onCheckedChange = { AppSettingsManager.setAutoOpenLiveChat(it) }
            )

            HorizontalDivider()

            // SponsorBlock toggle + categories
            SettingsSwitchRow(
                icon = Icons.Rounded.FastForward,
                title = "SponsorBlock",
                subtitle = "Lewati segmen pilihan secara otomatis",
                checked = settings.sponsorBlockEnabled,
                onCheckedChange = { AppSettingsManager.setSponsorBlockEnabled(it) }
            )
            if (settings.sponsorBlockEnabled) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 32.dp)
                ) {
                    ALL_SPONSOR_CATEGORIES.forEach { (key, label) ->
                        FilterChip(
                            selected = key in settings.sponsorCategories,
                            onClick = { AppSettingsManager.toggleSponsorCategory(key) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Subtitle customization
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ClosedCaption, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        when (currentLang.code) {
                            "en" -> "Subtitle Size & Background"
                            "ja" -> "字幕サイズと背景"
                            else -> "Ukuran & Latar Subtitle"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.8f to "Kecil", 1.0f to "Normal", 1.25f to "Besar", 1.5f to "Sangat Besar").forEach { (scale, label) ->
                        FilterChip(
                            selected = kotlin.math.abs(settings.subtitleScale - scale) < 0.05f,
                            onClick = { AppSettingsManager.setSubtitleScale(scale) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0f to "Transparan", 0.5f to "50%", 0.65f to "65%", 0.9f to "Pekat").forEach { (alpha, label) ->
                        FilterChip(
                            selected = kotlin.math.abs(settings.subtitleBgOpacity - alpha) < 0.05f,
                            onClick = { AppSettingsManager.setSubtitleBgOpacity(alpha) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Audio EQ & Boost
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        when (currentLang.code) {
                            "en" -> "Audio Equalizer & Boost"
                            "ja" -> "イコライザーと音圧ブースト"
                            else -> "Audio Equalizer & Boost"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EqPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.eqPreset == preset.index,
                            onClick = {
                                AppSettingsManager.setEqPreset(preset.index)
                                AudioEffectsManager.applyCurrentSettings()
                            },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Boost Off", 300 to "+3 dB", 600 to "+6 dB", 900 to "+9 dB").forEach { (mb, label) ->
                        FilterChip(
                            selected = settings.audioBoostDb == mb,
                            onClick = {
                                AppSettingsManager.setAudioBoostDb(mb)
                                AudioEffectsManager.applyCurrentSettings()
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(onDismiss = { showLanguageSheet = false })
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 10.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
