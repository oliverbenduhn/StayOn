package de.obxy.stayon

import android.content.Context

internal class StayOnSettings(context: Context) {
    val preferences = context.getSharedPreferences("stay_on", Context.MODE_PRIVATE)

    var durationMinutes: Int
        get() = preferences.getInt(KEY_DURATION, 0)
        set(value) = preferences.edit().putInt(KEY_DURATION, value).apply()

    var stopOnScreenOff: Boolean
        get() = preferences.getBoolean(KEY_STOP_ON_SCREEN_OFF, true)
        set(value) = preferences.edit().putBoolean(KEY_STOP_ON_SCREEN_OFF, value).apply()

    var notificationAction: Boolean
        get() = preferences.getBoolean(KEY_NOTIFICATION_ACTION, true)
        set(value) = preferences.edit().putBoolean(KEY_NOTIFICATION_ACTION, value).apply()

    companion object {
        val durationChoices = listOf(0, 15, 30, 60, 120)
        const val KEY_DURATION = "duration_minutes"
        const val KEY_STOP_ON_SCREEN_OFF = "stop_on_screen_off"
        const val KEY_NOTIFICATION_ACTION = "notification_action"
    }
}
