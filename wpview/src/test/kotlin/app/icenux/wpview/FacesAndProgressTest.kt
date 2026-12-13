package app.icenux.wpview

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.FaceBox
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.contract.Progress
import app.icenux.wpview.testing.TestImages
import app.icenux.wpview.testing.ViewerHost
import app.icenux.wpview.testing.testItems
import app.icenux.wpview.ui.PROGRESS_TAG
import app.icenux.wpview.ui.FACES_TAG
import app.icenux.wpview.view.STAGE_TAG
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class FacesAndProgressTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    /** A face in the middle of the photo (the photo is centred on the stage). */
    private val face = FaceBox(id = "f1", x = 0.4f, y = 0.4f, w = 0.2f, h = 0.2f, name = "User")

    private fun show(host: ViewerHost) {
        val images = TestImages(rule.activity)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
    }

    private fun stage() = rule.onNodeWithTag(STAGE_TAG)

    private fun tap(at: (width: Float, height: Float) -> Offset) {
        stage().performTouchInput { click(at(width.toFloat(), height.toFloat())) }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
    }

    private fun tapFace() = tap { w, h -> Offset(w / 2, h / 2) }

    /** A point on the photo, away from the face. */
    private fun tapBeside() = tap { w, h -> Offset(w * 0.1f, h / 2) }

    private fun chromeShown() = rule.onNodeWithContentDescription("Close").isDisplayedSafely()

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.isDisplayedSafely(): Boolean =
        runCatching { assertExists() }.isSuccess

    private fun facesHost(
        capabilities: Capabilities = Capabilities(faces = true),
        showFaces: Boolean? = true,
        controlled: Boolean = false,
        faces: List<FaceBox> = listOf(face),
    ) = ViewerHost(
        testItems(3),
        capabilities = capabilities,
        itemState = mapOf("a" to ItemState(faces = faces)),
        showFaces = showFaces,
        facesControlled = controlled,
    )

    @Test
    fun `S-19 a tap on a face box emits onFaceTap and keeps the chrome, a tap beside it toggles the chrome`() {
        val host = facesHost()
        show(host)
        rule.onNodeWithTag(FACES_TAG).assertExists()
        tapFace()
        assertEquals(listOf("a:f1"), host.faceTaps.map { it.first })
        val node = stage().fetchSemanticsNode()
        val expected = node.positionOnScreen + Offset(node.size.width / 2f, node.size.height / 2f)
        val at = host.faceTaps.single().second
        assertTrue(abs(at.x - expected.x) < 2f && abs(at.y - expected.y) < 2f, "$at != $expected")
        assertTrue(chromeShown())
        tapBeside()
        assertTrue(!chromeShown())
        assertEquals(1, host.faceTaps.size)
    }

    @Test
    fun `S-19 without the faces capability a tap on a box toggles the chrome`() {
        val host = facesHost(capabilities = Capabilities())
        show(host)
        rule.onNodeWithTag(FACES_TAG).assertExists()
        tapFace()
        assertTrue(host.faceTaps.isEmpty())
        assertTrue(!chromeShown())
    }

    @Test
    fun `faces are hidden by default and a tap there toggles the chrome`() {
        val host = facesHost(showFaces = null)
        show(host)
        rule.onNodeWithTag(FACES_TAG).assertDoesNotExist()
        rule.onNodeWithText("Hide faces").assertDoesNotExist()
        tapFace()
        assertTrue(host.faceTaps.isEmpty())
    }

    @Test
    fun `the Hide faces pill hides the boxes when the viewer owns the state`() {
        val host = facesHost()
        show(host)
        rule.onNodeWithText("Hide faces").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(FACES_TAG).assertDoesNotExist()
        rule.onNodeWithText("Hide faces").assertDoesNotExist()
    }

    @Test
    fun `the Hide faces pill asks the host when it owns the state`() {
        val host = facesHost(controlled = true)
        show(host)
        rule.onNodeWithText("Hide faces").performClick()
        rule.waitForIdle()
        assertEquals(listOf("faces:false"), host.events)
        rule.onNodeWithTag(FACES_TAG).assertDoesNotExist()
    }

    @Test
    fun `boxes stay while browsing and a photo without faces says so`() {
        val host = facesHost()
        show(host)
        rule.onNodeWithText("No faces are marked in this one.").assertDoesNotExist()
        host.index = 1
        rule.waitForIdle()
        rule.onNodeWithText("Hide faces").assertExists()
        rule.onNodeWithText("No faces are marked in this one.").assertExists()
        host.index = 0
        rule.waitForIdle()
        rule.onNodeWithTag(FACES_TAG).assertExists()
    }

    @Test
    fun `S-15 a right click reports the context menu and does not toggle the chrome`() {
        val host = ViewerHost(testItems(3), index = 1)
        show(host)
        val node = stage().fetchSemanticsNode()
        val at = Offset(node.size.width * 0.25f, node.size.height * 0.5f)
        stage().performMouseInput { rightClick(at) }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        assertEquals(listOf("b"), host.contextMenus.map { it.first })
        val expected = node.positionOnScreen + at
        val point = host.contextMenus.single().second
        assertTrue(abs(point.x - expected.x) < 2f && abs(point.y - expected.y) < 2f, "$point != $expected")
        assertTrue(chromeShown())
    }

    @Test
    fun `F-12 the progress line shows the current item's progress`() {
        val host = ViewerHost(
            testItems(3),
            itemState = mapOf("a" to ItemState(progress = Progress.Determinate(0.4f)), "b" to ItemState(progress = Progress.Indeterminate)),
        )
        show(host)
        rule.onNodeWithTag(PROGRESS_TAG).assert(
            SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0.4f, 0f..1f)),
        )
        host.index = 1
        rule.waitForIdle()
        rule.onNodeWithTag(PROGRESS_TAG).assert(
            SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate),
        )
        host.index = 2
        rule.waitForIdle()
        rule.onNodeWithTag(PROGRESS_TAG).assertDoesNotExist()
    }
}
