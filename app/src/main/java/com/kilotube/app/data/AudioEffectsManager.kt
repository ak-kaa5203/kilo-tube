package com.kilotube.app.data

import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.util.Log

/**
 * Lightweight audio effect wrapper bound to ExoPlayer's audioSessionId.
 * Zero background polling, safe fallback if the device ROM omits Equalizer/LoudnessEnhancer.
 */
object AudioEffectsManager {
    private const val TAG = "KiloTubeAudioFX"
    private var attachedSessionId: Int = 0
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var equalizer: Equalizer? = null

    fun attach(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (audioSessionId != attachedSessionId) {
            release()
            attachedSessionId = audioSessionId
            loudnessEnhancer = runCatching { LoudnessEnhancer(audioSessionId) }
                .onFailure { Log.d(TAG, "LoudnessEnhancer unavailable: ${it.message}") }
                .getOrNull()
            equalizer = runCatching { Equalizer(0, audioSessionId) }
                .onFailure { Log.d(TAG, "Equalizer unavailable: ${it.message}") }
                .getOrNull()
        }
        applyCurrentSettings()
    }

    fun applyCurrentSettings() {
        val settings = AppSettingsManager.settings.value
        runCatching {
            loudnessEnhancer?.apply {
                setTargetGain(settings.audioBoostDb.coerceIn(0, 1200))
                enabled = settings.audioBoostDb > 0
            }
        }
        runCatching {
            val eq = equalizer ?: return@runCatching
            val bands = eq.numberOfBands.toInt()
            if (bands <= 0) return@runCatching
            val range = eq.bandLevelRange
            val minMb = range.getOrNull(0)?.toInt() ?: -1500
            val maxMb = range.getOrNull(1)?.toInt() ?: 1500
            val preset = EqPreset.fromIndex(settings.eqPreset)
            if (preset == EqPreset.FLAT) {
                for (b in 0 until bands) eq.setBandLevel(b.toShort(), 0)
                eq.enabled = false
                return@runCatching
            }
            for (b in 0 until bands) {
                val frac = if (bands == 1) 0.5f else b.toFloat() / (bands - 1).toFloat()
                val targetMb = when (preset) {
                    EqPreset.BASS -> when {
                        frac < 0.35f -> 450
                        frac < 0.6f -> 150
                        else -> -50
                    }
                    EqPreset.VOCAL -> when {
                        frac < 0.25f -> -150
                        frac < 0.72f -> 380
                        else -> 120
                    }
                    EqPreset.TREBLE -> when {
                        frac < 0.35f -> -100
                        frac < 0.65f -> 120
                        else -> 450
                    }
                    EqPreset.PODCAST -> when {
                        frac < 0.25f -> -350
                        frac < 0.75f -> 420
                        else -> -120
                    }
                    EqPreset.FLAT -> 0
                }.coerceIn(minMb, maxMb)
                eq.setBandLevel(b.toShort(), targetMb.toShort())
            }
            eq.enabled = true
        }
    }

    fun release() {
        runCatching { loudnessEnhancer?.release() }
        runCatching { equalizer?.release() }
        loudnessEnhancer = null
        equalizer = null
        attachedSessionId = 0
    }
}
