package de.obxy.stayon

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.security.MessageDigest
import java.util.HexFormat
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class ScreenshotTest {
    @Test
    @Config(qualifiers = "en-w320dp-h480dp-notnight-mdpi")
    fun freshPhone() = capture("first")

    @Test
    @Config(qualifiers = "de-rDE-w320dp-h360dp-night-mdpi")
    fun timedSplitWindow() = capture("timed", scale = 2f, minutes = 120)

    @Test
    @Config(qualifiers = "en-w960dp-h600dp-land-night-mdpi")
    fun readyTablet() = capture("ready", scale = 2f, fullOnly = true)

    @Test
    @Config(qualifiers = "de-rDE-w432dp-h920dp-notnight-mdpi")
    fun unlimitedLargePhone() = capture("unlimited", minutes = 0, scale = 1.5f, fullOnly = true)

    @Test
    @Config(qualifiers = "en-w673dp-h841dp-notnight-mdpi")
    fun deniedFoldable() = capture("denied", scale = 2f, fullOnly = true)

    @Test
    @Config(qualifiers = "de-rDE-w760dp-h360dp-land-night-mdpi")
    fun endedLandscapePhone() = capture("ended", minutes = 15, fullOnly = true)

    private fun capture(name: String, scale: Float = 1f, minutes: Int? = null, fullOnly: Boolean = false) {
        if (fullOnly) assumeTrue("Full matrix only", java.lang.Boolean.getBoolean("fullRegression"))
        RuntimeEnvironment.setFontScale(scale)
        val app = RuntimeEnvironment.getApplication()
        val settings = StayOnSettings(app)
        settings.tileAdditionConfirmed = name != "first"
        settings.notificationPermissionDenied = name == "denied"
        if (name != "denied" && name != "first") shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val service = Robolectric.buildService(StayOnService::class.java).create()
        try {
            if (minutes != null) {
                settings.durationMinutes = minutes
                service.get().onStartCommand(StayOnService.toggleIntent(app), 0, 1)
                check(StayOnService.isActive())
                if (name == "ended") check(StayOnService.endActiveSession())
            }
            Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
                val activity = controller.get()
                val page = activity.findViewById<ScrollView>(R.id.settings_content)
                val sheet = page.getChildAt(0)
                val actual = Bitmap.createBitmap(page.width, sheet.height, Bitmap.Config.ARGB_8888)
                actual.eraseColor(activity.getColor(R.color.paper))
                val canvas = Canvas(actual)
                canvas.translate(sheet.left.toFloat(), 0f)
                sheet.draw(canvas)
                compare(name, actual)
                audit(page, activity.getColor(R.color.paper))
            }
        } finally {
            service.destroy()
        }
    }

    private fun compare(name: String, actual: Bitmap) {
        val expected = File("src/test/screenshots/$name.png")
        val report = File("build/reports/screenshots").apply { mkdirs() }
        File(report, "$name-after.png").outputStream().use {
            check(actual.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        check(expected.isFile) { "Missing $expected" }
        expected.copyTo(File(report, "$name-before.png"), overwrite = true)
        val review = File(expected.parent, "$name.review").readText().trim()
        val sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(expected.readBytes()))
        check(review.startsWith("$sha ")) { "Review missing or outdated for $expected" }
        check(actual.sameAs(BitmapFactory.decodeFile(expected.path))) { "Changed $expected" }
    }

    // The pinned mdpi profiles give one pixel per dp, independent of the font scale.
    private fun audit(view: View, background: Int) {
        if (view.visibility != View.VISIBLE) return
        val primary = view.id in listOf(R.id.add_tile, R.id.start_session, R.id.end_session, R.id.allow_notifications)
        if (view.isClickable) {
            val minimum = if (primary) 52 else 48
            check(view.width >= 48 && view.height >= minimum) { "Small target $view" }
        }
        if (view is TextView) {
            val text = view.layout
            check(text.lineCount > 0 && text.getLineEnd(text.lineCount - 1) == view.text.length &&
                text.height <= view.height - view.compoundPaddingTop - view.compoundPaddingBottom &&
                (0 until text.lineCount).all { text.getEllipsisCount(it) == 0 && text.getLineMax(it) <= text.width + 1 }
            ) { "Clipped text ${view.text}" }
            val foreground = Color.luminance(view.currentTextColor)
            val surface = Color.luminance(if (primary) view.context.getColor(R.color.accent) else background)
            val ratio = (maxOf(foreground, surface) + 0.05) / (minOf(foreground, surface) + 0.05)
            check(ratio >= 4.5) { "Low contrast $ratio for ${view.text}" }
        }
        if (view is ViewGroup) {
            var bottom = 0
            for (index in 0 until view.childCount) {
                val child = view.getChildAt(index)
                if (child.visibility != View.VISIBLE) continue
                check(child.left >= 0 && child.right <= view.width && child.top >= bottom &&
                    (view is ScrollView || child.bottom <= view.height)) { "Overlap or overflow $child" }
                bottom = child.bottom
                val card = view.parent is ScrollView && child is ViewGroup && child.id == View.NO_ID
                audit(child, if (card) child.context.getColor(R.color.margin_paper) else background)
            }
        }
    }
}
