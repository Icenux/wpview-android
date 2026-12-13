package app.icenux.wpview.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.SlideshowTransition
import app.icenux.wpview.present.TRANSITION_MS
import app.icenux.wpview.present.TRANSITION_TAG
import androidx.compose.ui.test.onAllNodesWithTag
import app.icenux.wpview.testing.AllActions
import app.icenux.wpview.testing.TestImages
import app.icenux.wpview.testing.ViewerHost
import app.icenux.wpview.testing.testItems
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screenshots of the photobar, the settings panel and a slideshow transition. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class PresentationScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(host: ViewerHost) {
        val images = TestImages(rule.activity)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
    }

    @Test
    fun photoBar() {
        show(ViewerHost(testItems(12), index = 5, capabilities = AllActions.copy(present = true)))
        rule.onNodeWithContentDescription("Photo bar").performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/photobar.png")
    }

    @Test
    fun settingsPanel() {
        show(ViewerHost(testItems(3), index = 1, settingsOpen = true))
        rule.onRoot().captureRoboImage("src/test/screenshots/settings-panel.png")
    }

    @Test
    @Config(qualifiers = "+cs-night")
    fun settingsPanelDarkCzech() {
        show(ViewerHost(testItems(3), index = 1, settingsOpen = true))
        rule.onRoot().captureRoboImage("src/test/screenshots/settings-panel-dark-cs.png")
    }

    @Test
    fun slideshowFadeHalfway() {
        val host = ViewerHost(
            testItems(3),
            index = 0,
            capabilities = Capabilities(present = true),
            settings = Settings(slideshowTransition = SlideshowTransition.Fade, autoplaySlideshow = true),
        )
        val images = TestImages(rule.activity)
        rule.mainClock.autoAdvance = false
        rule.setContent { host.Content(images.loader) }
        rule.mainClock.advanceTimeBy(3_000)
        while (rule.onAllNodesWithTag(TRANSITION_TAG).fetchSemanticsNodes().isEmpty()) rule.mainClock.advanceTimeBy(16)
        rule.mainClock.advanceTimeBy(TRANSITION_MS / 2L)
        rule.onRoot().captureRoboImage("src/test/screenshots/slideshow-fade-halfway.png")
    }
}
