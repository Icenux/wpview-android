package app.icenux.wpview.edit

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.geometry.Offset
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

/** Screenshots of the editor's tabs, its discard question and the quick crop. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class EditorScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun exists(tag: String) = rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun openEditor() {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(rotate = true, crop = true, edit = true))
        val images = TestImages(rule.activity, quadrants = true)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Edit").performClick()
        rule.waitUntil(10_000) { exists(EDITOR_IMAGE_TAG) }
    }

    private fun click(text: String) {
        rule.onNodeWithText(text).performClick()
        rule.waitForIdle()
    }

    private fun capture(name: String) = rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")

    @Test
    fun editorFilters() {
        openEditor()
        click("Warm")
        capture("editor-filters")
    }

    @Test
    fun editorCrop() {
        openEditor()
        click("Crop")
        click("1:1")
        capture("editor-crop")
    }

    @Test
    fun editorAdjust() {
        openEditor()
        click("Adjust")
        click("Contrast")
        capture("editor-adjust")
    }

    @Test
    fun editorDraw() {
        openEditor()
        click("Draw")
        click("Thick")
        rule.onNodeWithTag(EDITOR_IMAGE_TAG).performTouchInput {
            swipe(Offset(width * 0.2f, height * 0.5f), Offset(width * 0.8f, height * 0.4f), durationMillis = 300)
        }
        rule.waitForIdle()
        capture("editor-draw")
    }

    @Test
    @Config(qualifiers = TABLET)
    fun editorWideFilters() {
        openEditor()
        click("Warm")
        capture("editor-wide-filters")
    }

    @Test
    @Config(qualifiers = TABLET)
    fun editorWideCrop() {
        openEditor()
        click("Crop")
        click("1:1")
        capture("editor-wide-crop")
    }

    @Test
    @Config(qualifiers = TABLET)
    fun editorWideAdjust() {
        openEditor()
        click("Adjust")
        click("Contrast")
        capture("editor-wide-adjust")
    }

    @Test
    @Config(qualifiers = "cs-$TABLET")
    fun editorWideDrawCzech() {
        openEditorCzech(fontScale = 1f)
        click("Kreslení")
        capture("editor-wide-draw-cs")
    }

    @Test
    @Config(qualifiers = "cs-$TABLET")
    fun editorWideCzechFont150() = captureWideCzech(fontScale = 1.5f, suffix = "font150")

    @Test
    @Config(qualifiers = "cs-$TABLET")
    fun editorWideCzechFont200() = captureWideCzech(fontScale = 2f, suffix = "font200")

    private fun openEditorCzech(fontScale: Float) {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(edit = true), fontScale = fontScale)
        val images = TestImages(rule.activity, quadrants = true)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Upravit").performClick()
        rule.waitUntil(10_000) { exists(EDITOR_IMAGE_TAG) }
    }

    /** The side panel with a large font: Filters, Draw, Crop and Adjust with the longest value. */
    private fun captureWideCzech(fontScale: Float, suffix: String) {
        openEditorCzech(fontScale)
        capture("editor-wide-filters-cs-$suffix")
        click("Kreslení")
        capture("editor-wide-draw-cs-$suffix")
        click("Ořez")
        capture("editor-wide-crop-cs-$suffix")
        click("Úpravy")
        rule.onNodeWithContentDescription("Jas").performSemanticsAction(SemanticsActions.SetProgress) { it(-100f) }
        rule.waitForIdle()
        capture("editor-wide-adjust-cs-$suffix")
    }

    @Test
    @Config(qualifiers = "+cs")
    fun editorDiscardQuestionCzech() {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(edit = true))
        val images = TestImages(rule.activity, quadrants = true)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Upravit").performClick()
        rule.waitUntil(10_000) { exists(EDITOR_IMAGE_TAG) }
        click("Teplý")
        rule.onNodeWithContentDescription("Zavřít editor").performClick()
        rule.waitForIdle()
        capture("editor-discard-cs")
    }

    @Test
    fun quickCrop() {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(crop = true))
        val images = TestImages(rule.activity, quadrants = true)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Crop").performClick()
        rule.waitUntil(10_000) { exists(QUICK_CROP_IMAGE_TAG) }
        rule.waitForIdle()
        capture("quick-crop")
    }

    private companion object {
        /** A tablet held sideways: the tools stand beside the photo. */
        const val TABLET = "w1280dp-h800dp-land-mdpi"
    }
}
