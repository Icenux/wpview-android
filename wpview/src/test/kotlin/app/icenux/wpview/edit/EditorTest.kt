package app.icenux.wpview.edit

import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.icenux.wpview.contract.AdjustName
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.EditPatch
import app.icenux.wpview.contract.EditStep
import app.icenux.wpview.contract.FilterName
import app.icenux.wpview.contract.ItemState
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
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class EditorTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val editing = Capabilities(rotate = true, crop = true, edit = true, favorite = true)

    private fun show(host: ViewerHost) {
        val images = TestImages(rule.activity, quadrants = true)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
    }

    private fun press(label: String) {
        rule.onNodeWithContentDescription(label).performClick()
        rule.waitForIdle()
    }

    private fun click(text: String) {
        rule.onNodeWithText(text).performClick()
        rule.waitForIdle()
    }

    private fun exists(tag: String): Boolean = rule.onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForEdits(host: ViewerHost, count: Int) = rule.waitUntil(10_000) { host.edits.size >= count }

    /** Opens the editor and waits for its photo. */
    private fun openEditor() {
        press("Edit")
        rule.waitUntil(10_000) { exists(EDITOR_IMAGE_TAG) }
    }

    private fun quadrantAt(patch: EditPatch, x: Float, y: Float): Int {
        val bitmap = BitmapFactory.decodeFile(patch.image.file.path)
        return bitmap.getPixel((x * (bitmap.width - 1)).toInt(), (y * (bitmap.height - 1)).toInt())
    }

    private fun near(expected: Int, actual: Int) =
        listOf(16, 8, 0).all { abs(((expected shr it) and 0xff) - ((actual shr it) and 0xff)) < 40 }

    private fun size(patch: EditPatch): Pair<Int, Int> =
        BitmapFactory.decodeFile(patch.image.file.path).let { it.width to it.height }

    @Test
    fun `S-40 quick rotate right sends 90 and left 270 with the turned image`() {
        val host = ViewerHost(testItems(2), capabilities = editing)
        show(host)
        press("Rotate right")
        waitForEdits(host, 1)
        val (id, right) = host.edits.single()
        assertEquals("a", id)
        assertIs<EditPatch.Rotate>(right)
        assertEquals(90, right.deg)
        assertEquals("image/jpeg", right.image.mimeType)
        assertEquals(300 to 400, size(right))
        // Clockwise: blue (top left) goes to the top right.
        assertTrue(near(TestImages.BLUE, quadrantAt(right, 0.9f, 0.1f)))

        host.index = 1
        rule.waitForIdle()
        press("Rotate left")
        waitForEdits(host, 2)
        val (otherId, left) = host.edits[1]
        assertEquals("b", otherId)
        assertEquals(270, (left as EditPatch.Rotate).deg)
        // Counter-clockwise: blue goes to the bottom left.
        assertTrue(near(TestImages.BLUE, quadrantAt(left, 0.1f, 0.9f)))
    }

    @Test
    fun `S-41 a second turn before the host confirms starts from the turned image`() {
        val host = ViewerHost(testItems(1), capabilities = editing)
        show(host)
        press("Rotate right")
        waitForEdits(host, 1)
        press("Rotate right")
        waitForEdits(host, 2)
        val second = host.edits[1].second as EditPatch.Rotate
        assertEquals(90, second.deg)
        assertEquals(400 to 300, size(second))
        // Two quarter turns: blue ends at the bottom right, not where one turn would put it.
        assertTrue(near(TestImages.BLUE, quadrantAt(second, 0.9f, 0.9f)))
        // The result file of the first turn still belongs to the host and is untouched.
        assertTrue(host.edits[0].second.image.file.isFile)
        assertTrue(host.edits[0].second.image.file != second.image.file)
    }

    @Test
    fun `S-42 quick crop sends the rect in pixels of the original and Cancel sends nothing`() {
        val host = ViewerHost(testItems(1), capabilities = editing)
        show(host)
        press("Crop")
        rule.waitUntil(10_000) { exists(QUICK_CROP_IMAGE_TAG) }
        rule.waitUntil(10_000) {
            rule.onNodeWithText("Save").fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Disabled) == null
        }
        val node = rule.onNodeWithTag(QUICK_CROP_IMAGE_TAG).fetchSemanticsNode()
        val frame = fitRect(IntSize(400, 300), IntSize(node.size.width, node.size.height))
        // Drag the top left corner to the middle of the photo.
        rule.onNodeWithTag(QUICK_CROP_IMAGE_TAG).performTouchInput {
            swipe(Offset(frame.left + 2f, frame.top + 2f), Offset(frame.center.x, frame.center.y), durationMillis = 400)
        }
        rule.waitForIdle()
        click("Save")
        waitForEdits(host, 1)
        val crop = host.edits.single().second as EditPatch.Crop
        // The drag loses its touch slop on the way.
        assertTrue(abs(crop.rect.left - 200) <= 12 && abs(crop.rect.top - 150) <= 12, "rect ${crop.rect}")
        assertEquals(IntRect(crop.rect.left, crop.rect.top, 400, 300), crop.rect)
        assertEquals(crop.rect.width to crop.rect.height, size(crop))
        // The bottom right quadrant is yellow.
        assertTrue(near(TestImages.YELLOW, quadrantAt(crop, 0.5f, 0.5f)))
        rule.waitUntil(5_000) { !exists(QUICK_CROP_TAG) }

        press("Crop")
        rule.waitUntil(10_000) { exists(QUICK_CROP_TAG) }
        click("Cancel")
        assertTrue(!exists(QUICK_CROP_TAG))
        assertEquals(1, host.edits.size)
    }

    @Test
    fun `S-44 several edits and Save give exactly one editor result with the steps in order`() {
        val host = ViewerHost(testItems(2), capabilities = editing)
        show(host)
        openEditor()
        click("Warm")
        click("Adjust")
        rule.onNodeWithContentDescription("Brightness").performSemanticsAction(SemanticsActions.SetProgress) { it(20f) }
        rule.waitForIdle()
        click("Crop")
        click("Rotate")
        click("Save")
        waitForEdits(host, 1)
        rule.waitUntil(5_000) { !exists(EDITOR_TAG) }
        rule.waitForIdle()
        val (id, patch) = host.edits.single()
        assertEquals("a", id)
        assertIs<EditPatch.Editor>(patch)
        assertEquals(
            listOf(EditStep.Filter(FilterName.Warm, 100), EditStep.Adjust(AdjustName.Brightness, 20), EditStep.Rotate(90)),
            patch.steps,
        )
        assertEquals("image/jpeg", patch.image.mimeType)
        assertEquals(300 to 400, size(patch))
        assertEquals(listOf("edit:a:Editor"), host.events)
    }

    @Test
    fun `S-45 dragging a slider is one step and undo takes it back`() {
        val host = ViewerHost(testItems(1), capabilities = editing)
        show(host)
        openEditor()
        click("Adjust")
        rule.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Brightness").performTouchInput {
            swipe(Offset(width * 0.5f, centerY), Offset(width * 0.9f, centerY), durationMillis = 500)
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Undo").assertIsEnabled().performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Redo").assertIsEnabled()
    }

    @Test
    fun `S-46 closing with unsaved edits asks, Keep editing stays and Discard sends nothing`() {
        val host = ViewerHost(testItems(1), capabilities = editing)
        show(host)
        openEditor()
        // Without edits it closes at once.
        press("Close the editor")
        assertTrue(!exists(EDITOR_TAG))

        openEditor()
        click("Warm")
        press("Close the editor")
        rule.onNodeWithText("Discard the changes?").assertExists()
        click("Keep editing")
        assertTrue(!exists(DIALOG_TAG))
        assertTrue(exists(EDITOR_TAG))
        press("Close the editor")
        click("Discard")
        assertTrue(!exists(EDITOR_TAG))
        assertEquals(emptyList(), host.edits)
        assertEquals(0, host.closes)
    }

    @Test
    fun `system back and Esc close the editor through the same question`() {
        val host = ViewerHost(testItems(1), capabilities = editing)
        show(host)
        openEditor()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertTrue(!exists(EDITOR_TAG))
        assertEquals(0, host.closes)

        openEditor()
        click("Warm")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertTrue(exists(DIALOG_TAG))
        // Back in the question keeps editing.
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertTrue(!exists(DIALOG_TAG) && exists(EDITOR_TAG))
        rule.onNodeWithTag(EDITOR_TAG).performKeyInput { pressKey(Key.Escape) }
        rule.waitForIdle()
        assertTrue(exists(DIALOG_TAG))
        click("Discard")
        assertEquals(0, host.closes)
        assertEquals(emptyList(), host.edits)
    }

    @Test
    fun `Ctrl+Z undoes, Ctrl+Shift+Z redoes and the viewer's keys are off in the editor`() {
        val host = ViewerHost(testItems(2), capabilities = editing)
        show(host)
        openEditor()
        click("Warm")
        rule.onNodeWithContentDescription("Undo").assertIsEnabled()
        rule.onNodeWithTag(EDITOR_TAG).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        rule.onNodeWithTag(EDITOR_TAG).performKeyInput { withKeyDown(Key.CtrlLeft) { withKeyDown(Key.ShiftLeft) { pressKey(Key.Z) } } }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Undo").assertIsEnabled()
        // `f` and the arrows belong to the viewer and do nothing here.
        rule.onNodeWithTag(EDITOR_TAG).performKeyInput {
            pressKey(Key.F)
            pressKey(Key.DirectionRight)
        }
        rule.waitForIdle()
        assertEquals(emptyList(), host.events)
        assertEquals(emptyList(), host.indexChanges)
    }

    @Test
    fun `S-47 holding the photo shows the original, but not on Crop and Draw`() {
        val host = ViewerHost(testItems(1), capabilities = editing)
        show(host)
        openEditor()
        fun holding(): Boolean {
            rule.onNodeWithTag(EDITOR_IMAGE_TAG).performTouchInput { down(center) }
            rule.mainClock.advanceTimeBy(300)
            rule.waitForIdle()
            val original = rule.onNodeWithTag(EDITOR_IMAGE_TAG).fetchSemanticsNode().config[ShowsOriginal]
            rule.onNodeWithTag(EDITOR_IMAGE_TAG).performTouchInput { up() }
            rule.waitForIdle()
            return original
        }
        assertTrue(holding(), "Filters")
        assertEquals(false, rule.onNodeWithTag(EDITOR_IMAGE_TAG).fetchSemanticsNode().config[ShowsOriginal])
        click("Crop")
        assertEquals(false, holding(), "Crop")
        click("Draw")
        assertEquals(false, holding(), "Draw")
        click("Adjust")
        assertTrue(holding(), "Adjust")
    }

    @Test
    fun `an unfinished edit survives a configuration change`() {
        val host = ViewerHost(testItems(1), capabilities = editing)
        val images = TestImages(rule.activity, quadrants = true)
        val restoration = StateRestorationTester(rule)
        restoration.setContent { host.Content(images.loader) }
        rule.waitForIdle()
        openEditor()
        click("Warm")
        click("Crop")
        click("Rotate")
        restoration.emulateSavedInstanceStateRestore()
        rule.waitUntil(10_000) { exists(EDITOR_IMAGE_TAG) }
        // Still on Crop with both steps, which can be undone.
        rule.onNodeWithText("Straighten").assertExists()
        rule.onNodeWithContentDescription("Undo").assertIsEnabled()
        click("Save")
        waitForEdits(host, 1)
        val patch = host.edits.single().second as EditPatch.Editor
        assertEquals(listOf(EditStep.Filter(FilterName.Warm, 100), EditStep.Rotate(90)), patch.steps)
    }

    @Test
    fun `with onEditRequest the Edit button asks the host with the current item and opens no editor`() {
        val host = ViewerHost(testItems(2), index = 1, capabilities = editing, withEditRequest = true)
        show(host)
        press("Edit")
        assertEquals(listOf("editRequest:b"), host.events)
        assertTrue(!exists(EDITOR_TAG))
        // Quick rotate still comes through onEdit.
        press("Rotate right")
        waitForEdits(host, 1)
        assertIs<EditPatch.Rotate>(host.edits.single().second)
    }

    @Test
    fun `onEditRequest alone is enough for the Edit button`() {
        val host = ViewerHost(testItems(1), capabilities = editing, withHandlers = false, withEditRequest = true)
        show(host)
        press("Edit")
        assertEquals(listOf("editRequest:a"), host.events)
        assertTrue(rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Rotate right")).fetchSemanticsNodes().isEmpty())
    }

    /** Whether the tools stand beside the photo; otherwise they have to be below it. */
    private fun toolsBeside(): Boolean {
        val photo = rule.onNodeWithTag(EDITOR_IMAGE_TAG).fetchSemanticsNode().boundsInRoot
        val tab = rule.onNodeWithText("Filters").fetchSemanticsNode().boundsInRoot
        val beside = tab.left >= photo.right
        assertTrue(beside || tab.top >= photo.bottom, "photo $photo, tab $tab")
        return beside
    }

    @Test
    @Config(qualifiers = "w1280dp-h1400dp-mdpi")
    fun `the tools are beside the photo in a wide window of enough size and resizing keeps the unfinished edit`() {
        val host = ViewerHost(testItems(1), capabilities = editing)
        val images = TestImages(rule.activity, quadrants = true)
        var size by mutableStateOf(DpSize(1280.dp, 800.dp))
        rule.setContent { Box(Modifier.size(size)) { host.Content(images.loader) } }
        rule.waitForIdle()
        fun resize(width: Int, height: Int) {
            size = DpSize(width.dp, height.dp)
            rule.waitForIdle()
        }
        openEditor()
        assertTrue(toolsBeside())
        click("Warm")
        click("Crop")
        click("Rotate")

        resize(800, 800)
        assertTrue(!toolsBeside())
        rule.onNodeWithText("Straighten").assertExists()
        rule.onNodeWithContentDescription("Undo").assertIsEnabled()
        click("Mirror")
        // Too low, too narrow, or not at least 1.3 times wider than tall.
        for ((width, height) in listOf(1280 to 479, 839 to 480, 840 to 800, 840 to 647, 1024 to 1366)) {
            resize(width, height)
            assertTrue(!toolsBeside(), "$width x $height")
        }
        for ((width, height) in listOf(840 to 646, 1024 to 768, 1280 to 800, 840 to 480)) {
            resize(width, height)
            assertTrue(toolsBeside(), "$width x $height")
        }
        rule.onNodeWithText("Straighten").assertExists()

        click("Save")
        waitForEdits(host, 1)
        val patch = host.edits.single().second as EditPatch.Editor
        assertEquals(listOf(EditStep.Filter(FilterName.Warm, 100), EditStep.Rotate(90), EditStep.Flip()), patch.steps)
    }

    /** On Draw in a window with empty space on both sides of the photo; returns where the photo begins. */
    private fun openDrawWithSpaceAround(): Float {
        show(ViewerHost(testItems(1), capabilities = editing))
        openEditor()
        click("Draw")
        val node = rule.onNodeWithTag(EDITOR_IMAGE_TAG).fetchSemanticsNode()
        val left = fitRect(IntSize(400, 300), IntSize(node.size.width, node.size.height)).left
        assertTrue(left > 60f, "space beside the photo: $left")
        return left
    }

    @Test
    @Config(qualifiers = "w1280dp-h600dp-land-mdpi")
    fun `a stroke starts on the photo or at most 24 dp from it`() {
        val left = openDrawWithSpaceAround()
        fun strokeFrom(x: Float) {
            rule.onNodeWithTag(EDITOR_IMAGE_TAG).performTouchInput { swipe(Offset(x, centerY), center, durationMillis = 200) }
            rule.waitForIdle()
        }
        strokeFrom(left - 26f)
        rule.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        strokeFrom(left - 22f)
        rule.onNodeWithContentDescription("Undo").assertIsEnabled()
    }

    @Test
    @Config(qualifiers = "w1280dp-h600dp-land-mdpi")
    fun `a thumb resting beside the photo draws nothing and does not stop another finger from drawing`() {
        openDrawWithSpaceAround()
        val photo = rule.onNodeWithTag(EDITOR_IMAGE_TAG)
        photo.performTouchInput { down(0, Offset(5f, centerY)) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Undo").assertIsNotEnabled()
        repeat(2) {
            photo.performTouchInput {
                down(1, center)
                moveTo(1, center + Offset(50f, 20f * it))
                up(1)
            }
            rule.waitForIdle()
        }
        photo.performTouchInput { up(0) }
        rule.waitForIdle()
        // Two strokes, two steps.
        press("Undo")
        rule.onNodeWithContentDescription("Undo").assertIsEnabled()
        press("Undo")
        rule.onNodeWithContentDescription("Undo").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun `the side panel shows every option without scrolling sideways`() {
        val host = ViewerHost(testItems(1), capabilities = editing)
        show(host)
        openEditor()
        for ((tab, last) in listOf("Filters" to "B&W", "Adjust" to "Sharpness", "Crop" to "Original")) {
            click(tab)
            rule.onNodeWithText(last).assertIsDisplayed()
        }
    }

    @Test
    fun `without the edit capability or onEdit there is neither quick editing nor the editor`() {
        val host = ViewerHost(testItems(1), capabilities = editing, withHandlers = false, itemState = mapOf("a" to ItemState()))
        show(host)
        assertTrue(rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Edit")).fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Rotate right")).fetchSemanticsNodes().isEmpty())
    }
}
