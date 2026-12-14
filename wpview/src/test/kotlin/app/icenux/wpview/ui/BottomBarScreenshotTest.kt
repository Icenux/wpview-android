package app.icenux.wpview.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.ColorLabel
import app.icenux.wpview.contract.FaceBox
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.contract.Progress
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.TagOption
import app.icenux.wpview.contract.Theme
import app.icenux.wpview.testing.AllActions
import app.icenux.wpview.testing.TestImages
import app.icenux.wpview.testing.ViewerHost
import app.icenux.wpview.testing.testItems
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RobolectricTestRunner

/** Screenshots of the bottom bar, its pickers and the faces. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class BottomBarScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tags = listOf(TagOption("forest", "Forest"), TagOption("family", "Family"), TagOption("trip", "Trip"))

    private val rich = mapOf(
        "a" to ItemState(rating = 4, favorite = true, colorLabel = ColorLabel.Green, tags = listOf("forest", "family")),
    )

    private fun show(host: ViewerHost) {
        val images = TestImages(rule.activity)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
    }

    private fun open(label: String) {
        rule.onNodeWithContentDescription(label).performClick()
        rule.waitForIdle()
    }

    @Test
    fun bottomBarFull() {
        show(ViewerHost(testItems(3), capabilities = AllActions, itemState = rich, availableTags = tags))
        rule.onRoot().captureRoboImage("src/test/screenshots/bottom-bar-full.png")
    }

    @Test
    fun bottomBarReadOnly() {
        show(ViewerHost(testItems(3), capabilities = Capabilities(info = true, share = true), itemState = rich, availableTags = tags))
        rule.onRoot().captureRoboImage("src/test/screenshots/bottom-bar-read-only.png")
    }

    @Test
    fun bottomBarTrash() {
        show(ViewerHost(testItems(3), capabilities = Capabilities(info = true, restore = true)))
        rule.onRoot().captureRoboImage("src/test/screenshots/bottom-bar-trash.png")
    }

    @Test
    @Config(qualifiers = "+cs")
    fun bottomBarCzech() {
        show(ViewerHost(testItems(3), capabilities = Capabilities(rate = true, favorite = true, info = true, share = true, delete = true)))
        rule.onRoot().captureRoboImage("src/test/screenshots/bottom-bar-cs.png")
    }

    @Test
    fun ratingPicker() {
        show(ViewerHost(testItems(3), capabilities = AllActions, itemState = rich, availableTags = tags))
        open("Rating")
        captureScreenRoboImage("src/test/screenshots/rating-picker.png")
    }

    @Test
    fun colorLabelPicker() {
        show(ViewerHost(testItems(3), capabilities = AllActions, itemState = rich, availableTags = tags))
        open("Color label")
        captureScreenRoboImage("src/test/screenshots/color-label-picker.png")
    }

    @Test
    fun tagPicker() {
        show(
            ViewerHost(
                testItems(3), capabilities = AllActions, itemState = rich, availableTags = tags,
                settings = Settings(theme = Theme.Dark),
            ),
        )
        open("Tags")
        captureScreenRoboImage("src/test/screenshots/tag-picker.png")
    }

    @Test
    fun tagPickerLight() {
        show(
            ViewerHost(
                testItems(3), capabilities = AllActions, itemState = rich, availableTags = tags,
                settings = Settings(theme = Theme.Light),
            ),
        )
        open("Tags")
        captureScreenRoboImage("src/test/screenshots/tag-picker-light.png")
    }

    @Test
    fun faces() {
        val faces = listOf(
            FaceBox("f1", x = 0.2f, y = 0.3f, w = 0.18f, h = 0.24f, name = "User"),
            FaceBox("f2", x = 0.6f, y = 0.35f, w = 0.15f, h = 0.2f),
        )
        show(
            ViewerHost(
                testItems(3),
                capabilities = Capabilities(faces = true, info = true),
                itemState = mapOf("a" to ItemState(faces = faces, progress = Progress.Determinate(0.6f))),
                showFaces = true,
            ),
        )
        rule.onRoot().captureRoboImage("src/test/screenshots/faces.png")
    }
}
