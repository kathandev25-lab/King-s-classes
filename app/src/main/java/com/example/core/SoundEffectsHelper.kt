package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.example.data.RewardRarity
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes warm, musical harmonic sound effects on demand using AudioTrack
 * so reward chimes, crate reveals, and victory fanfares require zero bundled audio files.
 */
object SoundEffectsHelper {
    private const val PREFS_NAME = "kings_classes_device_prefs"
    private const val KEY_SOUND_ENABLED = "sound_effects_enabled"
    private const val SAMPLE_RATE = 44_100
    private const val MAX_AMP = 0.28 // Keep comfortable headroom so chords never clip

    private val audioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "kings_classes_sfx").apply { isDaemon = true }
    }

    private data class ToneNote(
        val freqHz: Double,
        val startMs: Int,
        val durationMs: Int,
        val volume: Double = 1.0,
        val harmonicBright: Double = 0.28,
        val decayRate: Double = 4.2
    )

    fun isEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SOUND_ENABLED, true)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SOUND_ENABLED, enabled)
            .apply()
    }

    /** Crisp sparkle chime arpeggio for claiming daily quest rewards or daily chests. */
    fun playDailyReward(context: Context, rarity: RewardRarity = RewardRarity.RARE) {
        val appCtx = context.applicationContext
        if (!canPlayAudio(appCtx)) return
        val notes = when (rarity) {
            RewardRarity.LEGENDARY -> listOf(
                ToneNote(523.25, 0, 260, 0.9, 0.35, 3.8),   // C5
                ToneNote(659.25, 70, 280, 0.9, 0.38, 3.8),  // E5
                ToneNote(783.99, 140, 320, 0.95, 0.42, 3.5),// G5
                ToneNote(1046.50, 210, 540, 1.0, 0.48, 2.8),// C6
                ToneNote(1318.51, 280, 600, 0.8, 0.50, 2.6),// E6
                ToneNote(1567.98, 340, 640, 0.65, 0.45, 2.4)// G6
            )
            RewardRarity.EPIC -> listOf(
                ToneNote(523.25, 0, 240, 0.9, 0.32, 4.0),   // C5
                ToneNote(659.25, 75, 260, 0.9, 0.35, 3.8),  // E5
                ToneNote(783.99, 150, 320, 0.95, 0.40, 3.5),// G5
                ToneNote(1046.50, 225, 500, 1.0, 0.45, 3.0),// C6
                ToneNote(1318.51, 300, 500, 0.7, 0.42, 3.0) // E6
            )
            else -> listOf(
                ToneNote(523.25, 0, 220, 0.85, 0.25, 4.4),  // C5
                ToneNote(659.25, 75, 240, 0.88, 0.28, 4.2), // E5
                ToneNote(783.99, 150, 280, 0.92, 0.32, 3.8),// G5
                ToneNote(1046.50, 225, 440, 0.95, 0.36, 3.2)// C6
            )
        }
        playNotesAsync(notes)
    }

    /** Suspenseful rising shimmer followed by a grand reveal chord when opening a Winner Crate. */
    fun playCrateOpen(context: Context, rarity: RewardRarity) {
        val appCtx = context.applicationContext
        if (!canPlayAudio(appCtx)) return
        val notes = mutableListOf(
            // Quick sparkling buildup
            ToneNote(392.00, 0, 90, 0.55, 0.25, 7.0),   // G4
            ToneNote(440.00, 60, 90, 0.60, 0.28, 7.0),  // A4
            ToneNote(493.88, 120, 95, 0.65, 0.30, 6.8), // B4
            ToneNote(523.25, 180, 110, 0.72, 0.35, 6.2),// C5
            ToneNote(587.33, 240, 120, 0.78, 0.38, 5.8) // D5
        )
        // Grand pop & chord burst tailored by rarity
        when (rarity) {
            RewardRarity.LEGENDARY -> {
                notes.addAll(
                    listOf(
                        ToneNote(261.63, 320, 860, 0.85, 0.40, 2.2), // C4 bass punch
                        ToneNote(523.25, 320, 820, 0.92, 0.45, 2.4), // C5
                        ToneNote(659.25, 340, 800, 0.88, 0.48, 2.4), // E5
                        ToneNote(783.99, 360, 780, 0.88, 0.50, 2.3), // G5
                        ToneNote(1046.50, 390, 840, 0.95, 0.52, 2.0),// C6
                        ToneNote(1318.51, 450, 760, 0.75, 0.55, 2.2),// E6 sparkle
                        ToneNote(1567.98, 510, 720, 0.62, 0.50, 2.4) // G6 halo
                    )
                )
            }
            RewardRarity.EPIC -> {
                notes.addAll(
                    listOf(
                        ToneNote(293.66, 320, 760, 0.80, 0.38, 2.5), // D4
                        ToneNote(587.33, 320, 740, 0.90, 0.42, 2.6), // D5
                        ToneNote(739.99, 345, 720, 0.85, 0.44, 2.6), // F#5
                        ToneNote(880.00, 370, 700, 0.86, 0.46, 2.5), // A5
                        ToneNote(1174.66, 405, 740, 0.92, 0.48, 2.3) // D6
                    )
                )
            }
            else -> {
                notes.addAll(
                    listOf(
                        ToneNote(261.63, 320, 620, 0.76, 0.30, 3.0), // C4
                        ToneNote(523.25, 320, 600, 0.86, 0.35, 3.0), // C5
                        ToneNote(659.25, 345, 580, 0.82, 0.38, 3.0), // E5
                        ToneNote(783.99, 370, 560, 0.82, 0.40, 2.9), // G5
                        ToneNote(1046.50, 410, 600, 0.88, 0.42, 2.7) // C6
                    )
                )
            }
        }
        playNotesAsync(notes)
    }

    /** Heroic royal brass-like fanfare played when defeating a chapter Boss. */
    fun playBossVictory(context: Context) {
        val appCtx = context.applicationContext
        if (!canPlayAudio(appCtx)) return
        val notes = listOf(
            // Triumphant three-note pickup: G4 -> C5 -> E5 -> held grand G5/C6 chord
            ToneNote(392.00, 0, 140, 0.82, 0.50, 5.2),    // G4
            ToneNote(523.25, 130, 140, 0.86, 0.52, 5.0),  // C5
            ToneNote(659.25, 260, 160, 0.90, 0.54, 4.6),  // E5
            // Victory chord burst
            ToneNote(261.63, 410, 920, 0.92, 0.46, 1.9),  // C4 root
            ToneNote(392.00, 410, 900, 0.78, 0.48, 2.0),  // G4 fifth
            ToneNote(523.25, 420, 900, 0.90, 0.52, 2.0),  // C5
            ToneNote(659.25, 435, 880, 0.85, 0.52, 2.1),  // E5
            ToneNote(783.99, 450, 880, 0.92, 0.55, 1.9),  // G5 lead
            ToneNote(1046.50, 540, 820, 0.88, 0.58, 1.8)  // C6 shimmer
        )
        playNotesAsync(notes)
    }

    /** Bright celebratory chord for leveling up or winning a 1v1 Friend Battle. */
    fun playLevelUp(context: Context) {
        val appCtx = context.applicationContext
        if (!canPlayAudio(appCtx)) return
        val notes = listOf(
            ToneNote(659.25, 0, 170, 0.80, 0.30, 5.0),    // E5
            ToneNote(830.61, 85, 180, 0.85, 0.34, 4.6),   // G#5
            ToneNote(987.77, 170, 220, 0.88, 0.38, 4.2),  // B5
            ToneNote(1318.51, 260, 480, 0.94, 0.44, 2.9)  // E6
        )
        playNotesAsync(notes)
    }

    /** Soft single chime when toggling Sound Effects ON in settings. */
    fun playPreviewChime(context: Context) {
        val appCtx = context.applicationContext
        if (!canPlayAudio(appCtx)) return
        val notes = listOf(
            ToneNote(659.25, 0, 160, 0.72, 0.25, 5.4),
            ToneNote(987.77, 70, 240, 0.78, 0.32, 4.5)
        )
        playNotesAsync(notes)
    }

    private fun canPlayAudio(context: Context): Boolean {
        if (!isEnabled(context)) return false
        val am = context.getSystemService(AudioManager::class.java) ?: return true
        return am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun playNotesAsync(notes: List<ToneNote>) {
        if (notes.isEmpty()) return
        audioExecutor.execute {
            runCatching {
                val totalMs = notes.maxOf { it.startMs + it.durationMs } + 40
                val totalSamples = (totalMs * SAMPLE_RATE) / 1000
                val mix = DoubleArray(totalSamples)

                for (note in notes) {
                    val startIdx = (note.startMs * SAMPLE_RATE) / 1000
                    val length = (note.durationMs * SAMPLE_RATE) / 1000
                    val attackSamples = maxOf(1, (SAMPLE_RATE * 0.009).toInt())
                    val twoPiF = 2.0 * PI * note.freqHz

                    for (i in 0 until length) {
                        val idx = startIdx + i
                        if (idx >= totalSamples) break
                        val t = i.toDouble() / SAMPLE_RATE.toDouble()
                        val durSec = note.durationMs / 1000.0
                        val env = if (i < attackSamples) {
                            i.toDouble() / attackSamples.toDouble()
                        } else {
                            exp(-note.decayRate * (t / maxOf(0.08, durSec)))
                        }
                        // Warm fundamental + octave + soft third harmonic
                        val sample = sin(twoPiF * t) +
                            note.harmonicBright * 0.55 * sin(twoPiF * 2.0 * t) +
                            note.harmonicBright * 0.22 * sin(twoPiF * 3.0 * t)
                        mix[idx] += sample * env * note.volume
                    }
                }

                // Soft normalize so overlapping fanfare chords never distort
                var peak = 0.001
                for (v in mix) {
                    val abs = kotlin.math.abs(v)
                    if (abs > peak) peak = abs
                }
                val scale = (MAX_AMP * Short.MAX_VALUE) / maxOf(1.0, peak)
                val pcm = ShortArray(totalSamples) { i ->
                    (mix[i] * scale).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                val bufferBytes = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    Thread.sleep(totalMs.toLong() + 60L)
                } finally {
                    runCatching { track.stop() }
                    runCatching { track.release() }
                }
            }
        }
    }
}
