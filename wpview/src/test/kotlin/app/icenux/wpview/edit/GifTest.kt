package app.icenux.wpview.edit

import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Port of the web viewer's `tests/edit/gif.test.ts` and `gifEdit.test.ts` (S-43). The reference
 * frames of `anim.gif` were made by an independent decoder (Pillow).
 */
class GifTest {
    private class Expected(val width: Int, val height: Int, val loop: Int?, val frames: List<Pair<Int, IntArray>>)

    private val gifBytes: ByteArray = resource("anim.gif")

    private val expected: Expected = run {
        val json = String(resource("anim.expected.json"))
        fun number(name: String) = Regex("\"$name\":\\s*(null|\\d+)").find(json)!!.groupValues[1].toIntOrNull()
        val frames = Regex("\"delayCs\":\\s*(\\d+),\\s*\"rgba\":\\s*\\[([^]]*)]").findAll(json).map { match ->
            val rgba = match.groupValues[2].split(',').map { it.trim().toInt() }
            // RGBA bytes to ARGB pixels.
            match.groupValues[1].toInt() to IntArray(rgba.size / 4) { i ->
                (rgba[i * 4 + 3] shl 24) or (rgba[i * 4] shl 16) or (rgba[i * 4 + 1] shl 8) or rgba[i * 4 + 2]
            }
        }.toList()
        Expected(number("width")!!, number("height")!!, number("loop"), frames)
    }

    private fun resource(name: String): ByteArray =
        checkNotNull(javaClass.classLoader!!.getResourceAsStream("edit/$name")).use { it.readBytes() }

    /** Transparent pixels compare by alpha only, the others by RGB. */
    private fun assertSamePixels(wanted: IntArray, actual: IntArray, label: String) {
        assertEquals(wanted.size, actual.size, "$label length")
        for (i in wanted.indices) {
            val wantedOpaque = (wanted[i] ushr 24) >= 128
            assertEquals(wantedOpaque, (actual[i] ushr 24) >= 128, "$label alpha @$i")
            if (wantedOpaque) assertEquals(wanted[i] and 0xffffff, actual[i] and 0xffffff, "$label rgb @$i")
        }
    }

