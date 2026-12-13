package app.icenux.wpview.present

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.HasMore
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.SlideshowTransition
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.testing.TestImages
import app.icenux.wpview.testing.ViewerHost
import app.icenux.wpview.testing.testItems
import app.icenux.wpview.testing.testVideo
import app.icenux.wpview.view.STAGE_TAG
import app.icenux.wpview.view.SWIPE_SETTLE_MS
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val INTERVAL = 4_000L
private const val FRAME = 16L

/**
 * The slideshow (F-11, S-51). The clock is in the tests' hands from the first frame, so the
 * moment a step starts can be told from the moment the host hears about it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class PresentationTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val present = Capabilities(present = true)

    private fun host(
        transition: SlideshowTransition = SlideshowTransition.Fade,
        index: Int = 0,
        settings: Settings = Settings(slideshowTransition = transition, autoplaySlideshow = true),
        items: List<ViewerItem> = testItems(3),
        hasMore: HasMore = HasMore(prev = false, next = false),
        capabilities: Capabilities = present,
    ) = ViewerHost(items, index = index, settings = settings, hasMore = hasMore, capabilities = capabilities)

    private fun show(host: ViewerHost) {
        val images = TestImages(rule.activity)
        rule.mainClock.autoAdvance = false
        rule.setContent { host.Content(images.loader) }
        advance(2 * FRAME)
    }


    /** Moves the virtual clock with frames, as the screen would. */
    private fun advance(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
    }

    /** Frame after frame until [done]; fails after [limit] ms. */
    private fun advanceUntil(limit: Long = INTERVAL + 1_000, done: () -> Boolean) {
        var spent = 0L
        while (!done()) {
            check(spent <= limit) { "nothing happened within $limit ms" }
            advance(FRAME)
            spent += FRAME
        }
    }

    private fun transitionShown() = rule.onAllNodesWithTag(TRANSITION_TAG).fetchSemanticsNodes().isNotEmpty()

    private fun tapStage() {
        rule.onNodeWithTag(STAGE_TAG).performTouchInput { click(center) }
        // A single tap waits for a possible second one.
        advance(500)
    }

    /** Runs one overlay transition and checks the index comes only after it. */
    private fun checkOverlayTransition(host: ViewerHost, expected: Int) {
        advance(INTERVAL - 1_000)
        assertTrue(!transitionShown(), "no step before the interval")
        advanceUntil { transitionShown() }
        assertEquals(emptyList(), host.indexChanges)
        advance(TRANSITION_MS / 2L)
        assertEquals(emptyList(), host.indexChanges, "not while the transition runs")
        assertTrue(transitionShown())
        advance(TRANSITION_MS / 2L + 3 * FRAME)
        assertEquals(listOf(expected), host.indexChanges)
        advance(2 * FRAME)
        assertTrue(!transitionShown(), "the incoming picture goes once the host moved on")
    }

    @Test
    fun `S-51 fade proposes the next index only after the animation`() {
        val host = host(SlideshowTransition.Fade)
        show(host)
        checkOverlayTransition(host, expected = 1)
    }

    @Test
    fun `S-51 slide slides the next item in like a swipe and proposes the index after it`() {
        val host = host(SlideshowTransition.Slide)
        show(host)
        val right = rule.onNodeWithTag(STAGE_TAG).getBoundsInRoot().right.value
        // The outgoing photo is clipped by the stage: its right edge shows the slide.
        advanceUntil { rule.onNodeWithContentDescription("a.jpg").getBoundsInRoot().right.value < right - 1f }
        assertTrue(!transitionShown(), "slide moves the stage, no overlay")
        advance(SWIPE_SETTLE_MS / 2L)
        assertEquals(emptyList(), host.indexChanges)
        advance(SWIPE_SETTLE_MS / 2L + 3 * FRAME)
        assertEquals(listOf(1), host.indexChanges)
    }

    @Test
    fun `S-51 zoom, flip and blur look half way between the items and propose the index after it`() {
        for (transition in listOf(SlideshowTransition.Zoom, SlideshowTransition.Flip, SlideshowTransition.Blur)) {
            val (outgoing, incoming) = transitionLooks(transition, 0.5f)
            assertTrue(outgoing.alpha in 0.01f..0.99f && incoming.alpha in 0.01f..0.99f, "$transition halfway: $outgoing $incoming")
            assertEquals(0f, transitionLooks(transition, 1f).first.alpha)
            assertEquals(LayerLook(alpha = 1f), transitionLooks(transition, 1f).second)
            assertEquals(LayerLook(alpha = 1f), transitionLooks(transition, 0f).first)
        }
        // One composition per test: the full run with blur.
        val host = host(SlideshowTransition.Blur)
        show(host)
        checkOverlayTransition(host, expected = 1)
    }

    @Test
    fun `S-51 none changes the index right away`() {
        val host = host(SlideshowTransition.None)
        show(host)
        advanceUntil { host.indexChanges.isNotEmpty() }
        assertEquals(listOf(1), host.indexChanges)
        assertTrue(!transitionShown())
    }

    @Test
    fun `slide to an item that is not the neighbour fades`() {
        val host = host(
            index = 2,
            settings = Settings(slideshowTransition = SlideshowTransition.Slide, slideshowLoop = true, autoplaySlideshow = true),
        )
        show(host)
        checkOverlayTransition(host, expected = 0)
    }

    @Test
    fun `the slideshow goes on item after item`() {
        val host = host(SlideshowTransition.Fade, items = testItems(4))
        show(host)
        advanceUntil(limit = 3 * (INTERVAL + 1_000)) { host.indexChanges.size == 3 }
        assertEquals(listOf(1, 2, 3), host.indexChanges)
    }

    @Test
    fun `the slideshow runs without chrome and a tap stops it`() {
        val host = host()
        show(host)
        rule.onNodeWithContentDescription("Close").assertDoesNotExist()
        tapStage()
        rule.onNodeWithContentDescription("Close").assertExists()
        advance(3 * INTERVAL)
        assertEquals(emptyList(), host.indexChanges)
    }

    @Test
    fun `at the end of the window without more items the slideshow stops`() {
        val host = host(index = 2)
        show(host)
        advance(INTERVAL + 1_000)
        assertEquals(emptyList(), host.indexChanges)
        rule.onNodeWithContentDescription("Close").assertExists()
    }

    @Test
    fun `at the end of the window with more items the slideshow waits for them`() {
        val host = host(index = 2, hasMore = HasMore(prev = false, next = true))
        show(host)
        advance(2 * INTERVAL + 500)
        assertEquals(emptyList(), host.indexChanges)
        rule.onNodeWithContentDescription("Close").assertDoesNotExist()
        host.items = testItems(5)
        host.hasMore = HasMore(prev = false, next = false)
        advanceUntil(limit = 2 * INTERVAL) { host.indexChanges.isNotEmpty() }
        assertEquals(listOf(3), host.indexChanges)
    }

    @Test
    fun `autoplaySlideshow starts the slideshow on open, only with present`() {
        val host = host()
        show(host)
        rule.onNodeWithContentDescription("Close").assertDoesNotExist()
        advanceUntil { host.indexChanges.isNotEmpty() }
        assertEquals(listOf(1), host.indexChanges)
    }

    @Test
    fun `the slideshow button in the top bar starts it`() {
        val host = host(settings = Settings())
        val images = TestImages(rule.activity)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Slideshow").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Close").assertDoesNotExist()
        rule.mainClock.advanceTimeBy(INTERVAL + TRANSITION_MS + 500)
        rule.waitForIdle()
        assertEquals(listOf(1), host.indexChanges)
    }

    @Test
    fun `autoplaySlideshow without the capability present does nothing`() {
        val host = host(capabilities = Capabilities())
        show(host)
        rule.onNodeWithContentDescription("Close").assertExists()
        rule.onNodeWithContentDescription("Slideshow").assertDoesNotExist()
        advance(2 * INTERVAL)
        assertEquals(emptyList(), host.indexChanges)
    }

    @Test
    fun `a video plays muted to its end before the slideshow moves on`() {
        val items = listOf(testItems(1)[0], testVideo("v"), testItems(3)[2])
        val host = host(index = 1, items = items)
        show(host)
        val player = host.players.last
        assertTrue("muted:true" in player.calls, player.calls.toString())
        assertTrue(player.calls.indexOf("muted:true") < player.calls.lastIndexOf("play"), player.calls.toString())
        assertTrue(player.status.playing)
        advance(3 * INTERVAL)
        assertEquals(emptyList(), host.indexChanges, "a video is not timed")
        player.status.playing = false
        player.status.ended = true
        advanceUntil(limit = 2_000) { host.indexChanges.isNotEmpty() }
        assertEquals(listOf(2), host.indexChanges)
    }

    @Test
    fun `stopping the slideshow gives the video its sound back`() {
        val items = listOf(testItems(1)[0], testVideo("v"))
        val host = host(index = 1, items = items)
        show(host)
        tapStage()
        advance(2 * FRAME)
        assertEquals("muted:false", host.players.last.calls.last { it.startsWith("muted:") })
    }
}
