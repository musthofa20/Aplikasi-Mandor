package com.mandor.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mandor.app.data.preferences.AppPreferences
import com.mandor.app.data.preferences.UserPreferencesRepository
import com.mandor.app.notification.AttendanceReminderNotifier
import com.mandor.app.notification.AttendanceReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = userPreferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppPreferences(),
        )

    fun setDateFormatPattern(pattern: String) {
        viewModelScope.launch {
            userPreferencesRepository.setDateFormatPattern(pattern)
        }
    }

    fun setWeekStartDay(day: String) {
        viewModelScope.launch {
            userPreferencesRepository.setWeekStartDay(day)
        }
    }

    fun updateAttendanceReminder(
        context: Context,
        enabled: Boolean,
        hour: Int = preferences.value.attendanceReminderHour,
        minute: Int = preferences.value.attendanceReminderMinute,
    ) {
        viewModelScope.launch {
            userPreferencesRepository.setAttendanceReminder(
                enabled = enabled,
                hour = hour,
                minute = minute,
            )
            if (enabled) {
                AttendanceReminderScheduler.schedule(context, hour, minute)
            } else {
                AttendanceReminderScheduler.cancel(context)
            }
        }
    }

    fun sendTestNotification(context: Context) {
        AttendanceReminderNotifier.showReminder(
            context = context,
            message = "Ini notifikasi uji pengingat absensi MANDOR.",
        )
    }

    class Factory(
        private val userPreferencesRepository: UserPreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
                return SettingsViewModel(userPreferencesRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
