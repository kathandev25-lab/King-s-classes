package com.example.core

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Provides subtle, restrained haptic cues so key interactions feel responsive without buzzing too much.
 */
object HapticFeedbackHelper {
    private const val PREFS_NAME = "kings_classes_device_prefs"
    private const val KEY_HAPTICS_ENABLED = "haptics_enabled"

    fun isEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_HAPTICS_ENABLED, true)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HAPTICS_ENABLED, enabled)
            .apply()
    }

    private fun getVibrator(context: Context): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun tap(context: Context) {
        if (!isEnabled(context)) return
        runCatching {
            val vib = getVibrator(context) ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(12L, 60))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(12L)
            }
        }
    }

    fun flip(context: Context) {
        if (!isEnabled(context)) return
        runCatching {
            val vib = getVibrator(context) ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(16L, 80))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(16L)
            }
        }
    }

    fun success(context: Context) {
        if (!isEnabled(context)) return
        runCatching {
            val vib = getVibrator(context) ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0L, 18L, 48L, 22L),
                        intArrayOf(0, 75, 0, 110),
                        -1
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(25L)
            }
        }
    }

    fun error(context: Context) {
        if (!isEnabled(context)) return
        runCatching {
            val vib = getVibrator(context) ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(36L, 95))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(36L)
            }
        }
    }

    /** Cheerful ascending double-sparkle pulse when claiming daily rewards or chests. */
    fun dailyReward(context: Context) {
        if (!isEnabled(context)) return
        runCatching {
            val vib = getVibrator(context) ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0L, 22L, 55L, 28L, 50L, 46L),
                        intArrayOf(0, 105, 0, 155, 0, 215),
                        -1
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(longArrayOf(0L, 24L, 55L, 30L, 50L, 48L), -1)
            }
        }
    }

    /** Suspenseful rumble buildup followed by a strong burst when opening a Winner Crate. */
    fun crateOpen(context: Context, highRarity: Boolean = false) {
        if (!isEnabled(context)) return
        runCatching {
            val vib = getVibrator(context) ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = if (highRarity) {
                    longArrayOf(0L, 18L, 42L, 22L, 38L, 26L, 34L, 30L, 60L, 75L, 48L, 55L)
                } else {
                    longArrayOf(0L, 18L, 44L, 22L, 40L, 26L, 55L, 62L)
                }
                val amplitudes = if (highRarity) {
                    intArrayOf(0, 65, 0, 90, 0, 125, 0, 160, 0, 255, 0, 210)
                } else {
                    intArrayOf(0, 65, 0, 95, 0, 130, 0, 230)
                }
                vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(longArrayOf(0L, 20L, 45L, 24L, 45L, 65L), -1)
            }
        }
    }

    /** Heroic fanfare vibration synced to defeating a chapter boss. */
    fun bossVictory(context: Context) {
        if (!isEnabled(context)) return
        runCatching {
            val vib = getVibrator(context) ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0L, 38L, 85L, 42L, 82L, 48L, 95L, 160L),
                        intArrayOf(0, 175, 0, 195, 0, 225, 0, 255),
                        -1
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(longArrayOf(0L, 40L, 85L, 45L, 82L, 50L, 95L, 160L), -1)
            }
        }
    }
}
