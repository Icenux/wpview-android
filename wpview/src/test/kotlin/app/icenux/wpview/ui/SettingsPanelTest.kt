package app.icenux.wpview.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.SlideshowTransition
import app.icenux.wpview.contract.Theme
import app.icenux.wpview.state.SETTINGS_PREFERENCES
import app.icenux.wpview.state.SettingsStore
import app.icenux.wpview.testing.TestImages
import app.icenux.wpview.testing.ViewerHost
import app.icenux.wpview.testing.testItems
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class SettingsPanelTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val prefs get() = rule.activity.getSharedPreferences(SETTINGS_PREFERENCES, Context.MODE_PRIVATE)

    private fun show(host: ViewerHost) {
        val images = TestImages(rule.activity)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
    }

    private fun tap(label: String) {
        rule.onNodeWithText(label).performScrollTo().performClick()
        rule.waitForIdle()
    }

    @Test
    fun `without settingsOpen there is no panel`() {
        show(ViewerHost(testItems(2)))
        rule.onNodeWithTag(SETTINGS_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun `the panel has the sections and rows in the order of the spec`() {
        show(ViewerHost(testItems(2), settingsOpen = true))
        rule.onNodeWithTag(SETTINGS_PANEL_TAG).assertExists()
        val rows = listOf(
            "Slideshow", "Time per slide", "Transition", "Repeat", "Shuffle", "Content", "Start on open",
            "Video", "Play automatically", "Double tap to seek", "Seek step", "Brightness gesture",
            "Volume gesture", "Picture-in-picture when leaving",
            "Display", "Double tap zoom", "Theme",
        )
        // In the order the panel lays them out (the lower rows are scrolled out of view).
        val texts = mutableListOf<String>()
        fun walk(node: SemanticsNode) {
            node.config.getOrNull(SemanticsProperties.Text)?.let { texts += it.joinToString() }
            node.children.forEach(::walk)
        }
        walk(rule.onNodeWithTag(SETTINGS_PANEL_TAG).fetchSemanticsNode())
        assertEquals(rows, texts.filter { it in rows })
    }

    @Test
    fun `controlled settings go to the host and nothing is stored`() {
        val host = ViewerHost(testItems(2), settings = Settings(), settingsControlled = true, settingsOpen = true)
        show(host)
        tap("Repeat")
        tap("Flip")
        assertEquals(true, host.settingsChanges.last().slideshowLoop)
        assertEquals(SlideshowTransition.Flip, host.settingsChanges.last().slideshowTransition)
        rule.onNodeWithText("Repeat").assertIsOn()
        assertTrue(prefs.all.isEmpty(), prefs.all.toString())
    }

    @Test
    fun `without the pair the viewer stores the settings under wpview keys`() {
        val host = ViewerHost(testItems(2), settingsOpen = true)
        show(host)
        tap("Shuffle")
        tap("Dark")
        rule.onNodeWithText("Shuffle").assertIsOn()
        rule.onNodeWithText("Dark").assertIsSelected()
        val stored = SettingsStore(prefs).load()
        assertEquals(true, stored.slideshowShuffle)
        assertEquals(Theme.Dark, stored.theme)
    }

    @Test
    fun `without the pair the viewer starts from the stored settings`() {
        SettingsStore(prefs).save(Settings(autoplayVideo = true, volumeGesture = false))
        show(ViewerHost(testItems(2), settingsOpen = true))
        rule.onNodeWithText("Play automatically").performScrollTo().assertIsOn()
        rule.onNodeWithText("Volume gesture").performScrollTo().assertIsOff()
    }

    @Test
    fun `steppers change the interval and the zoom within their limits`() {
        val host = ViewerHost(testItems(2), settings = Settings(), settingsControlled = true, settingsOpen = true)
        show(host)
        rule.onNodeWithContentDescription("Longer").performClick()
        rule.waitForIdle()
        assertEquals(5_000, host.settingsChanges.last().slideshowMs)
        rule.onNodeWithContentDescription("Larger").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(2.5f, host.settingsChanges.last().doubleTapZoom)
        host.settings = Settings(slideshowMs = 1_000, doubleTapZoom = 6f)
        rule.waitForIdle()
        val before = host.settingsChanges.size
        rule.onNodeWithContentDescription("Shorter").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Larger").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(before, host.settingsChanges.size, "nothing below 1 s or above 6x")
    }

    @Test
    fun `the close button closes a panel the host controls through the host`() {
        val host = ViewerHost(testItems(2), settingsOpen = true, settingsOpenControlled = true)
        show(host)
        rule.onNodeWithContentDescription("Close settings").performClick()
        rule.waitForIdle()
        assertEquals("settingsOpen:false", host.events.last())
        rule.onNodeWithTag(SETTINGS_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun `the close button closes a panel the viewer keeps`() {
        val host = ViewerHost(testItems(2), settingsOpen = true)
        show(host)
        rule.onNodeWithContentDescription("Close settings").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(SETTINGS_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "+cs")
    fun `the panel speaks Czech`() {
        show(ViewerHost(testItems(2), settingsOpen = true))
        rule.onNodeWithText("Nastavení").assertExists()
        rule.onNodeWithText("Prezentace").assertExists()
        rule.onNodeWithText("Zobrazení").performScrollTo().assertExists()
    }
}
