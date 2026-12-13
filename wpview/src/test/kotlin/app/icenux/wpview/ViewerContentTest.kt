package app.icenux.wpview

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.Direction
import app.icenux.wpview.contract.HasMore
import app.icenux.wpview.contract.ViewerItem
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class ViewerContentTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(host: ViewerHost, images: TestImages = TestImages(rule.activity)) {
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
    }

    @Test
    fun `S-03 at the edge of the window more items are requested once`() {
        val host = ViewerHost(testItems(10), index = 1, hasMore = HasMore(prev = true, next = true))
        show(host)
        assertEquals(listOf(Direction.Prev), host.requests)
        host.items = host.items.toList()
        rule.waitForIdle()
        assertEquals(listOf(Direction.Prev), host.requests)
        host.index = 8
        rule.waitForIdle()
        assertEquals(listOf(Direction.Prev, Direction.Next), host.requests)
    }

    @Test
    fun `S-03 no request where hasMore is false`() {
        val host = ViewerHost(testItems(3), index = 1, hasMore = HasMore(prev = false, next = false))
        show(host)
        assertEquals(emptyList<Direction>(), host.requests)
    }

    @Test
    fun `S-35 empty items show the empty state`() {
        val host = ViewerHost(emptyList(), index = 0)
        show(host)
        rule.onNodeWithText("There is nothing to show.").assertExists()
        assertEquals(0, host.closes)
    }

    @Test
    fun `S-35 when the last item disappears the viewer asks to close`() {
        val host = ViewerHost(testItems(1), index = 0)
        show(host)
        host.items = emptyList()
        rule.waitForIdle()
        assertEquals(1, host.closes)
        rule.onNodeWithText("There is nothing to show.").assertExists()
    }

    @Test
    fun `index past the end does not crash and shows the empty state`() {
        val host = ViewerHost(testItems(3), index = 3)
        show(host)
        rule.onNodeWithText("There is nothing to show.").assertExists()
        host.index = 2
        rule.waitForIdle()
        rule.onNodeWithText("c.jpg").assertExists()
    }

    @Test
    fun `S-55 thumbnail and preview load first, the original only after zooming in`() {
        val item = ViewerItem(id = "p", filename = "p.jpg", thumbSrc = "test://t/p", previewSrc = "test://p/p", fullSrc = "test://f/p")
        val images = TestImages(rule.activity)
        show(ViewerHost(listOf(item), index = 0), images)
        assertTrue("test://t/p" in images.requested)
        assertTrue("test://p/p" in images.requested)
        assertFalse("test://f/p" in images.requested)
        rule.onNodeWithTag(STAGE_TAG).performTouchInput { doubleClick(center) }
        rule.waitForIdle()
        assertTrue("test://f/p" in images.requested)
    }

    @Test
    fun `S-56 the filename comes from the item and hides with the chrome`() {
        val items = listOf(
            ViewerItem(id = "1", thumbSrc = "test://t/1", fullSrc = "https://e.com/photos/holiday%201.jpg?v=2"),
            ViewerItem(id = "2", thumbSrc = "test://t/2", fullSrc = "test://f/2", meta = mapOf("filename" to "meta.jpg")),
        )
        val host = ViewerHost(items, index = 0)
        show(host)
        rule.onNodeWithText("holiday 1.jpg").assertExists()
        host.index = 1
        rule.waitForIdle()
        rule.onNodeWithText("meta.jpg").assertExists()
        rule.onNodeWithTag(STAGE_TAG).performTouchInput { click(center) }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithText("meta.jpg").assertDoesNotExist()
    }

    @Test
    fun `top bar shows slideshow only with present and photobar always`() {
        val host = ViewerHost(testItems(2), index = 0)
        show(host)
        rule.onNodeWithContentDescription("Photo bar").assertExists()
        rule.onNodeWithContentDescription("Slideshow").assertDoesNotExist()
        host.capabilities = Capabilities(present = true)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Slideshow").assertExists()
    }

    @Test
    fun `a photo that cannot load shows the error and the viewer keeps working`() {
        val images = TestImages(rule.activity, failing = setOf("test://full/a"))
        val host = ViewerHost(testItems(2), index = 0)
        show(host, images)
        rule.onNodeWithText("This photo cannot be shown.").assertExists()
        rule.onNodeWithContentDescription("Close").assertExists()
    }
}
