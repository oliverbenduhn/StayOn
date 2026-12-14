package de.obxy.stayon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DraftLanguageTest {
    @Test fun es() = preview("es", "Pantalla encendida", "30 minutos")
    @Test fun it() = preview("it", "Schermo acceso", "30 minuti")
    @Test fun fr() = preview("fr", "Écran allumé", "30 minutes")
    @Test fun ptBR() = preview("pt-rBR", "Manter tela ligada", "30 minutos")

    private fun preview(locale: String, tile: String, duration: String) {
        RuntimeEnvironment.setQualifiers("$locale-w320dp-h640dp-mdpi")
        for (scale in listOf(1f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            Robolectric.buildActivity(SettingsActivity::class.java).setup().use {
                val activity = it.get()
                assertEquals(tile, activity.getString(R.string.tile_label))
                assertEquals(duration, activity.resources.getQuantityString(R.plurals.duration_minutes, 30, 30))
                val content = activity.findViewById<ViewGroup>(R.id.settings_content).getChildAt(0)
                val image = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(image)
                canvas.drawColor(activity.getColor(R.color.paper))
                content.draw(canvas)
                val dir = File("build/reports/translations").apply { mkdirs() }
                File(dir, "$locale-$scale.png").outputStream().use { out ->
                    image.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                checkContent(content)
            }
        }
    }

    private fun checkContent(view: View) {
        if (view.visibility != View.VISIBLE) return
        if (view is TextView) {
            val text = view.text.toString()
            assertTrue(text, view.lineCount > 0)
            assertEquals(text, text.length, view.layout.getLineEnd(view.lineCount - 1))
            for (i in 0 until view.lineCount) {
                assertEquals(text, 0, view.layout.getEllipsisCount(i))
                assertTrue(text, view.layout.getLineMax(i) <= view.layout.width + 1)
            }
            assertTrue(text, view.layout.height <= view.height - view.compoundPaddingTop - view.compoundPaddingBottom)
            for (char in text.filterNot { it.isWhitespace() }) assertTrue(text, view.paint.hasGlyph(char.toString()))
        }
        if (view is ViewGroup) for (i in 0 until view.childCount) checkContent(view.getChildAt(i))
    }
}
