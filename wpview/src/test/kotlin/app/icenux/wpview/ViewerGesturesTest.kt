package app.icenux.wpview

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.doubleClick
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
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class ViewerGesturesTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun dp(value: Float): Float = value * rule.density.density

    private fun show(host: ViewerHost) {
        val images = TestImages(rule.activity)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
    }

    private fun stage() = rule.onNodeWithTag(STAGE_TAG)

    /** Drags one finger by ([dx], [dy]) in small steps and lifts it. */
    private fun drag(dx: Float, dy: Float) {
        stage().performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(dx / 10, dy / 10)) }
            up()
        }
        rule.waitForIdle()
    }

    /** Lets a pending single tap through (it waits for a possible double tap). */
    private fun settleTap() {
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
    }

    @Test
    fun `S-01 swipe left past the threshold proposes the next index after the animation`() {
        val host = ViewerHost(testItems(5), index = 2, controlled = false)
        show(host)
        rule.mainClock.autoAdvance = false
        stage().performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(-dp(90f) / 10, 0f)) }
            up()
        }
        rule.mainClock.advanceTimeBy(50)
        assertEquals(emptyList<Int>(), host.indexChanges, "no index change before the swipe animation ends")
        rule.mainClock.advanceTimeBy(400)
        assertEquals(listOf(3), host.indexChanges)
        rule.mainClock.autoAdvance = true
        rule.mainClock.advanceTimeBy(3_000)
        rule.waitForIdle()
        // The host did not apply the index, so the viewer still shows item 2.
        assertEquals(2, host.index)
        rule.onNodeWithText("c.jpg").assertExists()
    }

    @Test
    fun `S-01 the host applies the index and the next item shows`() {
        val host = ViewerHost(testItems(5), index = 2)
        show(host)
        drag(-dp(90f), 0f)
        assertEquals(listOf(3), host.indexChanges)
        rule.onNodeWithText("d.jpg").assertExists()
        drag(dp(90f), 0f)
        assertEquals(listOf(3, 2), host.indexChanges)
        rule.onNodeWithText("c.jpg").assertExists()
    }

    @Test
    fun `S-01 swipe under the threshold springs back`() {
        val host = ViewerHost(testItems(5), index = 2)
        show(host)
        drag(-dp(50f), 0f)
        assertEquals(emptyList<Int>(), host.indexChanges)
    }

    @Test
    fun `S-02 swipe right at the start without more items springs back`() {
        val host = ViewerHost(testItems(5), index = 0, hasMore = HasMore(prev = false, next = true))
        show(host)
        drag(dp(150f), 0f)
        assertEquals(emptyList<Int>(), host.indexChanges)
        rule.onNodeWithText("a.jpg").assertExists()
    }

    @Test
    fun `S-10 zoomed in, a drag pans and neither navigates nor closes`() {
        val host = ViewerHost(testItems(5), index = 2)
        show(host)
        stage().performTouchInput { doubleClick(center) }
        rule.waitForIdle()
        drag(-dp(150f), 0f)
        drag(0f, dp(200f))
        drag(dp(150f), dp(150f))
        assertEquals(emptyList<Int>(), host.indexChanges)
        assertEquals(0, host.closes)
    }

    @Test
    fun `S-11 after pinching back to 1x a swipe navigates and closes again`() {
        val host = ViewerHost(testItems(5), index = 2)
        show(host)
        stage().performTouchInput { doubleClick(center) }
        rule.waitForIdle()
        drag(-dp(150f), 0f)
        assertEquals(emptyList<Int>(), host.indexChanges)
        stage().performTouchInput {
            pinch(
                start0 = center + Offset(-dp(150f), 0f),
                end0 = center + Offset(-dp(10f), 0f),
                start1 = center + Offset(dp(150f), 0f),
                end1 = center + Offset(dp(10f), 0f),
            )
        }
        rule.waitForIdle()
        drag(-dp(150f), 0f)
        assertEquals(listOf(3), host.indexChanges)
        drag(0f, dp(150f))
        assertEquals(1, host.closes)
    }

    @Test
    fun `S-12 swipe down past 100dp closes, under it the photo returns`() {
        val host = ViewerHost(testItems(3), index = 1)
        show(host)
        drag(0f, dp(80f))
        assertEquals(0, host.closes)
        drag(0f, -dp(200f))
        assertEquals(0, host.closes)
        drag(0f, dp(120f))
        assertEquals(1, host.closes)
    }

    @Test
    fun `S-13 close button, swipe down and system back each call onClose`() {
        val host = ViewerHost(testItems(3), index = 1)
        show(host)
        rule.onNodeWithContentDescription("Close").performClick()
        assertEquals(1, host.closes)
        drag(0f, dp(150f))
        assertEquals(2, host.closes)
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(3, host.closes)
    }

    @Test
    fun `S-13 without onClose there is no close button and swipe down does nothing`() {
        val host = ViewerHost(testItems(3), index = 1, withClose = false)
        show(host)
        rule.onNodeWithContentDescription("Close").assertDoesNotExist()
        drag(0f, dp(150f))
        rule.onNodeWithText("b.jpg").assertExists()
    }

    @Test
    fun `S-14 a tap hides and shows the chrome, a swipe does not toggle it`() {
        val host = ViewerHost(testItems(5), index = 2)
        show(host)
        stage().performTouchInput { click(center) }
        settleTap()
        rule.onNodeWithContentDescription("Close").assertDoesNotExist()
        rule.onNodeWithText("c.jpg").assertDoesNotExist()
        stage().performTouchInput { click(center) }
        settleTap()
        rule.onNodeWithContentDescription("Close").assertExists()
        drag(-dp(150f), 0f)
        settleTap()
        assertEquals(listOf(3), host.indexChanges)
        rule.onNodeWithContentDescription("Close").assertExists()
    }

    @Test
    fun `S-15 a 500 ms long press reports the context menu with screen coordinates`() {
        val host = ViewerHost(testItems(3), index = 1)
        show(host)
        val node = stage().fetchSemanticsNode()
        val at = Offset(node.size.width * 0.3f, node.size.height * 0.6f)
        rule.mainClock.autoAdvance = false
        stage().performTouchInput { down(at) }
        rule.mainClock.advanceTimeBy(400)
        assertTrue(host.contextMenus.isEmpty(), "not before 500 ms")
        rule.mainClock.advanceTimeBy(200)
        stage().performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(1, host.contextMenus.size)
        val (id, point) = host.contextMenus.single()
        assertEquals("b", id)
        val expected = node.positionOnScreen + at
        assertTrue(abs(point.x - expected.x) < 2f && abs(point.y - expected.y) < 2f, "$point != $expected")
        // The long press neither toggles the chrome nor navigates.
        settleTap()
        rule.onNodeWithContentDescription("Close").assertExists()
        assertEquals(emptyList<Int>(), host.indexChanges)
    }

    @Test
    fun `S-16 moving past the tap threshold before 500 ms cancels the long press and the swipe goes on`() {
        val host = ViewerHost(testItems(3), index = 1)
        show(host)
        rule.mainClock.autoAdvance = false
        stage().performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(200)
        stage().performTouchInput { repeat(10) { moveBy(Offset(-dp(12f), 0f)) } }
        rule.mainClock.advanceTimeBy(600)
        stage().performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertTrue(host.contextMenus.isEmpty())
        assertEquals(listOf(2), host.indexChanges)
    }
}
