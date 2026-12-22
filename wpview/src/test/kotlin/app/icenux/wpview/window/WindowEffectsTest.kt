package app.icenux.wpview.window

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.WindowInsetsCompat
import app.icenux.wpview.wpview
import app.icenux.wpview.contract.wpviewCallbacks
import app.icenux.wpview.contract.wpviewState
import app.icenux.wpview.testing.TestImages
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
class WindowEffectsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    /** Records what the viewer does to the system bars. */
    private class FakeBars(var state: SystemBarsState) : SystemBars {
        val hiddenHistory = mutableListOf<Boolean>()
        override fun read(): SystemBarsState = state
        override fun enter() {
            state = state.copy(lightStatusBar = false, lightNavigationBar = false, transientBehavior = true)
        }
        override fun setHidden(hidden: Boolean) {
            hiddenHistory += hidden
            state = state.copy(visible = !hidden)
        }
        override fun restore(before: SystemBarsState) {
            state = before
        }
    }

    @Test
    fun `immersive mode follows the chrome and is undone after onClose from a gesture`() {
        val before = SystemBarsState(visible = true, lightStatusBar = true, lightNavigationBar = true, transientBehavior = false)
        val bars = FakeBars(before)
        val images = TestImages(rule.activity)
        var open by mutableStateOf(true)
        rule.setContent {
            if (open) {
                CompositionLocalProvider(LocalSystemBars provides bars) {
                    wpview(
                        state = wpviewState(items = testItems(3), index = 1, itemState = emptyMap()),
                        callbacks = wpviewCallbacks(onIndexChange = {}, onClose = { open = false }),
                        imageLoader = images.loader,
                    )
                }
            }
        }
        rule.waitForIdle()
        assertTrue(bars.state.visible)
        assertFalse(bars.state.lightStatusBar, "light icons on the black viewer")

        rule.onNodeWithTag(STAGE_TAG).performTouchInput { click(center) }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        assertFalse(bars.state.visible, "hidden with the chrome")

        // Swipe down closes even with hidden chrome; the window returns to how it was.
        val distance = 200f * rule.density.density
        rule.onNodeWithTag(STAGE_TAG).performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, distance / 10)) }
            up()
        }
        rule.waitForIdle()
        assertFalse(open)
        assertEquals(before, bars.state)
    }

    @Test
    fun `bars hidden before opening stay hidden after leaving`() {
        val before = SystemBarsState(visible = false, lightStatusBar = false, lightNavigationBar = true, transientBehavior = true)
        val bars = FakeBars(before)
        val images = TestImages(rule.activity)
        var open by mutableStateOf(true)
        rule.setContent {
            if (open) {
                CompositionLocalProvider(LocalSystemBars provides bars) {
                    wpview(
                        state = wpviewState(items = testItems(1), index = 0, itemState = emptyMap()),
                        callbacks = wpviewCallbacks(onIndexChange = {}),
                        imageLoader = images.loader,
                    )
                }
            }
        }
        rule.waitForIdle()
        assertTrue(bars.state.visible, "the viewer shows the bars together with its chrome")
        open = false
        rule.waitForIdle()
        assertEquals(before, bars.state)
    }

    @Test
    fun `picture-in-picture hides the chrome but leaves the system bars alone`() {
        val before = SystemBarsState(visible = true, lightStatusBar = true, lightNavigationBar = true, transientBehavior = false)
        val bars = FakeBars(before)
        val images = TestImages(rule.activity)
        rule.setContent {
            CompositionLocalProvider(LocalSystemBars provides bars) {
                wpview(
                    state = wpviewState(items = testItems(3), index = 1, itemState = emptyMap()),
                    callbacks = wpviewCallbacks(onIndexChange = {}, onClose = {}),
                    imageLoader = images.loader,
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Close").assertExists()
        val shownBefore = bars.hiddenHistory.toList()

        rule.runOnUiThread { rule.activity.onPictureInPictureModeChanged(true, rule.activity.resources.configuration) }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Close").assertDoesNotExist()
        assertEquals(shownBefore, bars.hiddenHistory, "no bar change while in picture-in-picture")

        rule.runOnUiThread { rule.activity.onPictureInPictureModeChanged(false, rule.activity.resources.configuration) }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Close").assertExists()
        assertEquals(shownBefore, bars.hiddenHistory, "no insets animation on the way back")
        assertTrue(bars.state.visible)
    }

    @Test
    fun `bars count as shown when the status bar is, even if another bar type is missing`() {
        val shown = WindowInsetsCompat.Builder()
            .setVisible(WindowInsetsCompat.Type.statusBars(), true)
            .setVisible(WindowInsetsCompat.Type.navigationBars(), false)
            .setVisible(WindowInsetsCompat.Type.captionBar(), false)
            .build()
        assertTrue(barsVisible(shown))
        val hidden = WindowInsetsCompat.Builder()
            .setVisible(WindowInsetsCompat.Type.statusBars(), false)
            .setVisible(WindowInsetsCompat.Type.navigationBars(), false)
            .build()
        assertFalse(barsVisible(hidden))
        // A view not yet attached has no insets; nothing was hidden by then.
        assertTrue(barsVisible(null))
    }
}
