package app.icenux.wpview

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.FaceBox
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.contract.TagOption
import app.icenux.wpview.edit.EDITOR_IMAGE_TAG
import app.icenux.wpview.testing.AllActions
import app.icenux.wpview.testing.TestImages
import app.icenux.wpview.testing.ViewerHost
import app.icenux.wpview.testing.testItems
import app.icenux.wpview.testing.testVideo
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Every control a person can use — bars, panels, video, editor — is announced by TalkBack with a
 * name and a role, and is at least 48 dp each way (R-15: a full bottom bar narrows its buttons to
 * no less than 32 dp wide; the height stays 48 dp).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class AccessibilityTest {
    // The v2 rule: with the older one, an effect that loads a photo on Dispatchers.IO goes on, and
    // lays out, on that worker thread while the test reads the tree on the main one.
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val face = FaceBox(id = "f1", x = 0.4f, y = 0.4f, w = 0.2f, h = 0.2f, name = "User")

    private val tags = listOf(TagOption("forest", "Forest"), TagOption("family", "Family"))

    private fun show(host: ViewerHost, quadrants: Boolean = false) {
        val images = TestImages(rule.activity, quadrants = quadrants)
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

    private fun SemanticsNode.name(): String =
        (config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text })
            .joinToString(" ").trim()

    /**
     * Problems of the controls shown now, as `screen: name — problem`. A control is a node that
     * can be clicked or set (sliders); [minWidth] is lower only where a rule of the spec allows it.
     */
    private fun audit(screen: String, minWidth: (SemanticsNode) -> Float = { 48f }): List<String> {
        val density = rule.density.density
        val controls = rule.onAllNodes(hasClickAction()).fetchSemanticsNodes() +
            rule.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress)).fetchSemanticsNodes()
        return controls.distinctBy { it.id }.flatMap { node ->
            val name = node.name()
            val width = node.size.width / density
            val height = node.size.height / density
            val role = node.config.getOrNull(SemanticsProperties.Role)
            val slider = node.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) != null
            buildList {
                if (name.isEmpty()) add("no name")
                if (role == null && !slider) add("no role")
                if (height < 48f - 0.5f) add("height ${"%.1f".format(height)} dp")
                if (width < minWidth(node) - 0.5f) add("width ${"%.1f".format(width)} dp")
                if (role == Role.Switch || role == Role.Checkbox) {
                    if (node.config.getOrNull(SemanticsProperties.ToggleableState) == null) add("toggle without state")
                }
            }.map { "$screen: '${name.ifEmpty { "#${node.id}" }}' — $it" }
        }
    }

    /** The audit looks at a screen that really shows [name] as a control. */
    private fun shows(name: String) =
        assertTrue(rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().any { it.name() == name }, "no control '$name'")

    private fun assertClean(findings: List<String>) {
        if (findings.isNotEmpty()) fail(findings.joinToString("\n", prefix = "\n"))
    }

    @Test
    fun `the bars, the panels and the photobar are named, have roles and big targets`() {
        val host = ViewerHost(
            testItems(3),
            capabilities = AllActions.copy(present = true),
            itemState = mapOf("a" to ItemState(tags = listOf("forest"), faces = listOf(face))),
            availableTags = tags,
            showFaces = true,
            facesControlled = true,
        )
        show(host)
        val barButtons = listOf(
            "Rating", "Add to favorites", "Color label", "Tags", "Rotate left", "Rotate right", "Crop", "Edit",
            "Info", "Share", "Delete",
        )
        // R-15: the full bar on a phone narrows its buttons, never below 32 dp, never lower than 48 dp.
        val narrowBar: (SemanticsNode) -> Float = { if (it.name() in barButtons) 32f else 48f }
        val findings = mutableListOf<String>()
        findings += audit("viewer", narrowBar)
        press("Rating")
        shows("3 of 5")
        findings += audit("rating", narrowBar)
        press("Rating")
        press("Color label")
        shows("Red")
        findings += audit("color label", narrowBar)
        press("Color label")
        press("Tags")
        shows("Family")
        findings += audit("tags", narrowBar)
        press("Tags")
        press("Photo bar")
        shows("Item 2")
        findings += audit("photobar", narrowBar)
        assertClean(findings)
    }

    @Test
    @Config(qualifiers = "w900dp-h600dp")
    fun `on a wide screen every button of the full bar is 48 dp wide`() {
        show(ViewerHost(testItems(3), capabilities = AllActions.copy(present = true)))
        assertClean(audit("wide viewer"))
    }

    @Test
    fun `the settings panel is named, has roles and big targets`() {
        show(ViewerHost(testItems(2), settingsOpen = true))
        assertClean(audit("settings"))
    }

    @Test
    fun `the video controls are named, have roles and big targets`() {
        val host = ViewerHost(
            listOf(testVideo("v")),
            capabilities = Capabilities(videoFrame = true),
            withPictureInPicture = true,
        )
        show(host)
        val findings = mutableListOf<String>()
        findings += audit("video")
        press("Playback speed 1×")
        shows("1.5×")
        findings += audit("speed")
        assertClean(findings)
    }

    @Test
    fun `the editor and the quick crop are named, have roles and big targets`() {
        val host = ViewerHost(testItems(1), capabilities = Capabilities(rotate = true, crop = true, edit = true))
        show(host, quadrants = true)
        val findings = mutableListOf<String>()
        press("Crop")
        rule.waitUntil(10_000) { rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().any { it.name() == "Cancel" } }
        findings += audit("quick crop")
        click("Cancel")
        findings += auditEditor("editor")
        click("Rotate")
        press("Close the editor")
        findings += audit("discard dialog")
        assertTrue(rule.onAllNodes(hasText("Discard")).fetchSemanticsNodes().isNotEmpty())
        assertClean(findings)
    }

    @Test
    @Config(qualifiers = "w900dp-h600dp")
    fun `the editor's side panel on a wide screen is named, has roles and big targets`() {
        show(ViewerHost(testItems(1), capabilities = Capabilities(edit = true)), quadrants = true)
        assertClean(auditEditor("wide editor"))
    }

    @Test
    @Config(qualifiers = "cs-w900dp-h600dp")
    fun `the editor's side panel keeps big targets and whole words with the font at 200 percent`() {
        show(ViewerHost(testItems(1), capabilities = Capabilities(edit = true), fontScale = 2f), quadrants = true)
        fun lines(text: String): Int {
            val results = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            return results.single().lineCount
        }
        val findings = auditEditor("large font", edit = "Upravit", save = "Uložit", tabs = listOf("Filtry", "Úpravy", "Kreslení", "Ořez"))
        assertClean(findings)
        for (text in listOf("Otočit", "Zrcadlit", "Obnovit vše")) assertEquals(1, lines(text), text)
        click("Kreslení")
        for (text in listOf("Tenká", "Střední", "Silná", "Guma")) assertEquals(1, lines(text), text)
    }

    /** Opens the editor and audits each of its [tabs]; stays on the last one. */
    private fun auditEditor(
        screen: String,
        edit: String = "Edit",
        save: String = "Save",
        tabs: List<String> = listOf("Filters", "Adjust", "Draw", "Crop"),
    ): List<String> {
        press(edit)
        rule.waitUntil(10_000) { rule.onAllNodes(hasTestTag(EDITOR_IMAGE_TAG)).fetchSemanticsNodes().isNotEmpty() }
        return tabs.flatMap { tab ->
            rule.onNode(hasText(tab) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
            rule.waitForIdle()
            shows(save)
            audit("$screen $tab")
        }
    }
}
