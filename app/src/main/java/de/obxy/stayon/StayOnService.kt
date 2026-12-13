package de.obxy.stayon

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log

class StayOnService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val settings by lazy { StayOnSettings(this) }
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val alarms by lazy { getSystemService(AlarmManager::class.java) }
    private var startedAt: Long? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var foreground = false

    private val expiry = Runnable { checkExpiry() }
    private val sessionEvents = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when {
                intent.action == Intent.ACTION_SCREEN_OFF && settings.stopOnScreenOff -> endSession()
                intent.action == Intent.ACTION_SCREEN_ON -> scheduleHandlerExpiry(expiryAt())
                else -> checkExpiry()
            }
        }
    }
    private val preferenceChanges = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (startedAt != null) {
            when (key) {
                StayOnSettings.KEY_DURATION -> {
                    scheduleExpiry()
                    if (startedAt != null) handler.post { notifySessionListeners() }
                }
                StayOnSettings.KEY_NOTIFICATION_ACTION -> updateNotification()
                StayOnSettings.KEY_STOP_ON_SCREEN_OFF ->
                    if (settings.stopOnScreenOff && !power.isInteractive) endSession()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(sessionEvents, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(ACTION_EXPIRY)
        }, Context.RECEIVER_NOT_EXPORTED)
        settings.preferences.registerOnSharedPreferenceChangeListener(preferenceChanges)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> endSession()
            ACTION_TOGGLE -> {
                if (startedAt == null) startSession() else endSession()
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @Suppress("DEPRECATION")
    @SuppressLint("WakelockTimeout") // A session can be unlimited and always releases the lock in clearSession.
    private fun startSession() {
        if (startedAt != null) return

        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW)
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, buildNotification())
            }
            foreground = true
            wakeLock = power.newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK, "StayOn:Display").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (problem: SecurityException) {
            Log.w(TAG, "Android rejected the foreground session", problem)
            endSession()
            return
        } catch (problem: IllegalStateException) {
            Log.w(TAG, "Unable to start the foreground session", problem)
            endSession()
            return
        }

        startedAt = SystemClock.elapsedRealtime()
        activeService = this
        if (!power.isInteractive && settings.stopOnScreenOff) {
            endSession()
            return
        }
        scheduleExpiry()
        StayOnTileService.refresh()
        if (startedAt != null) handler.post { notifySessionListeners() }
    }

    private fun endSession() {
        clearSession()
        stopSelf()
    }

    private fun clearSession() {
        cancelExpiry()
        startedAt = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        if (foreground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            foreground = false
        }
        val wasActive = activeService === this
        if (wasActive) activeService = null
        // isActive() can expire the session during a tile update. Refresh on the next loop turn.
        handler.post {
            StayOnTileService.refresh()
            if (wasActive) notifySessionListeners()
        }
    }

    override fun onDestroy() {
        settings.preferences.unregisterOnSharedPreferenceChangeListener(preferenceChanges)
        unregisterReceiver(sessionEvents)
        clearSession()
        super.onDestroy()
    }

    private fun expiryAt(): Long? {
        val start = startedAt ?: return null
        return sessionDeadline(start, settings.durationMinutes)
    }

    private fun checkExpiry() {
        val deadline = expiryAt() ?: return
        if (SystemClock.elapsedRealtime() >= deadline) endSession()
    }

    private fun scheduleExpiry() {
        alarms.cancel(expiryIntent())
        val deadline = expiryAt()
        scheduleHandlerExpiry(deadline)
        if (deadline != null && startedAt != null) {
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, deadline, expiryIntent())
        }
    }

    private fun scheduleHandlerExpiry(deadline: Long?) {
        handler.removeCallbacks(expiry)
        if (deadline == null) return
        val remaining = deadline - SystemClock.elapsedRealtime()
        if (remaining <= 0) {
            endSession()
            return
        }

        // Handler time excludes deep sleep. Rebase it on screen-on without replacing the alarm.
        handler.postDelayed(expiry, remaining)
    }

    private fun cancelExpiry() {
        handler.removeCallbacks(expiry)
        alarms.cancel(expiryIntent())
    }

    private fun expiryIntent(): PendingIntent = PendingIntent.getBroadcast(
        this, 0, Intent(ACTION_EXPIRY).setPackage(packageName), PendingIntent.FLAG_IMMUTABLE
    )

    private fun buildNotification(): Notification {
        val openSettings = PendingIntent.getActivity(
            this, 0, Intent(this, SettingsActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_eye)
            .setContentTitle(getString(R.string.notification_title))
            .setContentIntent(openSettings)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)

        if (settings.notificationAction) {
            val stop = PendingIntent.getService(
                this, 0, Intent(this, StayOnService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE
            )
            notification.addAction(Notification.Action.Builder(null, getString(R.string.deactivate), stop).build())
        }
        return notification.build()
    }

    private fun updateNotification() {
        if (notifications.areNotificationsEnabled()) {
            notifications.notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun notifySessionListeners() {
        sessionListeners.toList().forEach { listener -> listener() }
    }

    companion object {
        private const val TAG = "StayOnService"
        private const val CHANNEL_ID = "session"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_TOGGLE = "de.obxy.stayon.TOGGLE"
        private const val ACTION_STOP = "de.obxy.stayon.STOP"
        private const val ACTION_EXPIRY = "de.obxy.stayon.EXPIRY"

        // Activity, tile and service use the app process and Android's main thread.
        private var activeService: StayOnService? = null
        private val sessionListeners = mutableSetOf<() -> Unit>()

        internal data class Session(val deadline: Long?)

        internal fun addSessionListener(listener: () -> Unit) {
            sessionListeners.add(listener)
        }

        internal fun removeSessionListener(listener: () -> Unit) {
            sessionListeners.remove(listener)
        }

        internal fun toggleIntent(context: Context): Intent =
            Intent(context, StayOnService::class.java).setAction(ACTION_TOGGLE)

        internal fun isActive(): Boolean {
            val service = activeService ?: return false
            service.checkExpiry()
            return activeService === service
        }

        internal fun currentSession(): Session? =
            if (isActive()) Session(activeService?.expiryAt()) else null

        internal fun endActiveSession(): Boolean {
            val service = activeService ?: return false
            service.checkExpiry()
            if (activeService !== service) return false
            service.endSession()
            return true
        }

        internal fun refreshNotification() {
            activeService?.updateNotification()
        }
    }
}
