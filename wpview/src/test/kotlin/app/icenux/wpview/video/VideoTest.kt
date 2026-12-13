package app.icenux.wpview.video

import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.test.platform.app.InstrumentationRegistry
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.testing.FakeVideoPlayer
import app.icenux.wpview.testing.TestImages
import app.icenux.wpview.testing.ViewerHost
import app.icenux.wpview.testing.testItems
import app.icenux.wpview.testing.testVideo
import app.icenux.wpview.view.STAGE_TAG
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The video page and its controls (`ux.md`, Video) over a fake player: Robolectric cannot decode
 * video, so the tests check what the viewer asks of the player and what it shows.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class VideoTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val activity get() = rule.activity

    private fun dp(value: Float): Float = value * rule.density.density

    private fun show(host: ViewerHost, open: () -> Boolean = { true }) {
        val images = TestImages(activity)
        rule.setContent { if (open()) host.Content(images.loader) }
        rule.waitForIdle()
    }

    private fun player(host: ViewerHost): FakeVideoPlayer = host.players.last

    private fun video() = rule.onNodeWithTag(VIDEO_TAG)

    private fun press(label: String) {
        rule.onNodeWithContentDescription(label).performClick()
        rule.waitForIdle()
    }

    /** Drags one finger from [start] (fraction of the page) by [dy] dp down and lifts it. */
    private fun dragVertically(startX: Float, dy: Float) {
        video().performTouchInput {
            down(Offset(width * startX, height * 0.3f))
            repeat(10) { moveBy(Offset(0f, dp(dy) / 10)) }
            up()
        }
        rule.waitForIdle()
    }

    private fun settle() {
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
    }

    @Test
    fun `S-17 double tap on the left or right half seeks by the step, no zoom`() {
        val host = ViewerHost(listOf(testVideo("v")), settings = Settings(seekStepSeconds = 15))
        show(host)
        val player = player(host)
        player.positionMs = 30_000
        video().performTouchInput { doubleClick(Offset(width * 0.75f, height * 0.3f)) }
        settle()
        assertEquals("seek:45000", player.calls.last())
        video().performTouchInput { doubleClick(Offset(width * 0.25f, height * 0.3f)) }
        settle()
        assertEquals("seek:30000", player.calls.last())
        // The buttons use the same step.
        press("Forward 15 seconds")
        assertEquals("seek:45000", player.calls.last())
    }

    @Test
    fun `S-17 without doubleTapSeek a double tap does not seek`() {
        val host = ViewerHost(listOf(testVideo("v")), settings = Settings(doubleTapSeek = false))
        show(host)
        video().performTouchInput { doubleClick(Offset(centerX, height * 0.3f)) }
        settle()
        assertTrue(player(host).calls.none { it.startsWith("seek") }, "${player(host).calls}")
    }

    @Test
    fun `S-18 vertical drag changes brightness on the left and volume on the right, and does not close`() {
        val audio = activity.getSystemService(AudioManager::class.java)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, max, 0)
        val host = ViewerHost(listOf(testVideo("v")))
        show(host)

        dragVertically(startX = 0.25f, dy = 200f)
        val brightness = activity.window.attributes.screenBrightness
        assertTrue(brightness in MIN_BRIGHTNESS_FOR_TEST..0.99f, "brightness $brightness")

        dragVertically(startX = 0.75f, dy = 200f)
        assertTrue(audio.getStreamVolume(AudioManager.STREAM_MUSIC) < max, "volume went down")
        assertEquals(0, host.closes, "dragging down on a video with the gestures on does not close")
    }

    @Test
    fun `S-18 the label shows what is being changed while dragging`() {
        val host = ViewerHost(listOf(testVideo("v")))
        show(host)
        video().performTouchInput {
            down(Offset(width * 0.25f, height * 0.3f))
            repeat(5) { moveBy(Offset(0f, -dp(40f) / 5)) }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Brightness", substring = true).assertExists()
        video().performTouchInput { up() }
        rule.waitForIdle()
        rule.onNodeWithText("Brightness", substring = true).assertDoesNotExist()
    }

    @Test
    fun `S-18 with the gestures off a swipe down closes like on a photo`() {
        val host = ViewerHost(listOf(testVideo("v")), settings = Settings(brightnessGesture = false, volumeGesture = false))
        show(host)
        dragVertically(startX = 0.25f, dy = 200f)
        assertEquals(1, host.closes)
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, activity.window.attributes.screenBrightness)
    }

    @Test
    fun `S-18 a half whose gesture is off closes, the other one adjusts`() {
        val host = ViewerHost(listOf(testVideo("v")), settings = Settings(brightnessGesture = false))
        show(host)
        dragVertically(startX = 0.75f, dy = 200f)
        assertEquals(0, host.closes)
        dragVertically(startX = 0.25f, dy = 200f)
        assertEquals(1, host.closes)
    }

    @Test
    fun `S-53 with autoplayVideo the video starts on open and stops when another item comes`() {
        val host = ViewerHost(listOf(testVideo("v"), testItems(1).single()), settings = Settings(autoplayVideo = true))
        show(host)
        val player = player(host)
        assertEquals("load:v", player.calls.first())
        assertTrue("play" in player.calls, "${player.calls}")
        rule.onNodeWithContentDescription("Pause").assertExists()
        host.index = 1
        rule.waitForIdle()
        assertEquals("pause", player.calls.last())
    }

    @Test
    fun `S-53 without autoplayVideo the video waits with its poster`() {
        val images = TestImages(activity)
        val host = ViewerHost(listOf(testVideo("v")))
        rule.setContent { host.Content(images.loader) }
        rule.waitForIdle()
        assertTrue("play" !in player(host).calls, "${player(host).calls}")
        assertTrue("test://poster/v" in images.requested)
        rule.onNodeWithContentDescription("v.mp4").assertExists()
        press("Play")
        assertEquals("play", player(host).calls.last())
        rule.onNodeWithContentDescription("Pause").assertExists()
    }

    @Test
    fun `play after the end starts over`() {
        val host = ViewerHost(listOf(testVideo("v")))
        show(host)
        player(host).status.ended = true
        press("Play")
        assertEquals(listOf("seek:0", "play"), player(host).calls.takeLast(2))
    }

    @Test
    fun `S-54 speed and repeat go back to 1x and off for the next video`() {
        val host = ViewerHost(listOf(testVideo("v"), testVideo("w")))
        show(host)
        val player = player(host)
        press("Playback speed 1×")
        rule.onNodeWithText("2×").performClick()
        rule.waitForIdle()
        press("Repeat the video")
        assertEquals(listOf("speed:2.0", "repeat:true"), player.calls.takeLast(2))
        rule.onNodeWithContentDescription("Playback speed 2×").assertExists()
        rule.onNodeWithContentDescription("Repeat the video").assertIsSelected()

        host.index = 1
        rule.waitForIdle()
        assertSame(player, player(host), "one player for the whole viewer")
        assertEquals(listOf("load:w", "speed:1.0", "repeat:false"), player.calls.takeLast(3))
        rule.onNodeWithContentDescription("Playback speed 1×").assertExists()
        rule.onNodeWithContentDescription("Repeat the video").assertIsNotSelected()
    }

    @Test
    fun `S-57 dragging along the seek bar seeks and never navigates`() {
        val host = ViewerHost(listOf(testVideo("v"), testVideo("w")))
        show(host)
        rule.onNodeWithTag(SEEK_BAR_TAG).performTouchInput {
            down(Offset(width * 0.9f, centerY))
            repeat(10) { moveBy(Offset(-width * 0.04f, 0f)) }
            up()
        }
        rule.waitForIdle()
        settle()
        assertEquals(emptyList(), host.indexChanges)
        val seek = player(host).calls.last()
        assertTrue(seek.startsWith("seek:"), seek)
        // Lifted at 50 % of a 60 s video.
        assertTrue(seek.removePrefix("seek:").toLong() in 28_000L..32_000L, seek)
    }

    @Test
    fun `S-57 a swipe on the video itself still navigates`() {
        val host = ViewerHost(listOf(testVideo("v"), testVideo("w")))
        show(host)
        rule.onNodeWithTag(STAGE_TAG).performTouchInput {
            down(Offset(centerX, height * 0.3f))
            repeat(10) { moveBy(Offset(-dp(90f) / 10, 0f)) }
            up()
        }
        rule.waitForIdle()
        settle()
        assertEquals(listOf(1), host.indexChanges)
    }

    @Test
    fun `S-58 long press opens the context menu, pinch does nothing`() {
        val host = ViewerHost(listOf(testVideo("v"), testVideo("w")))
        show(host)
        video().performTouchInput { longClick(Offset(centerX, height * 0.3f)) }
        rule.waitForIdle()
        assertEquals(listOf("v"), host.contextMenus.map { it.first })

        video().performTouchInput {
            val at = Offset(centerX, height * 0.3f)
            pinch(
                start0 = at - Offset(dp(20f), 0f),
                end0 = at - Offset(dp(120f), 0f),
                start1 = at + Offset(dp(20f), 0f),
                end1 = at + Offset(dp(120f), 0f),
            )
        }
        settle()
        assertEquals(emptyList(), host.indexChanges)
        assertEquals(0, host.closes)
        assertTrue(player(host).calls.none { it.startsWith("seek") }, "${player(host).calls}")
    }

    @Test
    fun `tap hides the controls together with the chrome`() {
        val host = ViewerHost(listOf(testVideo("v")))
        show(host)
        rule.onNodeWithTag(VIDEO_OPTIONS_TAG).assertExists()
        video().performTouchInput { click(Offset(centerX, height * 0.3f)) }
        settle()
        rule.onNodeWithTag(VIDEO_OPTIONS_TAG).assertDoesNotExist()
        rule.onNodeWithContentDescription("Play").assertDoesNotExist()
        rule.onNodeWithContentDescription("Close").assertDoesNotExist()
    }

    @Test
    fun `the options row is in the order of the spec`() {
        shadowOf(activity.packageManager).setSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE, true)
        val host = ViewerHost(
            listOf(testVideo("v")),
            capabilities = Capabilities(videoFrame = true),
            withPictureInPicture = true,
        )
        show(host)
        val labels = rule.onNodeWithTag(VIDEO_OPTIONS_TAG).onChildren().fetchSemanticsNodes().map {
            it.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.joinToString()
        }
        assertEquals(
            listOf(
                "Playback speed 1×",
                "Repeat the video",
                "Save this frame",
                "Rotate the picture",
                "Lock the screen orientation",
                "Play in a small window",
            ),
            labels,
        )
    }

    @Test
    fun `texts of the video follow the locale`() {
        val host = ViewerHost(listOf(testVideo("v")), locale = java.util.Locale.forLanguageTag("cs"))
        show(host)
        press("Rychlost přehrávání 1×")
        rule.onNodeWithText("1,5×").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Rychlost přehrávání 1,5×").assertExists()
        rule.onNodeWithContentDescription("Zpět o 10 s").assertExists()
    }

    @Test
    fun `onVideoFrame only with the capability videoFrame`() {
        val host = ViewerHost(listOf(testVideo("v")))
        show(host)
        rule.onNodeWithContentDescription("Save this frame").assertDoesNotExist()
        host.capabilities = Capabilities(videoFrame = true)
        rule.waitForIdle()
        player(host).positionMs = 65_400
        press("Save this frame")
        rule.waitUntil(5_000) { host.events.isNotEmpty() }
        assertEquals(listOf("frame:v:65400:image/jpeg"), host.events)
        assertEquals("v_00-01-05.jpg", host.frames.single().name)
        assertTrue(host.frames.single().length() > 0)
    }

    @Test
    fun `a frame of a video with a hostile file name is saved inside the frame directory`() {
        val hostile = testVideo("v").copy(filename = "../../evil.mp4")
        val host = ViewerHost(listOf(hostile), capabilities = Capabilities(videoFrame = true))
        show(host)
        press("Save this frame")
        rule.waitUntil(5_000) { host.frames.isNotEmpty() }
        val file = host.frames.single()
        assertEquals("evil_00-00-00.jpg", file.name)
        assertEquals(java.io.File(activity.cacheDir, "wpview-frames").canonicalFile, file.canonicalFile.parentFile)
    }

    @Test
    fun `the picture-in-picture button asks the host, leaving the app asks it with auto`() {
        shadowOf(activity.packageManager).setSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE, true)
        val host = ViewerHost(listOf(testVideo("v")), withPictureInPicture = true)
        show(host)
        press("Play in a small window")
        assertEquals(listOf("pip:false"), host.events)

        // Leaving the app while paused does not ask; while playing it does.
        leaveApp()
        assertEquals(listOf("pip:false"), host.events)
        press("Play")
        leaveApp()
        assertEquals(listOf("pip:false", "pip:true"), host.events)
    }

    @Test
    fun `without autoPictureInPicture leaving the app does not ask`() {
        shadowOf(activity.packageManager).setSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE, true)
        val host = ViewerHost(listOf(testVideo("v")), withPictureInPicture = true, settings = Settings(autoPictureInPicture = false, autoplayVideo = true))
        show(host)
        leaveApp()
        assertEquals(emptyList(), host.events)
    }

    @Test
    fun `without onPictureInPictureRequest there is no picture-in-picture button`() {
        shadowOf(activity.packageManager).setSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE, true)
        show(ViewerHost(listOf(testVideo("v"))))
        rule.onNodeWithContentDescription("Play in a small window").assertDoesNotExist()
    }

    private fun leaveApp() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            InstrumentationRegistry.getInstrumentation().callActivityOnUserLeaving(activity)
        }
        rule.waitForIdle()
    }

    @Test
    fun `a video that cannot be played shows the error, the chrome stays`() {
        val host = ViewerHost(listOf(testVideo("v")))
        show(host)
        player(host).status.failed = true
        rule.waitForIdle()
        rule.onNodeWithText("This video cannot be played.").assertExists()
        rule.onNodeWithContentDescription("Close").assertExists()
        rule.onNodeWithTag(VIDEO_OPTIONS_TAG).assertDoesNotExist()
    }

    @Test
    fun `mediaSourceFactory goes to the player when the host gives one`() {
        val factory = DefaultMediaSourceFactory(activity)
        val host = ViewerHost(listOf(testVideo("v")), mediaSourceFactory = factory)
        show(host)
        assertSame(factory, host.players.sourceFactories.single())
    }

    @Test
    fun `the Media3 player loads through the host's media source factory`() {
        val made = mutableListOf<MediaItem>()
        val default = DefaultMediaSourceFactory(activity)
        val recording = object : MediaSource.Factory by default {
            override fun createMediaSource(mediaItem: MediaItem): MediaSource {
                made += mediaItem
                return default.createMediaSource(mediaItem)
            }
        }
        val player = Media3VideoPlayer(activity, recording)
        try {
            player.load("v", "test://video/v")
            assertEquals(listOf("v"), made.map { it.mediaId })
            assertEquals("v", player.status.loadedId)
        } finally {
            player.release()
        }
    }

    @Test
    fun `Review Focus 3 the place, playing, speed and lock of a video survive recreation`() {
        val images = TestImages(activity)
        val host = ViewerHost(listOf(testVideo("v")))
        val restoration = StateRestorationTester(rule)
        restoration.setContent { host.Content(images.loader) }
        rule.waitForIdle()
        press("Play")
        press("Playback speed 1×")
        rule.onNodeWithText("1.5×").performClick()
        rule.waitForIdle()
        press("Rotate the picture")
        val first = player(host)
        first.positionMs = 42_000

        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()

        val second = player(host)
        assertNotEquals(first, second, "a new player after recreation")
        assertEquals("release", first.calls.last())
        assertEquals(listOf("load:v", "seek:42000", "speed:1.5", "repeat:false", "play"), second.calls)
        rule.onNodeWithContentDescription("Pause").assertExists()
        rule.onNodeWithContentDescription("Playback speed 1.5×").assertExists()
    }

    @Test
    fun `Review Focus 5 brightness and orientation lock are undone when the viewer closes`() {
        activity.window.attributes = activity.window.attributes.apply { screenBrightness = 0.8f }
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        var open by mutableStateOf(true)
        val host = ViewerHost(listOf(testVideo("v")))
        show(host) { open }

        dragVertically(startX = 0.25f, dy = 200f)
        assertTrue(activity.window.attributes.screenBrightness < 0.8f)
        press("Lock the screen orientation")
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LOCKED, activity.requestedOrientation)
        rule.onNodeWithContentDescription("Lock the screen orientation").assertIsSelected()

        press("Close")
        assertEquals(1, host.closes)
        open = false
        rule.waitForIdle()
        assertEquals(0.8f, activity.window.attributes.screenBrightness)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, activity.requestedOrientation)
        assertEquals("release", player(host).calls.last())
    }

    @Test
    fun `Review Focus 5 brightness and lock belong to the video they were made on`() {
        val host = ViewerHost(listOf(testVideo("v"), testVideo("w")))
        show(host)
        dragVertically(startX = 0.25f, dy = 200f)
        press("Lock the screen orientation")
        host.index = 1
        rule.waitForIdle()
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, activity.window.attributes.screenBrightness)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
        rule.onNodeWithContentDescription("Lock the screen orientation").assertIsNotSelected()
        // Unlocking gives the orientation back as well.
        press("Lock the screen orientation")
        press("Lock the screen orientation")
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
    }

    @Test
    @Config(qualifiers = "+land")
    fun `on a low landscape screen the centre controls move to the top`() {
        show(ViewerHost(listOf(testVideo("v"))))
        val top = rule.onNodeWithContentDescription("Play").getBoundsInRoot().top
        assertTrue(top < 160.dp, "play at $top")
    }

    @Test
    fun `in portrait the centre controls sit in the middle`() {
        show(ViewerHost(listOf(testVideo("v"))))
        val bounds = rule.onNodeWithContentDescription("Play").getBoundsInRoot()
        assertTrue(bounds.top > 300.dp, "play at ${bounds.top}")
    }

    private companion object {
        const val MIN_BRIGHTNESS_FOR_TEST = 0.02f
    }
}
