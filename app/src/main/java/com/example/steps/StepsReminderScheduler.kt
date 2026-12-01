package com.example.steps

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class StepsReminderScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun ensureChannel() {
        val existing = notificationManager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.steps_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.steps_channel_description)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun isReminderEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, true)

    fun getReminderMinutesOfDay(): Int =
        prefs.getInt(KEY_MINUTES_OF_DAY, DEFAULT_REMINDER_MINUTES).coerceIn(0, 23 * 60 + 59)

    fun setReminderConfig(enabled: Boolean, minutesOfDay: Int = getReminderMinutesOfDay()) {
        val safeMinutes = minutesOfDay.coerceIn(0, 23 * 60 + 59)
        prefs.edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putInt(KEY_MINUTES_OF_DAY, safeMinutes)
            .apply()
        if (enabled) {
            scheduleNextReminder()
        } else {
            cancelReminder()
            dismissNotification()
        }
    }

    fun canScheduleExactAlarms(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

    fun scheduleNextReminder(nowMs: Long = System.currentTimeMillis()) {
        if (!isReminderEnabled()) {
            cancelReminder()
            return
        }
        val triggerMs = computeNextTriggerEpochMs(
            minutesOfDay = getReminderMinutesOfDay(),
            nowMs = nowMs,
            zoneId = ZoneId.systemDefault()
        )
        val pending = reminderPendingIntent()
        alarmManager.cancel(pending)
        if (canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMs,
                pending
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMs,
                pending
            )
        }
    }

    fun cancelReminder() {
        alarmManager.cancel(reminderPendingIntent())
    }

    fun dismissNotification() {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun evaluateAndNotifyIfIncomplete(
        stepsToday: Long,
        stepGoal: Int,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): Boolean {
        if (stepGoal > 0 && stepsToday >= stepGoal) {
            dismissNotification()
            return false
        }
        val lastNotifiedDay = prefs.getLong(KEY_LAST_NOTIFIED_DAY, -1L)
        if (!shouldNotifyForSteps(
                enabled = isReminderEnabled(),
                stepsToday = stepsToday,
                stepGoal = stepGoal,
                lastNotifiedDay = lastNotifiedDay,
                todayEpochDay = todayEpochDay
            )
        ) {
            return false
        }
        ensureChannel()
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return false
        }

        val remaining = (stepGoal - stepsToday).coerceAtLeast(1L)
        val openAppIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_APP,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "%,d steps left today".format(remaining)
        val body = "You're at %,d / %,d steps. A short walk before midnight closes your ring!".format(
            stepsToday.coerceAtLeast(0L),
            stepGoal
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .build()

        val posted = runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)

        if (posted) {
            prefs.edit().putLong(KEY_LAST_NOTIFIED_DAY, todayEpochDay).apply()
        }
        return posted
    }

    private fun reminderPendingIntent(): PendingIntent {
        val intent = Intent(context, StepsReminderReceiver::class.java).apply {
            action = StepsReminderReceiver.ACTION_STEPS_EVENING_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_ALARM_REMINDER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_ID = "kinetix_steps"
        const val PREFS_NAME = "kinetix_ui_prefs"
        const val KEY_ENABLED = "steps_reminder_enabled"
        const val KEY_MINUTES_OF_DAY = "steps_reminder_minutes"
        const val KEY_LAST_NOTIFIED_DAY = "steps_reminder_last_notified_day"
        const val DEFAULT_REMINDER_MINUTES = 20 * 60 + 30 // 8:30 PM

        private const val NOTIFICATION_ID = 4201
        private const val REQ_ALARM_REMINDER = 5201
        private const val REQ_OPEN_APP = 5202

        fun shouldNotifyForSteps(
            enabled: Boolean,
            stepsToday: Long,
            stepGoal: Int,
            lastNotifiedDay: Long,
            todayEpochDay: Long
        ): Boolean {
            if (!enabled) return false
            if (stepGoal <= 0) return false
            if (stepsToday >= stepGoal) return false
            if (lastNotifiedDay == todayEpochDay) return false
            return true
        }

        fun computeNextTriggerEpochMs(
            minutesOfDay: Int,
            nowMs: Long = System.currentTimeMillis(),
            zoneId: ZoneId = ZoneId.systemDefault()
        ): Long {
            val safe = minutesOfDay.coerceIn(0, 23 * 60 + 59)
            val hour = safe / 60
            val minute = safe % 60
            val nowZoned = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zoneId)
            var candidate = nowZoned
                .withHour(hour)
                .withMinute(minute)
                .withSecond(0)
                .withNano(0)
            if (candidate.toInstant().toEpochMilli() <= nowMs + 5_000L) {
                candidate = candidate.plusDays(1)
            }
            return candidate.toInstant().toEpochMilli()
        }
    }
}
