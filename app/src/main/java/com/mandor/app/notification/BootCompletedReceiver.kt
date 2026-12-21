package com.mandor.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mandor.app.MandorApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? MandorApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = app.container.userPreferencesRepository.preferences.first()
                if (prefs.attendanceReminderEnabled) {
                    AttendanceReminderScheduler.schedule(
                        context = context.applicationContext,
                        hour = prefs.attendanceReminderHour,
                        minute = prefs.attendanceReminderMinute,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
