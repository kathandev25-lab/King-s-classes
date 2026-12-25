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
}
