package com.mandor.app.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.mandor.app.core.util.MandorDateTime
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime

object AttendanceReminderScheduler {
    private const val REQUEST_CODE = 1001

    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        now: Instant = Instant.now(),
    ): Long {
        val clampedHour = hour.coerceIn(0, 23)
        val clampedMinute = minute.coerceIn(0, 59)
        val zonedNow = now.atZone(MandorDateTime.JAKARTA_ZONE)
        var target: ZonedDateTime = zonedNow
            .toLocalDate()
            .atTime(LocalTime.of(clampedHour, clampedMinute))
            .atZone(MandorDateTime.JAKARTA_ZONE)

        if (!target.toInstant().isAfter(now)) {
            target = target.plusDays(1)
        }
        return target.toInstant().toEpochMilli()
    }

    fun schedule(
        context: Context,
        hour: Int,
        minute: Int,
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildPendingIntent(context)
        val triggerAtMillis = computeNextTriggerMillis(hour = hour, minute = minute)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
        )
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildPendingIntent(context))
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AttendanceReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
