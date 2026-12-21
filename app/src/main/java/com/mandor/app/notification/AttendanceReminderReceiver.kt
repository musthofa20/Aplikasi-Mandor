package com.mandor.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mandor.app.MandorApplication
import com.mandor.app.core.util.MandorDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AttendanceReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? MandorApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = app.container
                val prefs = container.userPreferencesRepository.preferences.first()
                if (!prefs.attendanceReminderEnabled) return@launch

                AttendanceReminderScheduler.schedule(
                    context = context.applicationContext,
                    hour = prefs.attendanceReminderHour,
                    minute = prefs.attendanceReminderMinute,
                )

                val today = MandorDateTime.todayIso()
                val activeEmployees = container.database.employeeDao().observeActiveEmployees().first()
                val todayAttendances = container.database.attendanceDao().observeByDate(today).first()
                val recordedIds = todayAttendances.map { it.employeeId }.toSet()
                val unrecordedCount = activeEmployees.count { it.id !in recordedIds }

                val message = when {
                    activeEmployees.isEmpty() ->
                        "Jangan lupa cek data pekerja dan absensi hari ini ($today)."
                    unrecordedCount > 0 ->
                        "Ada $unrecordedCount pekerja aktif yang belum dicatat absensinya hari ini ($today)."
                    else -> return@launch
                }

                AttendanceReminderNotifier.showReminder(
                    context = context.applicationContext,
                    message = message,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
