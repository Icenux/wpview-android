package app.icenux.wpview.gestures

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import app.icenux.wpview.VIEWER_TAG
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.testing.AllActions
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

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class KeyboardTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(host: ViewerHost) {
        val images = TestImages(rule.activity)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
    }

    private fun keys(block: KeyInjectionScope.() -> Unit) {
        rule.onNodeWithTag(VIEWER_TAG).performKeyInput(block)
        rule.waitForIdle()
    }

    @Test
    fun `S-04 arrows go to the next and previous item, Esc closes`() {
        val host = ViewerHost(testItems(5), index = 2)
        show(host)
        keys { pressKey(Key.DirectionRight) }
        assertEquals(listOf(3), host.indexChanges)
        keys { pressKey(Key.DirectionLeft) }
        assertEquals(listOf(3, 2), host.indexChanges)
        keys { pressKey(Key.Escape) }
        assertEquals(1, host.closes)
    }

    @Test
    fun `S-04 arrows stop at the edges of the window`() {
        val host = ViewerHost(testItems(2), index = 0)
        show(host)
        keys { pressKey(Key.DirectionLeft) }
        keys { pressKey(Key.DirectionRight) }
        keys { pressKey(Key.DirectionRight) }
        assertEquals(listOf(1), host.indexChanges)
    }

    @Test
    fun `S-04 keys work with the chrome hidden`() {
        val host = ViewerHost(testItems(3), index = 0)
        show(host)
        rule.onNodeWithTag(STAGE_TAG).performTouchInput { click(center) }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithContentDescription("Close").assertDoesNotExist()
        keys { pressKey(Key.DirectionRight) }
        assertEquals(listOf(1), host.indexChanges)
    }

    @Test
    fun `1 to 5 rate, f toggles favorite, i opens info, at once on screen`() {
        val host = ViewerHost(testItems(3), index = 1, capabilities = AllActions)
        show(host)
        keys { pressKey(Key.Four) }
        keys { pressKey(Key.F) }
        keys { pressKey(Key.I) }
        assertEquals(listOf("rate:b:4", "favorite:b:true", "info:b"), host.events)
        // Optimistic: the bar already shows the new values before the host answers (F-26).
        rule.onNodeWithContentDescription("Remove from favorites").assertExists()
        host.itemState = mapOf("b" to ItemState(rating = 4, favorite = true))
        rule.waitForIdle()
        keys { pressKey(Key.F) }
        assertEquals("favorite:b:false", host.events.last())
    }

    @Test
    fun `rating and favorite keys without the capability do nothing`() {
        val host = ViewerHost(testItems(3), index = 1)
        show(host)
        keys { pressKey(Key.Three) }
        keys { pressKey(Key.F) }
        keys { pressKey(Key.I) }
        assertEquals(emptyList(), host.events)
    }

    @Test
    fun `keys with Ctrl are not viewer shortcuts`() {
        val host = ViewerHost(testItems(3), index = 1, capabilities = AllActions)
        show(host)
        keys { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }
        assertEquals(emptyList(), host.events)
    }

    @Test
    fun `S-04 with the focus in a text field the keys are ignored`() {
        val host = ViewerHost(testItems(5), index = 2, capabilities = AllActions)
        val images = TestImages(rule.activity)
        rule.setContent {
            Column {
                var text by remember { mutableStateOf("") }
                BasicTextField(text, { text = it }, Modifier.fillMaxWidth().testTag("field"))
                Box(Modifier.weight(1f)) { host.Content(images.loader) }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("field").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("field").performKeyInput {
            pressKey(Key.DirectionRight)
            pressKey(Key.Escape)
            pressKey(Key.F)
            pressKey(Key.Three)
        }
        rule.waitForIdle()
        assertEquals(emptyList(), host.indexChanges)
        assertEquals(0, host.closes)
        assertEquals(emptyList(), host.events)
    }
}
