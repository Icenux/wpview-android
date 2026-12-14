package app.icenux.wpview.state

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.SlideshowContent
import app.icenux.wpview.contract.SlideshowTransition
import app.icenux.wpview.contract.Theme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SettingsStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences(SETTINGS_PREFERENCES, Context.MODE_PRIVATE)

    @Test
    fun `nothing stored gives the defaults`() {
        assertEquals(Settings(), SettingsStore(prefs).load())
    }

    @Test
    fun `saved settings load back`() {
        val changed = Settings(
            slideshowMs = 7000,
            slideshowTransition = SlideshowTransition.Flip,
            slideshowLoop = true,
            slideshowShuffle = true,
            slideshowContent = SlideshowContent.Videos,
            autoplaySlideshow = true,
            autoplayVideo = true,
            doubleTapZoom = 3.5f,
            theme = Theme.Light,
            doubleTapSeek = false,
            seekStepSeconds = 30,
            brightnessGesture = false,
            volumeGesture = false,
            autoPictureInPicture = false,
        )
        SettingsStore(prefs).save(changed)
        assertEquals(changed, SettingsStore(prefs).load())
    }

    @Test
    fun `every key carries the wpview prefix`() {
        SettingsStore(prefs).save(Settings(theme = Theme.Dark))
        assertTrue(prefs.all.isNotEmpty())
        assertTrue(prefs.all.keys.all { it.startsWith("wpview:") }, prefs.all.keys.toString())
    }

    @Test
    fun `unknown or broken values fall back to the default of that field only`() {
        prefs.edit()
            .putString("wpview:slideshowTransition", "spin")
            .putString("wpview:theme", "Dark")
            .putString("wpview:slideshowMs", "not a number")
            .commit()
        val loaded = SettingsStore(prefs).load()
        assertEquals(SlideshowTransition.Fade, loaded.slideshowTransition)
        assertEquals(Theme.Dark, loaded.theme)
        assertEquals(4000, loaded.slideshowMs)
    }
}
