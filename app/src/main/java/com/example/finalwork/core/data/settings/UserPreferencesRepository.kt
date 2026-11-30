package com.example.finalwork.core.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** DataStore 文件名（偏好设置）。 */
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "focus_planet_prefs")

/**
 * 用户偏好：每日目标、提醒开关与提醒时间。
 * 成员 C（李逸凡）在我的页中读写，不修改本文件。
 */
data class UserPreferences(
    val dailyGoalMinutes: Int = DEFAULT_DAILY_GOAL_MINUTES,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = DEFAULT_REMINDER_HOUR,
    val reminderMinute: Int = 0
) {
    companion object {
        const val DEFAULT_DAILY_GOAL_MINUTES = 120
        const val DEFAULT_REMINDER_HOUR = 20
    }
}

class UserPreferencesRepository(private val context: Context) {

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            dailyGoalMinutes = prefs[KEY_DAILY_GOAL] ?: UserPreferences.DEFAULT_DAILY_GOAL_MINUTES,
            reminderEnabled = prefs[KEY_REMINDER_ENABLED] ?: false,
            reminderHour = prefs[KEY_REMINDER_HOUR] ?: UserPreferences.DEFAULT_REMINDER_HOUR,
            reminderMinute = prefs[KEY_REMINDER_MINUTE] ?: 0
        )
    }

    suspend fun setDailyGoal(minutes: Int) {
        context.dataStore.edit { it[KEY_DAILY_GOAL] = minutes.coerceIn(15, 600) }
    }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.dataStore.edit {
            it[KEY_REMINDER_ENABLED] = enabled
            it[KEY_REMINDER_HOUR] = hour
            it[KEY_REMINDER_MINUTE] = minute
        }
    }

    private companion object {
        val KEY_DAILY_GOAL = intPreferencesKey("daily_goal_minutes")
        val KEY_REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val KEY_REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val KEY_REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    }
}
