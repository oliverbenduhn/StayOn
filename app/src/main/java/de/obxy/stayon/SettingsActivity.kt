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
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.Switch
import android.widget.Toast

class SettingsActivity : Activity() {
    private val settings by lazy { StayOnSettings(this) }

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
        findViewById<View>(R.id.add_tile).setOnClickListener { addTile() }

        val spinner = findViewById<Spinner>(R.id.duration_value)
        val labels = StayOnSettings.durationChoices.map { minutes ->
            when (minutes) {
                0 -> getString(R.string.duration_unlimited)
                120 -> getString(R.string.duration_hours)
                else -> resources.getQuantityString(R.plurals.duration_minutes, minutes, minutes)
            }
        }
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.setSelection(StayOnSettings.durationChoices.indexOf(settings.durationMinutes).coerceAtLeast(0))
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                settings.durationMinutes = StayOnSettings.durationChoices[position]
            }
            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }

        findViewById<Switch>(R.id.stop_on_screen_off).apply {
            isChecked = settings.stopOnScreenOff
            setOnCheckedChangeListener { _, enabled -> settings.stopOnScreenOff = enabled }
        }
        findViewById<Switch>(R.id.notification_action).apply {
            isChecked = settings.notificationAction
            setOnCheckedChangeListener { _, enabled -> settings.notificationAction = enabled }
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
        refreshPermissionButton()
    }

    @Suppress("DEPRECATION")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            refreshPermissionButton()
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                StayOnService.refreshNotification()
            }
        }
    }

    private fun refreshPermissionButton() {
        findViewById<View>(R.id.notification_permission).visibility =
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                View.GONE
            } else {
                View.VISIBLE
            }
    }

    private fun addTile() {
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, StayOnTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_eye),
            mainExecutor
        ) { result ->
            val feedback = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED,
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> R.string.tile_added
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> return@requestAddTileService
                else -> R.string.tile_add_error
            }
            Toast.makeText(this, feedback, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val REQUEST_NOTIFICATIONS = 1
    }
}
