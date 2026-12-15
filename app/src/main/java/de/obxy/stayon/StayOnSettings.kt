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

    var notificationPermissionDenied: Boolean
        get() = preferences.getBoolean(KEY_NOTIFICATION_PERMISSION_DENIED, false)
        set(value) = preferences.edit().putBoolean(KEY_NOTIFICATION_PERMISSION_DENIED, value).apply()

    var notificationOfferShown: Boolean
        get() = preferences.getBoolean(KEY_NOTIFICATION_OFFER_SHOWN, false)
        set(value) = preferences.edit().putBoolean(KEY_NOTIFICATION_OFFER_SHOWN, value).apply()

    var tileAdditionConfirmed: Boolean
        // Earlier versions recorded the addition but did not observe removals.
        get() = preferences.getBoolean(KEY_TILE_PRESENCE_TRACKED, false) &&
            preferences.getBoolean(KEY_TILE_ADDITION_CONFIRMED, false)
        set(value) = preferences.edit()
            .putBoolean(KEY_TILE_PRESENCE_TRACKED, true)
            .putBoolean(KEY_TILE_ADDITION_CONFIRMED, value)
            .apply()

    companion object {
        val durationChoices = listOf(0, 15, 30, 60, 120)
        const val KEY_DURATION = "duration_minutes"
        const val KEY_STOP_ON_SCREEN_OFF = "stop_on_screen_off"
        const val KEY_NOTIFICATION_ACTION = "notification_action"
        private const val KEY_NOTIFICATION_OFFER_SHOWN = "notification_offer_shown"
        private const val KEY_NOTIFICATION_PERMISSION_DENIED = "notification_permission_denied"
        const val KEY_TILE_ADDITION_CONFIRMED = "tile_addition_confirmed"
        const val KEY_TILE_PRESENCE_TRACKED = "tile_presence_tracked"
    }
}
