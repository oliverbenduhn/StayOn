package de.obxy.stayon

import android.content.res.Configuration
import android.os.LocaleList
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LanguageTest {
    private fun resources(tags: String) = RuntimeEnvironment.getApplication().createConfigurationContext(
        Configuration().apply { setLocales(LocaleList.forLanguageTags(tags)) }
    ).resources

    @Test
    fun appLanguagePrecedesSystemLanguageAndUnsupportedLanguagesFallBackToEnglish() {
        assertEquals("Add tile", resources("en-US,de-DE").getString(R.string.add_tile))
        assertEquals("Kachel hinzufügen", resources("de-DE,en-US").getString(R.string.add_tile))
        assertEquals("Keep screen on", resources("ja-JP").getString(R.string.tile_label))
        assertEquals("1 minute", resources("en").getQuantityString(R.plurals.duration_minutes, 1, 1))
        assertEquals("30 Minuten", resources("de").getQuantityString(R.plurals.duration_minutes, 30, 30))
    }
}
