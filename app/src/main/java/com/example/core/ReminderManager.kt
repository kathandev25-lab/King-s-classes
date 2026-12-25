package com.example.core

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.Calendar

object ReminderManager {
    private const val PREFS_NAME = "kings_classes_device_prefs"
    private const val KEY_ENABLED = "daily_reminder_enabled"
    private const val KEY_BATTLE_ALERTS_ENABLED = "battle_alerts_enabled"
    private const val KEY_NOTIF_PROMPTED = "notif_permission_prompted"
    private const val KEY_NOTIFIED_BATTLES = "notified_battle_ids"
    private const val KEY_NOTIFIED_UPDATE_TAG = "notified_update_tag"
    private const val KEY_HOUR = "daily_reminder_hour"
    private const val KEY_MINUTE = "daily_reminder_minute"
    private const val KEY_TITLE = "daily_reminder_title"
    private const val KEY_BODY = "daily_reminder_body"

    const val CHANNEL_ID = "kings_classes_daily_reminder"
    const val BATTLE_CHANNEL_ID = "kings_classes_battle_alerts"
    const val UPDATE_CHANNEL_ID = "kings_classes_app_updates"
    const val EXTRA_BATTLE_ID = "extra_battle_id"
    const val EXTRA_OPEN_UPDATE = "extra_open_update"
    private const val NOTIFICATION_ID = 4201
    private const val UPDATE_NOTIFICATION_ID = 4205
    private const val ALARM_REQUEST_CODE = 4202

    fun isEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun isBattleAlertsEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BATTLE_ALERTS_ENABLED, true) // Turned ON by default

    fun setBattleAlertsEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BATTLE_ALERTS_ENABLED, enabled)
            .apply()
    }

    fun wasNotificationPermissionPrompted(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_NOTIF_PROMPTED, false)

    fun markNotificationPermissionPrompted(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_NOTIF_PROMPTED, true)
            .apply()
    }

    fun hasNotifiedBattle(context: Context, battleId: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getStringSet(KEY_NOTIFIED_BATTLES, emptySet()) ?: emptySet()
        return battleId in raw
    }

    fun markBattleNotified(context: Context, battleId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_NOTIFIED_BATTLES, emptySet()) ?: emptySet())
            .toMutableSet()
        updated.add(battleId)
        val trimmed = if (updated.size > 60) updated.toList().takeLast(60).toSet() else updated
        prefs.edit().putStringSet(KEY_NOTIFIED_BATTLES, trimmed).apply()
    }

    fun getLastNotifiedUpdateTag(context: Context): String =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_NOTIFIED_UPDATE_TAG, "") ?: ""

    fun markUpdateNotified(context: Context, tagName: String) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NOTIFIED_UPDATE_TAG, tagName)
            .apply()
    }

    fun getHour(context: Context): Int =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_HOUR, 19) // Default 7:00 PM

    fun getMinute(context: Context): Int =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_MINUTE, 0)

    fun formatTime(hour: Int, minute: Int): String {
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        val amPm = if (hour < 12) "AM" else "PM"
        return String.format("%d:%02d %s", h12, minute, amPm)
    }

    fun updateReminderContent(
        context: Context,
        title: String,
        body: String
    ) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TITLE, title.take(80))
            .putString(KEY_BODY, body.take(220))
            .apply()
    }

    fun setReminder(context: Context, enabled: Boolean, hour: Int = getHour(context), minute: Int = getMinute(context)) {
        val app = context.applicationContext
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putInt(KEY_HOUR, safeHour)
            .putInt(KEY_MINUTE, safeMinute)
            .apply()

        if (enabled) {
            scheduleDailyReminder(app, safeHour, safeMinute)
        } else {
            cancelDailyReminder(app)
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Daily Study Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Daily reminders for your Daily Quest, flashcards, Memory Revival, and streak."
                }
                manager.createNotificationChannel(channel)
            }
            if (manager.getNotificationChannel(BATTLE_CHANNEL_ID) == null) {
                val battleChannel = NotificationChannel(
                    BATTLE_CHANNEL_ID,
                    "Battle Challenges",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts when a friend challenges you to a 1v1 quiz battle."
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 120L, 80L, 120L)
                }
                manager.createNotificationChannel(battleChannel)
            }
            if (manager.getNotificationChannel(UPDATE_CHANNEL_ID) == null) {
                val updateChannel = NotificationChannel(
                    UPDATE_CHANNEL_ID,
                    "App Updates",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifications when a new version of King's Classes is available."
                }
                manager.createNotificationChannel(updateChannel)
            }
        }
    }

    fun battleNotificationId(battleId: String): Int =
        5000 + (battleId.hashCode() and 0x0FFF)

    fun showBattleInviteNotification(
        context: Context,
        battleId: String,
        challengerName: String,
        docTitle: String
    ) {
        val app = context.applicationContext
        if (!isBattleAlertsEnabled(app)) return
        ensureChannel(app)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                app,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val notifId = battleNotificationId(battleId)
        val openIntent = Intent(app, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_BATTLE_ID, battleId)
        }
        val contentPending = PendingIntent.getActivity(
            app,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cleanDoc = docTitle.ifBlank { "Study Deck" }
        val title = "$challengerName challenged you to a battle!"
        val body = "5-question speed quiz on \"$cleanDoc\" (±50 XP). Tap to join the lobby!"

        val notification = NotificationCompat.Builder(app, BATTLE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setVibrate(longArrayOf(0L, 120L, 80L, 120L))
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(app).notify(notifId, notification)
        }
    }

    fun cancelBattleNotification(context: Context, battleId: String) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext).cancel(battleNotificationId(battleId))
        }
    }

    fun showAppUpdateNotification(
        context: Context,
        tagName: String,
        versionLabel: String,
        notesPreview: String
    ) {
        val app = context.applicationContext
        ensureChannel(app)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                app,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = Intent(app, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_UPDATE, true)
        }
        val contentPending = PendingIntent.getActivity(
            app,
            UPDATE_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "King's Classes $versionLabel is available"
        val body = notesPreview.ifBlank { "Tap to download and install the latest update right inside the app." }

        val notification = NotificationCompat.Builder(app, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(app).notify(UPDATE_NOTIFICATION_ID, notification)
            markUpdateNotified(app, tagName)
        }
    }

    fun cancelUpdateNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext).cancel(UPDATE_NOTIFICATION_ID)
        }
    }

    fun scheduleDailyReminder(
        context: Context,
        hour: Int = getHour(context),
        minute: Int = getMinute(context)
    ) {
        val app = context.applicationContext
        ensureChannel(app)
        val alarmManager = app.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(app, DailyReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            app,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val triggerCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            triggerCal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pending
        )
    }

    fun cancelDailyReminder(context: Context) {
        val app = context.applicationContext
        val alarmManager = app.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(app, DailyReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            app,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pending)
    }

    fun showReminderNotification(context: Context) {
        val app = context.applicationContext
        ensureChannel(app)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                app,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val title = prefs.getString(KEY_TITLE, null)?.takeIf { it.isNotBlank() }
            ?: "Time for today's study quest!"
        val body = prefs.getString(KEY_BODY, null)?.takeIf { it.isNotBlank() }
            ?: "Complete your Daily Quest, flip flashcards, and keep your King's Classes streak alive."

        val openIntent = Intent(app, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            app,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(app).notify(NOTIFICATION_ID, notification)
        }
    }
}

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (ReminderManager.isEnabled(context)) {
            ReminderManager.showReminderNotification(context)
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED && ReminderManager.isEnabled(context)) {
            ReminderManager.scheduleDailyReminder(context)
        }
    }
}
