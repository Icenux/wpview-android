package app.icenux.wpview.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import app.icenux.wpview.contract.Capabilities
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

/**
 * Screenshots of the viewer chrome. Photos always sit on black, so the top bar looks the same
 * in the light and the dark theme; both are captured to keep it that way.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class ChromeScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(host: ViewerHost) {
        val images = TestImages(rule.activity)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
    }

    @Test
    fun topBarFull() {
        show(ViewerHost(testItems(3), index = 1, capabilities = Capabilities(present = true)))
        rule.onRoot().captureRoboImage("src/test/screenshots/top-bar-full.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun topBarFullDark() {
        show(ViewerHost(testItems(3), index = 1, capabilities = Capabilities(present = true)))
        rule.onRoot().captureRoboImage("src/test/screenshots/top-bar-full-dark.png")
    }

    @Test
    fun topBarPhotobarActive() {
        show(ViewerHost(testItems(3), index = 1, capabilities = Capabilities(present = true)))
        rule.onNodeWithContentDescription("Photo bar").performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/top-bar-photobar-active.png")
    }

    @Test
    fun topBarMinimal() {
        show(ViewerHost(testItems(3), index = 1, withClose = false))
        rule.onRoot().captureRoboImage("src/test/screenshots/top-bar-minimal.png")
    }

    @Test
    fun emptyState() {
        show(ViewerHost(emptyList(), index = 0))
        rule.onRoot().captureRoboImage("src/test/screenshots/empty-state.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun emptyStateDark() {
        show(ViewerHost(emptyList(), index = 0))
        rule.onRoot().captureRoboImage("src/test/screenshots/empty-state-dark.png")
    }

    @Test
    @Config(qualifiers = "+cs")
    fun emptyStateCzech() {
        show(ViewerHost(emptyList(), index = 0))
        rule.onRoot().captureRoboImage("src/test/screenshots/empty-state-cs.png")
    }
}
