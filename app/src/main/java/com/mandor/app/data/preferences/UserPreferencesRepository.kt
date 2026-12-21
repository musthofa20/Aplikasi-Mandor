package com.mandor.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mandor_preferences")

data class AppPreferences(
    val dateFormatPattern: String = "dd MMMM yyyy",
    val weekStartDay: String = "MONDAY",
    val attendanceReminderEnabled: Boolean = false,
    val attendanceReminderHour: Int = 17,
    val attendanceReminderMinute: Int = 0,
)

class UserPreferencesRepository(
    private val context: Context,
) {
    private object Keys {
        val DATE_FORMAT = stringPreferencesKey("date_format_pattern")
        val WEEK_START_DAY = stringPreferencesKey("week_start_day")
        val REMINDER_ENABLED = booleanPreferencesKey("attendance_reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("attendance_reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("attendance_reminder_minute")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            dateFormatPattern = prefs[Keys.DATE_FORMAT] ?: "dd MMMM yyyy",
            weekStartDay = prefs[Keys.WEEK_START_DAY] ?: "MONDAY",
            attendanceReminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            attendanceReminderHour = (prefs[Keys.REMINDER_HOUR] ?: 17).coerceIn(0, 23),
            attendanceReminderMinute = (prefs[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
        )
    }

    suspend fun setDateFormatPattern(pattern: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DATE_FORMAT] = pattern
        }
    }

    suspend fun setWeekStartDay(day: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WEEK_START_DAY] = day
        }
    }

    suspend fun setAttendanceReminder(
        enabled: Boolean,
        hour: Int,
        minute: Int,
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REMINDER_ENABLED] = enabled
            prefs[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }
}
