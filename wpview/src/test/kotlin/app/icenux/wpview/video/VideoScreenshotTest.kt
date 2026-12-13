package app.icenux.wpview.video

import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.testing.TestImages
import app.icenux.wpview.testing.ViewerHost
import app.icenux.wpview.testing.testVideo
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screenshots of the video controls over the poster (the fake player draws no picture). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class VideoScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show() {
        shadowOf(rule.activity.packageManager).setSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE, true)
        val images = TestImages(rule.activity)
        val host = ViewerHost(
            listOf(testVideo("v")),
            capabilities = Capabilities(videoFrame = true, rate = true, favorite = true, info = true, share = true, delete = true),
            itemState = mapOf("v" to ItemState(rating = 3, favorite = true)),
            withPictureInPicture = true,
        )
        host.players.let { players ->
            rule.setContent { host.Content(images.loader) }
            rule.waitForIdle()
            players.last.apply {
                status.durationMs = 130_000
                positionMs = 42_000
            }
        }
        rule.onNodeWithContentDescription("Repeat the video").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
    }

    @Test
    fun videoControlsPortrait() {
        show()
        rule.onRoot().captureRoboImage("src/test/screenshots/video-controls.png")
    }

    @Test
    @Config(qualifiers = "+land")
    fun videoControlsLowLandscape() {
        show()
        rule.onRoot().captureRoboImage("src/test/screenshots/video-controls-landscape.png")
    }

    @Test
    fun videoSpeedMenu() {
        show()
        rule.onNodeWithContentDescription("Playback speed 1×").performClick()
        rule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/video-speed-menu.png")
    }
}