    /** Reference turn over ARGB, independent of Gif.kt. */
    private fun rotateRef(argb: IntArray, w: Int, h: Int, deg: Int): IntArray {
        val nw = if (deg == 180) w else h
        val out = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val (nx, ny) = when (deg) {
                    90 -> (h - 1 - y) to x
                    270 -> y to (w - 1 - x)
                    else -> (w - 1 - x) to (h - 1 - y)
                }
                out[ny * nw + nx] = argb[y * w + x]
            }
        }
        return out
    }

    private fun cropRef(argb: IntArray, w: Int, x0: Int, y0: Int, cw: Int, ch: Int): IntArray =
        IntArray(cw * ch) { i -> argb[(y0 + i / cw) * w + x0 + i % cw] }

    @Test
    fun `S-43 a GIF is recognised by its magic bytes`() {
        assertTrue(isGifBytes(gifBytes))
        assertFalse(isGifBytes(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0xe0.toByte(), 0, 0)))
        assertFalse(isGifBytes(byteArrayOf(0x47, 0x49)))
    }

    @Test
    fun `the decoder matches the frames, delays and loop of an independent decoder`() {
        val gif = readGifFrames(gifBytes)
        assertEquals(expected.width, gif.width)
        assertEquals(expected.height, gif.height)
        assertEquals(expected.loop, gif.loop)
        assertEquals(expected.frames.size, gif.frames.size)
        gif.frames.forEachIndexed { i, frame ->
            assertEquals(expected.frames[i].first, frame.delay, "frame $i delay")
            assertSamePixels(expected.frames[i].second, frame.argb, "frame $i")
        }
        assertFailsWith<GifException> { readGifFrames(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)) }
    }

    @Test
    fun `S-43 turning keeps every frame, the delays and the loop`() {
        for (deg in listOf(90, 180, 270)) {
            val out = readGifFrames(transformGif(gifBytes, GifOp.Rotate(deg)))
            val swap = deg != 180
            assertEquals(if (swap) expected.height else expected.width, out.width)
            assertEquals(if (swap) expected.width else expected.height, out.height)
            assertEquals(expected.loop, out.loop)
            assertEquals(expected.frames.size, out.frames.size)
            out.frames.forEachIndexed { i, frame ->
                assertEquals(expected.frames[i].first, frame.delay)
                assertSamePixels(rotateRef(expected.frames[i].second, expected.width, expected.height, deg), frame.argb, "$deg° frame $i")
            }
        }
    }

    @Test
    fun `four quarter turns give the original animation back`() {
        var bytes = gifBytes
        repeat(4) { bytes = transformGif(bytes, GifOp.Rotate(90)) }
        readGifFrames(bytes).frames.forEachIndexed { i, frame -> assertSamePixels(expected.frames[i].second, frame.argb, "frame $i") }
    }

    @Test
    fun `S-43 cropping crops every frame and a rect sticking out is clamped`() {
        val out = readGifFrames(transformGif(gifBytes, GifOp.Crop(2, 1, 7, 5)))
        assertEquals(7 to 5, out.width to out.height)
        assertEquals(expected.frames.size, out.frames.size)
        out.frames.forEachIndexed { i, frame ->
            assertEquals(expected.frames[i].first, frame.delay)
            assertSamePixels(cropRef(expected.frames[i].second, expected.width, 2, 1, 7, 5), frame.argb, "frame $i")
        }
        val clamped = readGifFrames(transformGif(gifBytes, GifOp.Crop(8, 6, 50, 50)))
        assertEquals(4 to 2, clamped.width to clamped.height)
    }

    @Test
    fun `an animation without a loop extension keeps playing once`() {
        val marker = "NETSCAPE2.0".toByteArray()
        val at = (0..gifBytes.size - marker.size).last { i -> marker.indices.all { gifBytes[i + it] == marker[it] } }
        assertTrue(at > 2)
        val stripped = gifBytes.copyOfRange(0, at - 3) + gifBytes.copyOfRange(at - 3 + 19, gifBytes.size)
        assertNull(readGifFrames(stripped).loop)
        assertNull(readGifFrames(transformGif(stripped, GifOp.Rotate(90))).loop)
    }

    @Test
    fun `frames with more than 256 colors are quantized instead of failing`() {
        val w = 32
        val h = 16
        // 256 distinct colors; another offset gives an almost disjoint set.
        fun palette(offset: Int) = (0 until 256).flatMap { k -> listOf(k, (k * 7 + offset) and 255, (k * 13 + offset * 3) and 255) }
        fun frame(left: Int, fw: Int, pal: List<Int>, delay: Int) = rawFrame(left, 0, fw, h, pal, List(fw * h) { it % 256 }, delay)
        val bytes = ("GIF89a".toByteArray().map { it.toInt() } + listOf(w, 0, h, 0, 0, 0, 0) +
            frame(0, w, palette(0), 5) + frame(w / 2, w / 2, palette(101), 5) + listOf(0x3b)).map { it.toByte() }.toByteArray()
        val before = readGifFrames(bytes)
        assertTrue(before.frames[1].argb.map { it and 0xffffff }.toSet().size > 256)

        val out = readGifFrames(transformGif(bytes, GifOp.Rotate(90)))
        assertEquals(h to w, out.width to out.height)
        assertEquals(2, out.frames.size)
        // Quantizing loses colors, but the image stays close to the original.
        val ref = rotateRef(before.frames[1].argb, w, h, 90)
        val got = out.frames[1].argb
        var error = 0L
        for (i in ref.indices) for (shift in listOf(16, 8, 0)) error += abs(((got[i] shr shift) and 255) - ((ref[i] shr shift) and 255))
        assertTrue(error.toDouble() / ref.size / 3 < 24, "mean error ${error.toDouble() / ref.size / 3}")
    }

    @Test
    fun `huge or broken sizes are refused instead of allocating gigabytes`() {
        fun header(w: Int, h: Int) = ("GIF89a".toByteArray().map { it.toInt() } + listOf(w and 255, w shr 8, h and 255, h shr 8, 0, 0, 0, 0x3b))
            .map { it.toByte() }.toByteArray()
        assertTrue(assertFailsWith<GifException> { transformGif(header(65535, 65535), GifOp.Rotate(90)) }.message!!.contains("too large"))
        assertTrue(assertFailsWith<GifException> { readGifFrames(header(65535, 65535)) }.message!!.contains("too large"))
        val start = "GIF89a".toByteArray().map { it.toInt() } + listOf(2, 0, 2, 0, 0x80, 0, 0, 0, 0, 0, 255, 255, 255)
        val oversized = (start + listOf(0x2c, 0, 0, 0, 0, 255, 255, 255, 255, 0, 2, 0, 0x3b)).map { it.toByte() }.toByteArray()
        assertTrue(assertFailsWith<GifException> { readGifFrames(oversized) }.message!!.contains("too large"))
        val larger = (start + listOf(0x2c, 0, 0, 0, 0, 3, 0, 3, 0, 0, 2, 0, 0x3b)).map { it.toByte() }.toByteArray()
        assertTrue(assertFailsWith<GifException> { readGifFrames(larger) }.message!!.contains("larger than the canvas"))
    }

    /**
     * An independent minimal GIF frame writer: LZW of literal codes only (clear every 200 pixels),
     * so it shares no logic with the encoder.
     */
    private fun rawFrame(left: Int, top: Int, w: Int, h: Int, palette: List<Int>, indices: List<Int>, delay: Int): List<Int> {
        val codes = mutableListOf<Int>()
        indices.forEachIndexed { i, v ->
            if (i % 200 == 0) codes += 256
            codes += v
        }
        codes += 257
        val bytes = mutableListOf<Int>()
        var acc = 0
        var nbits = 0
        for (c in codes) {
            acc = acc or (c shl nbits)
            nbits += 9
            while (nbits >= 8) {
                bytes += acc and 255
                acc = acc ushr 8
                nbits -= 8
            }
        }
        if (nbits > 0) bytes += acc and 255
        val blocks = bytes.chunked(255).flatMap { listOf(it.size) + it }
        return listOf(0x21, 0xf9, 4, 0, delay and 255, delay shr 8, 0, 0) +
            listOf(0x2c, left and 255, left shr 8, top and 255, top shr 8, w and 255, w shr 8, h and 255, h shr 8, 0x87) +
            palette + listOf(8) + blocks + listOf(0)
    }
}
