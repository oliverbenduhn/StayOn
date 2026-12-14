package de.obxy.stayon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MascotTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test
    fun launcherHasBothLayersAndMonochromeArtwork() {
        val icon = app.getDrawable(app.applicationInfo.icon) as AdaptiveIconDrawable
        assertNotNull(icon.background)
        assertNotNull(icon.foreground)
        assertNotNull(icon.monochrome)
    }

    @Test
    fun bothLauncherLayersFitInsideTheCommonMaskSafeZone() {
        val icon = app.getDrawable(app.applicationInfo.icon) as AdaptiveIconDrawable
        for (layer in listOf(icon.foreground, icon.monochrome)) {
            // At 2 px/dp the central 66 dp circle on a 108 dp canvas has radius 66 px.
            val image = render(requireNotNull(layer), 216)
            assertTrue(Color.alpha(image.getPixel(108, 108)) > 0)
            for (y in 0 until 216) {
                for (x in 0 until 216) {
                    if (Color.alpha(image.getPixel(x, y)) < 128) continue
                    val distance = kotlin.math.hypot(x - 107.5, y - 107.5)
                    assertTrue("Launcher mask can clip artwork at ($x, $y)", distance <= 66)
                }
            }
        }
    }

    @Test
    fun fiveDistinctMascotStatesCanBeRendered() {
        val images = listOf(
            R.drawable.mascot_ready, R.drawable.mascot_error, R.drawable.mascot_success,
            R.drawable.mascot_active, R.drawable.mascot_inactive,
        ).map { render(requireNotNull(app.getDrawable(it)), 128) }
        images.forEachIndexed { index, image ->
            assertTrue(Color.alpha(image.getPixel(64, 80)) > 0)
            assertFalse(images.take(index).any { it.sameAs(image) })
        }
    }

    private fun render(drawable: Drawable, size: Int) =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            drawable.setBounds(0, 0, size, size)
            drawable.draw(Canvas(it))
        }

    @Test
    fun steamDistinguishesTheSameCupEvenAtSmallSizes() {
        for (size in listOf(16, 20, 24, 32)) {
            val hot = render(requireNotNull(app.getDrawable(R.drawable.ic_coffee_hot)), size)
            val cold = render(requireNotNull(app.getDrawable(R.drawable.ic_coffee_cold)), size)
            val row = size / 6
            fun waves(bitmap: Bitmap) = (0 until size).count { x ->
                Color.alpha(bitmap.getPixel(x, row)) > 96 &&
                    (x == 0 || Color.alpha(bitmap.getPixel(x - 1, row)) <= 96)
            }
            assertTrue("Three steam waves at $size px", waves(hot) == 3)
            assertFalse("No steam at $size px", waves(cold) > 0)
            for (y in size / 2 until size) {
                for (x in 0 until size) {
                    assertTrue(hot.getPixel(x, y) == cold.getPixel(x, y))
                }
            }
        }
    }
}
