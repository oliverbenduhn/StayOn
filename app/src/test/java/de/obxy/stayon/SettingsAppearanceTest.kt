package de.obxy.stayon

import android.graphics.Color
import android.view.View
import android.widget.Switch
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SettingsAppearanceTest {
    @Test
    @Config(qualifiers = "w320dp-h480dp-notnight-mdpi")
    fun compactPhoneUsesLightPalette() = checkSettings("#EDF3FF", "#0C214E", "#154AEA")

    @Test
    @Config(qualifiers = "w960dp-h600dp-land-night-mdpi")
    fun landscapeTabletUsesDarkPalette() = checkSettings("#0D1528", "#EDF3FF", "#92BAFF")

    private fun checkSettings(background: String, ink: String, accent: String) {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            assertEquals(Color.parseColor(background), activity.getColor(R.color.paper))
            assertEquals(Color.parseColor(ink), activity.findViewById<TextView>(R.id.sheet_title).currentTextColor)
            assertEquals(Color.parseColor(accent), activity.getColor(R.color.accent))
            val action = activity.findViewById<View>(R.id.add_tile)
            assertTrue(action.height >= 52)
            assertTrue(action.width in 48..560)
            val toggle = activity.findViewById<Switch>(R.id.stop_on_screen_off)
            assertTrue(toggle.height >= 48)
            assertTrue(toggle.isFocusable)
            val before = toggle.isChecked
            toggle.performClick()
            assertEquals(!before, StayOnSettings(activity).stopOnScreenOff)
        }
    }
}
