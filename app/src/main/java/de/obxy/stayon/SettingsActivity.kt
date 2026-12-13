package de.obxy.stayon

import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView

class SettingsActivity : Activity() {
    private val settings by lazy { StayOnSettings(this) }
    private lateinit var durationOptions: RadioGroup
    private lateinit var stopOnScreenOff: Switch
    private lateinit var notificationAction: Switch
    private lateinit var sessionState: TextView
    private lateinit var sessionDetail: TextView
    private val refreshSession = Runnable { showSession() }
    private val sessionListener: () -> Unit = { showSession() }

    @Suppress("DEPRECATION") // Older Android versions need explicit edge-to-edge opt-in.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            window.setDecorFitsSystemWindows(false)
        }
        setContentView(R.layout.settings)
        findViewById<View>(R.id.settings_content).setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        sessionState = findViewById(R.id.session_state)
        sessionDetail = findViewById(R.id.session_detail)
        val addTileButton = findViewById<Button>(R.id.add_tile)
        addTileButton.setOnClickListener { addTile(addTileButton) }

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
                showSession()
            }
        }

        stopOnScreenOff = findViewById<Switch>(R.id.stop_on_screen_off).apply {
            setOnClickListener { settings.stopOnScreenOff = isChecked }
        }
        notificationAction = findViewById<Switch>(R.id.notification_action).apply {
            setOnClickListener { settings.notificationAction = isChecked }
        }
        findViewById<View>(R.id.notification_permission).setOnClickListener {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        }
        findViewById<View>(R.id.notification_settings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        }
    }

    override fun onResume() {
        super.onResume()
        durationOptions.check(durationOptions.findViewWithTag<View>(settings.durationMinutes)?.id ?: View.NO_ID)
        stopOnScreenOff.isChecked = settings.stopOnScreenOff
        notificationAction.isChecked = settings.notificationAction
        showTileConfirmation()
        refreshPermission()
        StayOnService.addSessionListener(sessionListener)
        showSession()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) showTileConfirmation()
    }

    override fun onPause() {
        StayOnService.removeSessionListener(sessionListener)
        sessionDetail.removeCallbacks(refreshSession)
        super.onPause()
    }

    @Suppress("DEPRECATION")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            refreshPermission()
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                StayOnService.refreshNotification()
            }
        }
    }

    private fun durationLabel(minutes: Int): String = when (minutes) {
        0 -> getString(R.string.duration_unlimited)
        120 -> getString(R.string.duration_hours)
        else -> resources.getQuantityString(R.plurals.duration_minutes, minutes, minutes)
    }

    private fun showSession() {
        sessionDetail.removeCallbacks(refreshSession)
        val session = StayOnService.currentSession()
        val active = session != null
        if (sessionState.isActivated != active) {
            sessionState.isActivated = active
            sessionState.setText(if (active) R.string.tile_active else R.string.tile_inactive)
        }
        if (session == null) {
            sessionDetail.visibility = View.GONE
            return
        }
        sessionDetail.visibility = View.VISIBLE
        val deadline = session.deadline
        if (deadline == null) {
            sessionDetail.setText(R.string.duration_unlimited)
            return
        }

        val remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(1L)
        val minutesRemaining = ((remaining - 1) / MILLIS_PER_MINUTE + 1).toInt()
        sessionDetail.text = if (minutesRemaining == 1) {
            getString(R.string.session_last_minute)
        } else {
            val minutes = resources.getQuantityString(R.plurals.duration_minutes, minutesRemaining, minutesRemaining)
            getString(R.string.session_remaining, minutes)
        }
        sessionDetail.postDelayed(refreshSession, (remaining - 1) % MILLIS_PER_MINUTE + 1)
    }

    private fun refreshPermission() {
        val granted = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        findViewById<TextView>(R.id.notification_status)
            .setText(if (granted) R.string.notification_allowed else R.string.notification_blocked)
        findViewById<View>(R.id.notification_permission).visibility = if (granted) View.GONE else View.VISIBLE
    }

    private fun addTile(button: Button) {
        val feedback = findViewById<TextView>(R.id.tile_feedback)
        feedback.visibility = View.GONE
        button.isEnabled = false
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, StayOnTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_eye),
            mainExecutor
        ) { result ->
            button.isEnabled = true
            when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED,
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> {
                    settings.tileAdditionConfirmed = true
                    showTileConfirmation()
                }
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit
                else -> feedback.visibility = View.VISIBLE
            }
        }
    }

    private fun showTileConfirmation() {
        val added = settings.tileAdditionConfirmed
        findViewById<View>(R.id.add_tile).visibility = if (added) View.GONE else View.VISIBLE
        findViewById<View>(R.id.tile_confirmation).visibility = if (added) View.VISIBLE else View.GONE
    }

    companion object {
        private const val REQUEST_NOTIFICATIONS = 1
        private const val MILLIS_PER_MINUTE = 60_000L
    }
}
