package app.icenux.wpview.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.present.PHOTO_BAR_TAG
import app.icenux.wpview.present.photoBarItemTag
import app.icenux.wpview.contract.Direction
import app.icenux.wpview.contract.HasMore
import app.icenux.wpview.testing.TestImages
import app.icenux.wpview.testing.ViewerHost
import app.icenux.wpview.testing.testItems
import app.icenux.wpview.view.STAGE_TAG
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
class PhotoBarTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun dp(value: Float): Float = value * rule.density.density

    private fun show(host: ViewerHost, open: Boolean = true) {
        val images = TestImages(rule.activity)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
        if (open) {
            rule.onNodeWithContentDescription("Photo bar").performClick()
            rule.waitForIdle()
        }
    }

    @Test
    fun `the photobar shows only after its toggle in the top bar`() {
        show(ViewerHost(testItems(5), index = 2), open = false)
        rule.onNodeWithTag(PHOTO_BAR_TAG).assertDoesNotExist()
        rule.onNodeWithContentDescription("Photo bar").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(PHOTO_BAR_TAG).assertExists()
        rule.onNodeWithContentDescription("Photo bar").assertIsSelected()
    }

    @Test
    fun `S-52 a tap on a thumbnail proposes its index`() {
        val host = ViewerHost(testItems(5), index = 2)
        show(host)
        rule.onNodeWithTag(photoBarItemTag("d")).performClick()
        rule.waitForIdle()
        assertEquals(listOf(3), host.indexChanges)
        rule.onNodeWithText("d.jpg").assertExists()
    }

    @Test
    fun `the current item is highlighted and in the middle`() {
        val host = ViewerHost(testItems(20), index = 10)
        show(host)
        rule.onNodeWithTag(photoBarItemTag("k")).assertIsSelected()
        rule.onNodeWithTag(photoBarItemTag("j")).assertIsNotSelected()
        val bar = rule.onNodeWithTag(PHOTO_BAR_TAG).getBoundsInRoot()
        val current = rule.onNodeWithTag(photoBarItemTag("k")).getBoundsInRoot()
        val middle = (bar.left + bar.right) / 2
        val centre = (current.left + current.right) / 2
        assertTrue((middle - centre).value in -2f..2f, "current at $centre, bar middle at $middle")
    }

    @Test
    fun `S-52 near the edge of the window it asks for more, once per window`() {
        val host = ViewerHost(testItems(26), index = 0, hasMore = HasMore(prev = false, next = true))
        show(host)
        assertEquals(emptyList(), host.requests)
        rule.onNodeWithTag(PHOTO_BAR_TAG).performScrollToIndex(25)
        rule.waitForIdle()
        assertEquals(listOf(Direction.Next), host.requests)
        rule.onNodeWithTag(PHOTO_BAR_TAG).performScrollToIndex(24)
        rule.onNodeWithTag(PHOTO_BAR_TAG).performScrollToIndex(25)
        rule.waitForIdle()
        assertEquals(listOf(Direction.Next), host.requests)
    }

    @Test
    fun `S-52 near the start it asks for the previous window when there is one`() {
        val host = ViewerHost(testItems(26), index = 25, hasMore = HasMore(prev = true, next = false))
        show(host)
        val before = host.requests.count { it == Direction.Prev }
        rule.onNodeWithTag(PHOTO_BAR_TAG).performScrollToIndex(0)
        rule.waitForIdle()
        assertEquals(before + 1, host.requests.count { it == Direction.Prev })
    }

    @Test
    fun `S-57 a horizontal drag on the photobar scrolls it and never navigates`() {
        val host = ViewerHost(testItems(20), index = 10)
        show(host)
        rule.onNodeWithTag(PHOTO_BAR_TAG).performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(-dp(30f), 0f)) }
            up()
        }
        rule.mainClock.advanceTimeBy(2_000)
        rule.waitForIdle()
        assertEquals(emptyList(), host.indexChanges)
        rule.onNodeWithText("k.jpg").assertExists()
    }

    @Test
    fun `the photobar hides with the chrome`() {
        val host = ViewerHost(testItems(5), index = 2)
        show(host)
        rule.onNodeWithTag(STAGE_TAG).performTouchInput { click(Offset(centerX, top + height / 3)) }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithTag(PHOTO_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun `R-03 photobar and slideshow sit on the right of the top bar, close last`() {
        show(ViewerHost(testItems(3), index = 1, capabilities = Capabilities(present = true)), open = false)
        val name = rule.onNodeWithText("b.jpg").getBoundsInRoot()
        val photoBar = rule.onNodeWithContentDescription("Photo bar").getBoundsInRoot()
        val slideshow = rule.onNodeWithContentDescription("Slideshow").getBoundsInRoot()
        val close = rule.onNodeWithContentDescription("Close").getBoundsInRoot()
        assertTrue(name.right <= photoBar.left)
        assertTrue(photoBar.right <= slideshow.left)
        assertTrue(slideshow.right <= close.left)
        assertTrue(photoBar.left > rule.onNodeWithTag(STAGE_TAG).getBoundsInRoot().right / 2)
    }
}
