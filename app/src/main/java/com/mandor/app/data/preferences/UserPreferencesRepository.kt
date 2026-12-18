package com.mandor.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mandor_preferences")

data class AppPreferences(
    val dateFormatPattern: String = "dd MMMM yyyy",
    val weekStartDay: String = "MONDAY",
)

class UserPreferencesRepository(
    private val context: Context,
) {
    private object Keys {
        val DATE_FORMAT = stringPreferencesKey("date_format_pattern")
        val WEEK_START_DAY = stringPreferencesKey("week_start_day")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            dateFormatPattern = prefs[Keys.DATE_FORMAT] ?: "dd MMMM yyyy",
            weekStartDay = prefs[Keys.WEEK_START_DAY] ?: "MONDAY",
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
}
