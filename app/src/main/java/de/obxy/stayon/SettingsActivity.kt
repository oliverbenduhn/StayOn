package de.obxy.stayon

import android.Manifest
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.Animatable
import android.graphics.drawable.Icon
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView
import de.obxy.stayon.StayOnService.EndReason

class SettingsActivity : Activity() {
    private val settings by lazy { StayOnSettings(this) }
    private lateinit var durationOptions: RadioGroup
    private lateinit var stopOnScreenOff: Switch
    private lateinit var notificationAction: Switch
    private lateinit var mascot: ImageView
    private var sessionVisible = false
    private var mascotResource = 0
    private lateinit var sessionState: TextView
    private lateinit var sessionDetail: TextView
    private lateinit var sessionTimeAccessibility: View
    private var countdownSeconds = 0L
    private lateinit var sessionProgress: ProgressBar
    private lateinit var endSession: Button
    private val refreshSession = Runnable { showSession() }
    private val sessionListener: () -> Unit = { showSession() }
    private var notificationPermissionGranted: Boolean? = null
    private enum class NotificationRequest { IDLE, REQUESTED, DIALOG_SHOWN }

    private var showingTileSuccess = false
    private var offeringNotifications = false
    private var notificationRequest = NotificationRequest.IDLE
    private val tilePresenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == StayOnSettings.KEY_TILE_ADDITION_CONFIRMED || key == StayOnSettings.KEY_TILE_PRESENCE_TRACKED) {
            if (settings.tileAdditionConfirmed) StayOnService.dismissEndReason()
            if (findViewById<View>(R.id.add_tile).isEnabled) showSession()
        }
    }

    @Suppress("DEPRECATION") // Older Android versions need explicit edge-to-edge opt-in.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            window.setDecorFitsSystemWindows(false)
        }
        setContentView(R.layout.settings)
        val version = packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)).versionName
        findViewById<TextView>(R.id.app_version).apply {
            if (version == null) visibility = View.GONE else text = getString(R.string.app_version, version)
        }
        offeringNotifications = savedInstanceState?.getBoolean("offering_notifications") == true
        showingTileSuccess = offeringNotifications
        findViewById<View>(R.id.settings_content).setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            // ScrollView can scroll keyboard focus underneath its own padding.
            // Keep the whole scrolling viewport inside the safe area instead.
            view.layoutParams = (view.layoutParams as ViewGroup.MarginLayoutParams).apply {
                setMargins(bars.left, bars.top, bars.right, bars.bottom)
            }
            insets
        }
        mascot = findViewById(R.id.mascot)
        mascot.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateMotion() }
        findViewById<View>(R.id.settings_content).setOnScrollChangeListener { _, _, _, _, _ -> updateMotion() }
        sessionState = findViewById(R.id.session_state)
        sessionDetail = findViewById(R.id.session_detail)
        sessionProgress = findViewById(R.id.session_progress)
        sessionTimeAccessibility = findViewById(R.id.session_time_accessibility)
        // Keep the spoken value stable while focused. The visual timer still advances.
        sessionTimeAccessibility.accessibilityDelegate = object : View.AccessibilityDelegate() {
            private var focusedLabel: CharSequence? = null

            private fun label(): CharSequence =
                if (sessionProgress.visibility == View.VISIBLE) {
                    getString(R.string.session_remaining, spokenDuration(countdownSeconds))
                } else sessionDetail.text

            override fun sendAccessibilityEventUnchecked(host: View, event: AccessibilityEvent) {
                when (event.eventType) {
                    AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED -> focusedLabel = label()
                    AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED -> focusedLabel = null
                }
                super.sendAccessibilityEventUnchecked(host, event)
            }

            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.contentDescription = focusedLabel ?: label()
            }
        }
        endSession = findViewById<Button>(R.id.end_session).apply {
            setOnClickListener {
                if (StayOnService.endActiveSession()) performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            }
        }
        findViewById<View>(R.id.start_session).setOnClickListener {
            if (settings.tileAdditionConfirmed && !StayOnService.isActive()) {
                try {
                    startForegroundService(StayOnService.startIntent(this))
                } catch (problem: IllegalStateException) {
                    reportSessionStartFailure(problem)
                } catch (problem: SecurityException) {
                    reportSessionStartFailure(problem)
                }
            }
        }
        val addTileButton = findViewById<Button>(R.id.add_tile)
        addTileButton.setOnClickListener { addTile(addTileButton) }

        setupDurationOptions()
        setupSwitches()
        setupNotificationActions()
        findViewById<View>(R.id.privacy).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.privacy)
                .setMessage(R.string.privacy_notice)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private fun reportSessionStartFailure(problem: RuntimeException) {
        Log.w("StayOnSettings", "Unable to start StayOn from the app", problem)
        StayOnService.reportStartFailure()
    }

    private fun setupDurationOptions() {
        durationOptions = findViewById(R.id.duration_value)
        for (minutes in StayOnSettings.durationChoices) {
            val option = layoutInflater.inflate(R.layout.duration_option, durationOptions, false) as RadioButton
            option.id = View.generateViewId()
            option.isSaveEnabled = false
            option.tag = minutes
            option.text = durationLabel(minutes)
            durationOptions.addView(option)
        }
        durationOptions.setOnCheckedChangeListener { group, checkedId ->
            val minutes = group.findViewById<RadioButton>(checkedId)?.tag as? Int
            if (minutes != null && minutes != settings.durationMinutes) {
                settings.durationMinutes = minutes
                group.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
    }

    private fun setupSwitches() {
        stopOnScreenOff = findViewById<Switch>(R.id.stop_on_screen_off).apply {
            isSaveEnabled = false
            setOnCheckedChangeListener { _, checked ->
                if (checked != settings.stopOnScreenOff) {
                    settings.stopOnScreenOff = checked
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            }
        }
        notificationAction = findViewById<Switch>(R.id.notification_action).apply {
            isSaveEnabled = false
            setOnCheckedChangeListener { _, checked ->
                if (checked != settings.notificationAction) {
                    settings.notificationAction = checked
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            }
        }
    }

    private fun setupNotificationActions() {
        findViewById<View>(R.id.skip_notifications).setOnClickListener { finishSetup() }
        val allow = View.OnClickListener {
            settings.notificationOfferShown = true
            finishSetup()
            notificationRequest = NotificationRequest.REQUESTED
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        }
        findViewById<View>(R.id.notification_permission).setOnClickListener(allow)
        findViewById<View>(R.id.allow_notifications).setOnClickListener(allow)
        findViewById<View>(R.id.notification_settings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("offering_notifications", offeringNotifications)
    }

    override fun onStart() {
        super.onStart()
        settings.preferences.registerOnSharedPreferenceChangeListener(tilePresenceListener)
        showTileConfirmation()
    }

    override fun onResume() {
        super.onResume()
        durationOptions.check(durationOptions.findViewWithTag<View>(settings.durationMinutes)?.id ?: View.NO_ID)
        stopOnScreenOff.isChecked = settings.stopOnScreenOff
        notificationAction.isChecked = settings.notificationAction
        refreshPermission()
        sessionVisible = true
        StayOnService.addSessionListener(sessionListener)
        showSession()
    }

    override fun onPause() {
        sessionVisible = false
        (mascot.drawable as? Animatable)?.stop()
        mascot.animate().cancel()
        mascot.alpha = 1f
        StayOnService.removeSessionListener(sessionListener)
        sessionDetail.removeCallbacks(refreshSession)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus && notificationRequest == NotificationRequest.REQUESTED) {
            notificationRequest = NotificationRequest.DIALOG_SHOWN
        }
    }

    override fun onStop() {
        settings.preferences.unregisterOnSharedPreferenceChangeListener(tilePresenceListener)
        super.onStop()
    }

    @Suppress("DEPRECATION")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_NOTIFICATIONS) return

        val request = notificationRequest
        notificationRequest = NotificationRequest.IDLE
        when (grantResults.firstOrNull()) {
            PackageManager.PERMISSION_DENIED -> {
                // Closing the first dialog can also return DENIED without changing the permission.
                if (request == NotificationRequest.REQUESTED ||
                    shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                ) {
                    settings.notificationPermissionDenied = true
                }
            }
            PackageManager.PERMISSION_GRANTED -> settings.notificationPermissionDenied = false
        }
        refreshPermission()
    }

    private fun durationLabel(minutes: Int): String = when (minutes) {
        0 -> getString(R.string.duration_unlimited)
        120 -> getString(R.string.duration_hours)
        else -> resources.getQuantityString(R.plurals.duration_minutes, minutes, minutes)
    }

    private fun spokenDuration(seconds: Long): String {
        val measures = buildList {
            if (seconds >= 3600) add(Measure(seconds / 3600, MeasureUnit.HOUR))
            if (seconds / 60 % 60 != 0L) add(Measure(seconds / 60 % 60, MeasureUnit.MINUTE))
            if (seconds % 60 != 0L || isEmpty()) add(Measure(seconds % 60, MeasureUnit.SECOND))
        }
        return MeasureFormat.getInstance(resources.configuration.locales[0], MeasureFormat.FormatWidth.WIDE)
            .formatMeasures(*measures.toTypedArray())
    }

    private fun showSession() {
        sessionDetail.removeCallbacks(refreshSession)
        val session = StayOnService.currentSession()
        val active = session != null
        sessionTimeAccessibility.visibility = if (active) View.VISIBLE else View.GONE
        sessionProgress.visibility = if (session?.deadline != null) View.VISIBLE else View.GONE
        endSession.visibility = if (active) View.VISIBLE else View.GONE
        showTileConfirmation(active)
        val reason = StayOnService.lastEndReason
        showMascot(when {
            active && ValueAnimator.areAnimatorsEnabled() -> R.drawable.mascot_awake
            active -> R.drawable.mascot_active
            showingTileSuccess -> R.drawable.mascot_success
            reason == EndReason.START_FAILED -> R.drawable.mascot_error
            reason != null -> R.drawable.mascot_inactive
            else -> R.drawable.mascot_ready
        })
        val status = when (reason) {
            EndReason.EXPIRED -> R.string.session_expired
            EndReason.SCREEN_OFF -> R.string.session_locked
            EndReason.TILE -> R.string.session_tile
            EndReason.NOTIFICATION -> R.string.session_notification
            EndReason.APP -> R.string.session_app
            EndReason.SYSTEM -> R.string.session_system
            EndReason.START_FAILED -> R.string.session_failed
            null -> if (active) R.string.tile_active else null
        }
        sessionState.isActivated = active
        sessionState.visibility = if (status == null) View.GONE else View.VISIBLE
        if (status != null && sessionState.text != getString(status)) sessionState.setText(status)
        if (session == null) {
            sessionDetail.visibility = View.GONE
            return
        }
        sessionDetail.visibility = View.VISIBLE
        val remaining = session.remainingMillis
        if (remaining == null) {
            sessionDetail.setText(R.string.duration_unlimited)
            return
        }

        val seconds = (remaining + 999) / 1000
        countdownSeconds = seconds
        val locale = resources.configuration.locales[0]
        sessionDetail.text = if (seconds >= 3600) {
            String.format(locale, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
        } else {
            String.format(locale, "%02d:%02d", seconds / 60, seconds % 60)
        }
        sessionProgress.max = requireNotNull(session.totalMillis).toInt()
        sessionProgress.progress = remaining.toInt()
        // Count partial seconds up and realign after delayed frames or sleep.
        if (sessionVisible) sessionDetail.postDelayed(refreshSession, (remaining - 1).coerceAtLeast(0) % 1000 + 1)
    }

    private fun showMascot(resource: Int) {
        if (resource != mascotResource) {
            (mascot.drawable as? Animatable)?.stop()
            mascot.setImageResource(resource)
            if (mascotResource != 0 && ValueAnimator.areAnimatorsEnabled()) {
                mascot.alpha = 0.6f
                mascot.animate().alpha(1f).setDuration(180).start()
            }
            mascotResource = resource
        }
        updateMotion()
    }

    private fun updateMotion() {
        val animation = mascot.drawable as? Animatable ?: return
        if (sessionVisible && mascot.getGlobalVisibleRect(Rect()) && ValueAnimator.areAnimatorsEnabled()) {
            if (!animation.isRunning) animation.start()
        } else {
            animation.stop()
        }
    }

    private fun refreshPermission() {
        val granted = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (granted && offeringNotifications) finishSetup()
        val useSettings = !granted && settings.notificationPermissionDenied &&
            !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        val status = when {
            granted -> R.string.notification_allowed
            useSettings -> R.string.notification_blocked_settings
            else -> R.string.notification_blocked
        }
        findViewById<TextView>(R.id.notification_status).setText(status)
        findViewById<View>(R.id.notification_permission).visibility = if (granted || useSettings) View.GONE else View.VISIBLE
        if (granted && notificationPermissionGranted == false) StayOnService.refreshNotification()
        notificationPermissionGranted = granted
    }

    private fun addTile(button: Button) {
        val feedback = findViewById<TextView>(R.id.tile_feedback)
        feedback.visibility = View.GONE
        button.isEnabled = false
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, StayOnTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_coffee_cold),
            mainExecutor
        ) { result ->
            button.isEnabled = true
            when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> tileAdded()
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> {
                    settings.tileAdditionConfirmed = true
                    showTileConfirmation()
                }
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit
                else -> feedback.visibility = View.VISIBLE
            }
        }
    }

    private fun tileAdded() {
        StayOnService.dismissEndReason()
        offeringNotifications = !settings.notificationOfferShown && !settings.notificationPermissionDenied &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        settings.notificationOfferShown = true
        showingTileSuccess = true
        settings.tileAdditionConfirmed = true
        showSession()
        val confirmation = findViewById<View>(R.id.tile_confirmation)
        confirmation.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        if (ValueAnimator.areAnimatorsEnabled()) {
            confirmation.alpha = 0.75f
            confirmation.animate().alpha(1f).setDuration(180).start()
        }
        if (!offeringNotifications) confirmation.postDelayed({ finishSetup() }, 1200)
    }

    private fun finishSetup() {
        if (!showingTileSuccess) return
        offeringNotifications = false
        showingTileSuccess = false
        showSession()
    }

    private fun showTileConfirmation(active: Boolean = StayOnService.isActive()) {
        val added = settings.tileAdditionConfirmed
        val idle = !active && StayOnService.lastEndReason == null
        if (!added || !idle) {
            offeringNotifications = false
            showingTileSuccess = false
        }
        findViewById<View>(R.id.purpose).visibility = if (idle) View.VISIBLE else View.GONE
        findViewById<View>(R.id.add_tile).visibility = if (added) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tile_confirmation).apply {
            visibility = if (added && idle) View.VISIBLE else View.GONE
            val label = getString(if (showingTileSuccess) R.string.tile_added else R.string.tile_ready)
            if (text != label) text = label
        }
        findViewById<TextView>(R.id.tile_instructions).apply {
            visibility = if (added && active) View.GONE else View.VISIBLE
            val help = when {
                offeringNotifications -> R.string.notification_offer
                added -> R.string.tile_ready_help
                else -> R.string.tile_instructions
            }
            val message = getString(help)
            if (text != message) text = message
        }
        val offer = if (offeringNotifications) View.VISIBLE else View.GONE
        findViewById<View>(R.id.allow_notifications).visibility = offer
        findViewById<View>(R.id.skip_notifications).visibility = offer
        findViewById<View>(R.id.start_session).visibility = if (added && !active) View.VISIBLE else View.GONE
        if (added) findViewById<View>(R.id.tile_feedback).visibility = View.GONE
    }

    companion object {
        private const val REQUEST_NOTIFICATIONS = 1
    }
}
