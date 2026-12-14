package app.icenux.wpview.video

import org.junit.Test
import java.util.Locale
import kotlin.test.assertEquals

class PlayerMathTest {
    @Test
    fun `seeking moves by the chosen step and stays inside the video`() {
        assertEquals(25_000, seekTarget(15_000, 60_000, forward = true, stepSeconds = 10))
        assertEquals(5_000, seekTarget(15_000, 60_000, forward = false, stepSeconds = 10))
        assertEquals(45_000, seekTarget(15_000, 60_000, forward = true, stepSeconds = 30))
        assertEquals(60_000, seekTarget(55_000, 60_000, forward = true, stepSeconds = 10))
        assertEquals(0, seekTarget(4_000, 60_000, forward = false, stepSeconds = 5))
        // Until the player knows the duration, nothing limits a step forward.
        assertEquals(14_000, seekTarget(4_000, -1, forward = true, stepSeconds = 10))
    }

    @Test
    fun `the seek step is only 5, 10, 15 or 30 seconds`() {
        assertEquals(listOf(5, 10, 15, 30), listOf(5, 10, 15, 30).map(::seekStep))
        // Anything else falls back to the default of 10 s.
        assertEquals(listOf(10, 10, 10, 10), listOf(0, 7, 60, -5).map(::seekStep))
        assertEquals(20_000, seekTarget(10_000, 60_000, forward = true, stepSeconds = 7))
    }

    @Test
    fun `the picture fits the page upright and turned`() {
        // A wide video on a portrait page: full width.
        assertEquals(400f to 225f, fittedVideoSize(400f, 800f, 16f / 9f, rotated = false))
        // Turned a quarter, it takes the full height; the area before turning is wider than the page.
        assertEquals(800f to 450f, fittedVideoSize(450f, 800f, 16f / 9f, rotated = true))
        // A portrait video on a landscape page.
        assertEquals(225f to 400f, fittedVideoSize(800f, 400f, 9f / 16f, rotated = false))
        assertEquals(0f to 0f, fittedVideoSize(0f, 400f, 1f, rotated = false))
        assertEquals(0f to 0f, fittedVideoSize(400f, 400f, 0f, rotated = true))
    }

    @Test
    fun `dragging up raises the level over the page height and stops at the ends`() {
        assertEquals(0.75f, adjustLevel(0.5f, -250f, 1000f))
        assertEquals(0.25f, adjustLevel(0.5f, 250f, 1000f))
        assertEquals(1f, adjustLevel(0.5f, -900f, 1000f))
        assertEquals(0f, adjustLevel(0.5f, 900f, 1000f))
        assertEquals(0.5f, adjustLevel(0.5f, 100f, 0f))
    }

    @Test
    fun `a frame is named after the video and the place in it`() {
        assertEquals("clip_00-01-05.jpg", frameName("clip.mp4", 65_400))
        assertEquals("my.trip_01-00-00.jpg", frameName("my.trip.mov", 3_600_000))
        assertEquals("noext_00-00-00.jpg", frameName("noext", -5))
        assertEquals("frame_00-00-01.jpg", frameName(".mp4", 1_000))
    }

    @Test
    fun `a frame name from the host's file name never leaves its directory`() {
        // The name comes from the host's data (filename or the end of the URL).
        assertEquals("evil_00-00-00.jpg", frameName("../../evil.jpg", 0))
        assertEquals("c_00-00-00.jpg", frameName("a/b\\c.png", 0))
        assertEquals("frame_00-00-00.jpg", frameName("..", 0))
        assertEquals("frame_00-00-00.jpg", frameName("", 0))
        assertEquals("frame_00-00-00.jpg", frameName("/", 0))
        assertEquals("my_trip_v_ra_00-00-00.jpg", frameName("my trip:v\u00fdra.mov", 0))
        assertEquals("hidden_00-00-00.jpg", frameName("...hidden.mp4", 0))
        assertEquals(80, frameName("x".repeat(300) + ".mp4", 0).substringBeforeLast("_00-00-00.jpg").length)
    }

    @Test
    fun `a frame file is written only inside the frame directory`() {
        val dir = kotlin.io.path.createTempDirectory("frames").toFile()
        try {
            for (name in listOf("../../evil.jpg", "a/b\\c.png", "..", "", "my trip.mov")) {
                val file = frameFile(dir, frameName(name, 0))
                assertEquals(dir.canonicalFile, file?.canonicalFile?.parentFile, name)
            }
            // A name that would escape is refused even when it was not made by frameName.
            assertEquals(null, frameFile(dir, "../escape.jpg"))
            assertEquals(null, frameFile(dir, "sub/inner.jpg"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `speeds are labelled without needless decimals in the language of the texts`() {
        assertEquals(listOf("0.5×", "0.75×", "1×", "1.25×", "1.5×", "2×"), PLAYBACK_SPEEDS.map { speedLabel(it, Locale.US) })
        assertEquals(listOf("0,5×", "0,75×", "1×", "1,25×", "1,5×", "2×"), PLAYBACK_SPEEDS.map { speedLabel(it, Locale.forLanguageTag("cs")) })
    }

    @Test
    fun `times show minutes and seconds, hours only when needed`() {
        assertEquals("0:00", formatTime(0))
        assertEquals("0:42", formatTime(42_900))
        assertEquals("2:10", formatTime(130_000))
        assertEquals("1:02:03", formatTime(3_723_000))
        assertEquals("0:00", formatTime(-1))
    }
}
