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
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log

class StayOnService : Service() {
    internal enum class EndReason { EXPIRED, SCREEN_OFF, TILE, NOTIFICATION, APP, SYSTEM, START_FAILED }

    private val handler = Handler(Looper.getMainLooper())
    private val settings by lazy { StayOnSettings(this) }
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val alarms by lazy { getSystemService(AlarmManager::class.java) }
    private var startedAt: Long? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var foreground = false
    private var notificationLocales = android.os.LocaleList.getEmptyLocaleList()

    private val expiry = Runnable { checkExpiry() }
    private val sessionEvents = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when {
                intent.action == Intent.ACTION_SCREEN_OFF && settings.stopOnScreenOff -> endSession(EndReason.SCREEN_OFF)
                intent.action == Intent.ACTION_SCREEN_ON -> scheduleHandlerExpiry(expiryAt())
                else -> checkExpiry()
            }
        }
    }
    private val preferenceChanges = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (startedAt == null) return@OnSharedPreferenceChangeListener
        when (key) {
            StayOnSettings.KEY_DURATION -> {
                scheduleExpiry()
                if (startedAt != null) updateNotification()
                postSessionUpdateIfActive()
            }
            StayOnSettings.KEY_NOTIFICATION_ACTION -> updateNotification()
            StayOnSettings.KEY_STOP_ON_SCREEN_OFF ->
                if (settings.stopOnScreenOff && !power.isInteractive) endSession(EndReason.SCREEN_OFF)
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
            ACTION_START -> startSession()
            ACTION_STOP -> endSession(EndReason.NOTIFICATION)
            ACTION_TOGGLE -> {
                if (startedAt == null) startSession() else endSession(EndReason.TILE)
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

        try {
            createNotificationChannel()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, buildNotification())
            }
            foreground = true
            // A window flag would only keep our own activity bright.
            wakeLock = power.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK, "StayOn:Display").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (problem: SecurityException) {
            Log.w(TAG, "Android rejected the foreground session", problem)
            endSession(EndReason.START_FAILED)
            return
        } catch (problem: IllegalStateException) {
            Log.w(TAG, "Unable to start the foreground session", problem)
            endSession(EndReason.START_FAILED)
            return
        }

        lastEndReason = null
        startedAt = SystemClock.elapsedRealtime()
        activeService = this
        if (!power.isInteractive && settings.stopOnScreenOff) {
            endSession(EndReason.SCREEN_OFF)
            return
        }
        scheduleExpiry()
        if (startedAt != null) updateNotification()
        StayOnTileService.refresh()
        postSessionUpdateIfActive()
    }

    private fun postSessionUpdateIfActive() {
        // A shorter duration or a tile query may already have ended the session.
        if (startedAt != null) handler.post { notifySessionListeners() }
    }

    private fun endSession(reason: EndReason) {
        if (startedAt != null || reason == EndReason.START_FAILED) clearSession(reason)
        stopSelf()
    }

    private fun clearSession(reason: EndReason) {
        lastEndReason = reason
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
            notifySessionListeners()
        }
    }

    override fun onDestroy() {
        settings.preferences.unregisterOnSharedPreferenceChangeListener(preferenceChanges)
        unregisterReceiver(sessionEvents)
        // A regular stop already cleared the session before stopSelf().
        if (startedAt != null) clearSession(EndReason.SYSTEM)
        super.onDestroy()
    }

    private fun expiryAt(): Long? {
        val start = startedAt ?: return null
        return sessionDeadline(start, settings.durationMinutes)
    }

    private fun checkExpiry(): Long? {
        val deadline = expiryAt() ?: return null
        if (SystemClock.elapsedRealtime() < deadline) return deadline
        endSession(EndReason.EXPIRED)
        return null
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
            endSession(EndReason.EXPIRED)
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

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (foreground && notificationLocales != newConfig.locales) {
            createNotificationChannel()
            updateNotification()
        }
    }

    private fun createNotificationChannel() {
        notificationLocales = resources.configuration.locales
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun buildNotification(): Notification {
        val openSettings = PendingIntent.getActivity(
            this, 0, Intent(this, SettingsActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_coffee_hot)
            .setContentTitle(getString(R.string.notification_title))
            .setContentIntent(openSettings)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)

        val deadline = expiryAt()
        if (deadline != null) {
            // Notification.when uses wall time. Session expiry uses the monotonic clock.
            val remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            notification.setWhen(System.currentTimeMillis() + remaining)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else if (startedAt != null) {
            notification.setContentText(getString(R.string.duration_unlimited))
        }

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

    companion object {
        private const val TAG = "StayOnService"
        private const val CHANNEL_ID = "session"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_START = "de.obxy.stayon.START"
        private const val ACTION_TOGGLE = "de.obxy.stayon.TOGGLE"
        private const val ACTION_STOP = "de.obxy.stayon.STOP"
        private const val ACTION_EXPIRY = "de.obxy.stayon.EXPIRY"

        // Activity, tile and service use the app process and Android's main thread.
        private var activeService: StayOnService? = null
        internal var lastEndReason: EndReason? = null
            private set
        private val sessionListeners = mutableSetOf<() -> Unit>()

        internal data class Session(val deadline: Long?, val totalMillis: Long?) {
            val remainingMillis = deadline?.let { (it - SystemClock.elapsedRealtime()).coerceAtLeast(0L) }
        }

        private fun notifySessionListeners() {
            sessionListeners.toList().forEach { listener -> listener() }
        }

        internal fun addSessionListener(listener: () -> Unit) {
            sessionListeners.add(listener)
        }

        internal fun removeSessionListener(listener: () -> Unit) {
            sessionListeners.remove(listener)
        }

        internal fun startIntent(context: Context): Intent =
            Intent(context, StayOnService::class.java).setAction(ACTION_START)

        internal fun toggleIntent(context: Context): Intent =
            Intent(context, StayOnService::class.java).setAction(ACTION_TOGGLE)

        // Resolve expiry before reporting state because Android can defer the alarm.
        private inline fun <T : Any> withActiveSession(action: (StayOnService, Long?) -> T): T? {
            val service = activeService ?: return null
            val deadline = service.checkExpiry()
            // Both unlimited and expired sessions have no deadline. Only expiry clears activeService.
            if (activeService !== service) return null
            return action(service, deadline)
        }

        internal fun isActive(): Boolean = withActiveSession { _, _ -> true } ?: false

        internal fun currentSession(): Session? = withActiveSession { service, deadline ->
            Session(deadline, deadline?.minus(requireNotNull(service.startedAt)))
        }

        internal fun dismissEndReason() {
            lastEndReason = null
        }

        internal fun reportStartFailure() {
            if (activeService != null) return
            lastEndReason = EndReason.START_FAILED
            notifySessionListeners()
        }

        internal fun endActiveSession(reason: EndReason = EndReason.APP): Boolean = withActiveSession { service, _ ->
            service.endSession(reason)
            true
        } ?: false

        internal fun refreshNotification() {
            activeService?.updateNotification()
        }
    }
}
