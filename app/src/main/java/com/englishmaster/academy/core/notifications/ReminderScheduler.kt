package com.englishmaster.academy.core.notifications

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
import com.englishmaster.academy.MainActivity
import com.englishmaster.academy.R
import com.englishmaster.academy.core.datastore.AppPreferences
import com.englishmaster.academy.core.datastore.PreferencesManager
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Schedules daily study reminders locally via AlarmManager.setAndAllowWhileIdle (no exact-alarm
 * special permission required) and restores them after BOOT_COMPLETED. Works entirely offline.
 */
object ReminderScheduler {
    const val CHANNEL_ID = "daily_study_reminders"
    const val NOTIFICATION_ID = 4101
    const val ACTION_OPEN_PLAN = "com.englishmaster.academy.action.OPEN_DAILY_PLAN"
    const val ACTION_FIRE_REMINDER = "com.englishmaster.academy.action.FIRE_REMINDER"
    private const val REQUEST_CODE = 8401

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_reminders_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_reminders_desc)
        }
        manager.createNotificationChannel(channel)
    }

    fun reschedule(context: Context, prefs: AppPreferences) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = reminderPendingIntent(context)
        alarmManager.cancel(pi)
        if (!prefs.remindersEnabled || prefs.studyDaysMask == 0) return
        val trigger = nextTriggerMillis(prefs.reminderHour, prefs.reminderMinute, prefs.studyDaysMask) ?: return
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(reminderPendingIntent(context))
    }

    fun nextTriggerMillis(
        hour: Int,
        minute: Int,
        daysMask: Int,
        now: LocalDateTime = LocalDateTime.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (daysMask == 0) return null
        for (offset in 0..7) {
            val candidateDate = now.toLocalDate().plusDays(offset.toLong())
            val bit = 1 shl (candidateDate.dayOfWeek.value - 1) // Monday = bit 0
            if ((daysMask and bit) == 0) continue
            val candidate = candidateDate.atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
            if (candidate.isAfter(now)) {
                return candidate.atZone(zone).toInstant().toEpochMilli()
            }
        }
        return null
    }

    fun bitFor(day: DayOfWeek): Int = 1 shl (day.value - 1)

    private fun reminderPendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE_REMINDER),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefsManager = PreferencesManager(context.applicationContext)
                val prefs = prefsManager.preferences.first()
                if (prefs.remindersEnabled) {
                    ReminderScheduler.ensureChannel(context)
                    val canNotify = Build.VERSION.SDK_INT < 33 ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED
                    if (canNotify) {
                        val openIntent = PendingIntent.getActivity(
                            context,
                            8402,
                            Intent(context, MainActivity::class.java).apply {
                                action = ReminderScheduler.ACTION_OPEN_PLAN
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                            .setSmallIcon(R.drawable.ic_notification_book)
                            .setContentTitle(context.getString(R.string.notification_reminder_title))
                            .setContentText(context.getString(R.string.notification_reminder_body))
                            .setStyle(
                                NotificationCompat.BigTextStyle()
                                    .bigText(context.getString(R.string.notification_reminder_body))
                            )
                            .setContentIntent(openIntent)
                            .setAutoCancel(true)
                            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                            .build()
                        runCatching {
                            NotificationManagerCompat.from(context)
                                .notify(ReminderScheduler.NOTIFICATION_ID, notification)
                        }
                    }
                    ReminderScheduler.reschedule(context, prefs)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefs = PreferencesManager(context.applicationContext).preferences.first()
                ReminderScheduler.reschedule(context.applicationContext, prefs)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
