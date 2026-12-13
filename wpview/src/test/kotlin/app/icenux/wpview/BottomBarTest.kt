package app.icenux.wpview

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.ColorLabel
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.contract.TagOption
import app.icenux.wpview.testing.AllActions
import app.icenux.wpview.testing.TestImages
import app.icenux.wpview.testing.ViewerHost
import app.icenux.wpview.testing.testItems
import app.icenux.wpview.testing.testVideo
import app.icenux.wpview.ui.BOTTOM_BAR_TAG
import app.icenux.wpview.view.STAGE_TAG
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class BottomBarTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(host: ViewerHost) {
        val images = TestImages(rule.activity)
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
    }

    private fun dp(value: Float): Float = value * rule.density.density

    /** Content descriptions of the bottom bar's buttons, left to right. */
    private fun barLabels(): List<String> =
        rule.onNodeWithTag(BOTTOM_BAR_TAG).onChildren().fetchSemanticsNodes().map {
            it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()
        }

    private fun press(label: String) {
        rule.onNodeWithContentDescription(label).performClick()
        rule.waitForIdle()
    }

    @Test
    fun `the bottom bar shows the actions in the order of the spec`() {
        show(ViewerHost(testItems(3), index = 1, capabilities = AllActions))
        assertEquals(
            listOf(
                "Rating", "Add to favorites", "Color label", "Tags", "Rotate left", "Rotate right", "Crop", "Edit",
                "Info", "Share", "Delete",
            ),
            barLabels(),
        )
    }

    @Test
    fun `S-30 actions without a handler are not shown and no bar is left`() {
        show(ViewerHost(testItems(3), index = 1, capabilities = AllActions, withHandlers = false))
        rule.onNodeWithTag(BOTTOM_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun `S-36 a video has no rotate, crop or edit`() {
        show(ViewerHost(listOf(testVideo("v")), capabilities = AllActions))
        assertEquals(
            listOf("Rating", "Add to favorites", "Color label", "Tags", "Info", "Share", "Delete"),
            barLabels(),
        )
    }

    @Test
    fun `S-20 tapping the current rating clears it, another star sets it`() {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(rate = true), itemState = mapOf("a" to ItemState(rating = 3)))
        show(host)
        press("Rating")
        press("3 of 5")
        press("Rating")
        press("4 of 5")
        assertEquals(listOf("rate:a:0", "rate:a:4"), host.events)
    }

    @Test
    fun `S-21 the new rating shows at once and the overlay goes once the truth matches`() {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(rate = true), itemState = mapOf("a" to ItemState(rating = 1)))
        show(host)
        rule.onNodeWithTag(BOTTOM_BAR_TAG).onChildren()[0].assertTextContains("1")
        press("Rating")
        press("4 of 5")
        rule.onNodeWithContentDescription("Rating").assertTextContains("4")
        host.itemState = mapOf("a" to ItemState(rating = 4))
        rule.waitForIdle()
        // The overlay is gone: the next truth shows as it is.
        host.itemState = mapOf("a" to ItemState(rating = 2))
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Rating").assertTextContains("2")
    }

    @Test
    fun `S-22b new truth for the next item during a swipe neither moves the overlay nor makes the swipe jump`() {
        val host = ViewerHost(
            testItems(3),
            capabilities = Capabilities(rate = true),
            itemState = mapOf("a" to ItemState(rating = 1), "b" to ItemState(rating = 1)),
        )
        show(host)
        press("Rating")
        press("4 of 5")
        val stage = rule.onNodeWithTag(STAGE_TAG)
        stage.performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(-dp(15f), 0f)) }
        }
        host.itemState = mapOf("a" to ItemState(rating = 1), "b" to ItemState(rating = 2))
        rule.waitForIdle()
        stage.performTouchInput {
            repeat(5) { moveBy(Offset(-dp(15f), 0f)) }
            up()
        }
        rule.waitForIdle()
        assertEquals(listOf(1), host.indexChanges)
        rule.onNodeWithContentDescription("Rating").assertTextContains("2")
        // A's overlay is still there for A.
        host.index = 0
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Rating").assertTextContains("4")
    }

    @Test
    fun `S-21 favorite toggles optimistically`() {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(favorite = true))
        show(host)
        press("Add to favorites")
        assertEquals(listOf("favorite:a:true"), host.events)
        press("Remove from favorites")
        assertEquals(listOf("favorite:a:true", "favorite:a:false"), host.events)
    }

    @Test
    fun `S-24 tapping the current color label clears it`() {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(colorLabel = true), itemState = mapOf("a" to ItemState(colorLabel = ColorLabel.Red)))
        show(host)
        press("Color label")
        rule.onNodeWithContentDescription("Red").assertIsSelected()
        press("Red")
        press("Color label")
        press("Green")
        press("Color label")
        press("None")
        assertEquals(listOf("label:a:null", "label:a:Green", "label:a:null"), host.events)
    }

    @Test
    fun `S-25 without the rate capability the rating shows read-only, zero shows nothing`() {
        val host = ViewerHost(testItems(2), itemState = mapOf("a" to ItemState(rating = 4), "b" to ItemState(rating = 0)))
        show(host)
        rule.onNodeWithContentDescription("Rating").assertTextContains("4").assertHasNoClickAction()
        host.index = 1
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Rating").assertDoesNotExist()
    }

    @Test
    fun `R-12 favorite, color label and tags show read-only without their capabilities`() {
        val host = ViewerHost(
            testItems(1),
            itemState = mapOf("a" to ItemState(favorite = true, colorLabel = ColorLabel.Blue, tags = listOf("forest"))),
            availableTags = listOf(TagOption("forest", "Forest")),
        )
        show(host)
        assertEquals(listOf("Remove from favorites", "Color label"), barLabels())
        rule.onNodeWithContentDescription("Remove from favorites").assertHasNoClickAction()
        rule.onNodeWithContentDescription("Color label").assertHasNoClickAction()
        rule.onNodeWithText("Forest").assertExists()
        rule.onNodeWithContentDescription("Remove tag Forest").assertDoesNotExist()
    }

    @Test
    fun `S-26 picking a tag toggles it, a chip removes it, no tag capability no button`() {
        val host = ViewerHost(
            testItems(2),
            capabilities = Capabilities(tag = true),
            itemState = mapOf("a" to ItemState(tags = listOf("forest"))),
            availableTags = listOf(TagOption("forest", "Forest"), TagOption("family")),
        )
        show(host)
        press("Tags")
        rule.onNodeWithTag("wpview-tag-option-forest").assertIsOn()
        rule.onNodeWithTag("wpview-tag-option-family").assertIsOff().performClick()
        rule.waitForIdle()
        assertEquals(listOf("tag:a:family"), host.events)
        // Optimistic: the picked tag is checked and shows as a chip at once.
        rule.onNodeWithTag("wpview-tag-option-family").assertIsOn()
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
        press("Remove tag Forest")
        assertEquals(listOf("tag:a:family", "tag:a:forest"), host.events)
        host.capabilities = Capabilities()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Tags").assertDoesNotExist()
    }

    @Test
    fun `S-31 Info emits on every tap`() {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(info = true))
        show(host)
        press("Info")
        press("Info")
        assertEquals(listOf("info:a", "info:a"), host.events)
    }

    @Test
    fun `S-32 Share works for a video too and hides without its capability`() {
        val host = ViewerHost(listOf(testVideo("v")), capabilities = Capabilities(share = true))
        show(host)
        press("Share")
        assertEquals(listOf("share:v"), host.events)
        host.capabilities = Capabilities()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Share").assertDoesNotExist()
    }

    @Test
    fun `S-33 Delete emits at once without a confirmation`() {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(delete = true))
        show(host)
        press("Delete")
        assertEquals(listOf("delete:a"), host.events)
    }

    @Test
    fun `S-34 in trash mode the bar shows Info and Restore`() {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(info = true, restore = true))
        show(host)
        assertEquals(listOf("Info", "Restore"), barLabels())
        press("Restore")
        assertEquals(listOf("restore:a"), host.events)
    }

    @Test
    fun `quick rotate emits onEdit through the gate, Crop and Edit open their screens`() {
        val host = ViewerHost(testItems(2), capabilities = Capabilities(rotate = true, crop = true, edit = true))
        show(host)
        press("Rotate left")
        rule.waitUntil(10_000) { host.events.isNotEmpty() }
        assertEquals(listOf("edit:a:Rotate"), host.events)
        press("Crop")
        rule.onNodeWithTag(app.icenux.wpview.edit.QUICK_CROP_TAG).assertExists()
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        press("Edit")
        rule.onNodeWithTag(app.icenux.wpview.edit.EDITOR_TAG).assertExists()
        assertEquals(listOf("edit:a:Rotate"), host.events)
    }

    @Test
    fun `strings override a text and locale cs gives Czech texts`() {
        val host = ViewerHost(
            testItems(2),
            capabilities = Capabilities(delete = true, info = true),
            strings = mapOf("viewer.action.delete" to "Throw away"),
        )
        show(host)
        assertEquals(listOf("Info", "Throw away"), barLabels())
        host.locale = Locale.forLanguageTag("cs")
        host.strings = emptyMap()
        rule.waitForIdle()
        assertEquals(listOf("Informace", "Smazat"), barLabels())
    }

    @Test
    fun `the bottom bar hides with the chrome`() {
        show(ViewerHost(testItems(2), capabilities = Capabilities(info = true)))
        rule.onNodeWithTag(STAGE_TAG).performTouchInput { click(center) }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithTag(BOTTOM_BAR_TAG).assertDoesNotExist()
    }
}
