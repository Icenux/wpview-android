package app.icenux.wpview.edit

import java.io.ByteArrayOutputStream
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.roundToInt

/*
 * Editing animated GIFs frame by frame (F-71), without dependencies; a port of the web viewer's
 * `src/edit/gif.ts`. Android's decoders give only the first frame of a GIF, so turning or
 * cropping through them would drop the animation. Here the GIF is decoded (LZW, frames composed
 * by their disposal), each frame is edited as ARGB pixels and the frames are encoded again (LZW,
 * a palette of at most 256 colors per frame). Frame count, delays, the loop (NETSCAPE2.0) and
 * transparency are kept.
 *
 * Loss: a GIF frame has at most 256 colors; composed frames with more (GIFs with local palettes)
 * are quantized (median cut). Transparency is 1 bit (alpha < 128 = transparent), as in the format.
 */

/** A frame-wise operation of the quick actions. */
internal sealed interface GifOp {
    /** Clockwise turn by 90, 180 or 270 degrees. */
    data class Rotate(val deg: Int) : GifOp

    /** Crop to a rect in pixels of the GIF. */
    data class Crop(val x: Int, val y: Int, val width: Int, val height: Int) : GifOp
}

/** The GIF cannot be edited: it is broken or over [GifLimits]. */
internal class GifException(message: String) : IllegalArgumentException(message)

/**
 * Limits against harmful or broken files: sizes and the frame count come from input that cannot
 * be trusted (a 65535 × 65535 canvas would want ~17 GB).
 */
internal object GifLimits {
    /** Largest area of the canvas and of one frame (px). 40 Mpx ≈ 160 MB ARGB. */
    const val MAX_PIXELS = 40_000_000L

    /** Most frames. */
    const val MAX_FRAMES = 3000

    /** Most pixels over all frames (work of the decoder and the encoder). */
    const val MAX_TOTAL_PIXELS = 600_000_000L
}

/** GIF87a / GIF89a by its magic bytes ("GIF8"). */
internal fun isGifBytes(bytes: ByteArray): Boolean =
    bytes.size >= 6 && bytes[0] == 0x47.toByte() && bytes[1] == 0x49.toByte() && bytes[2] == 0x46.toByte() &&
        bytes[3] == 0x38.toByte()

/** A fully composed frame: ARGB of the whole canvas and its delay in hundredths of a second. */
internal class GifFrame(val argb: IntArray, val delay: Int)

/**
 * A decoded GIF.
 *
 * @property loop Repeat count from NETSCAPE2.0 (0 = forever); `null` = no extension (plays once).
 */
internal class GifFrames(val width: Int, val height: Int, val loop: Int?, val frames: List<GifFrame>)

/** Decodes a GIF into fully composed frames — for tests and checks. */
internal fun readGifFrames(bytes: ByteArray): GifFrames {
    val decoder = GifDecoder(bytes)
    val frames = mutableListOf<GifFrame>()
    while (true) {
        val frame = decoder.next() ?: break
        frames += GifFrame(frame.argb.copyOf(), frame.delay)
    }
    return GifFrames(decoder.width, decoder.height, decoder.loop, frames)
}

/** Applies [op] to every frame of a GIF and returns a new GIF. */
internal fun transformGif(bytes: ByteArray, op: GifOp): ByteArray =
    transformGif(bytes, { w, h -> outputBox(w, h, op).let { it[2] to it[3] } }) { argb, w, h -> applyOp(argb, w, h, op) }

/**
 * Maps every frame of a GIF through [frame] and returns a new GIF. Frames are handled one after
 * another, so the whole animation is never in memory decoded.
 *
 * @param size Size of the result for a GIF of the given width and height.
 * @param frame ARGB of a composed frame (width, height of the GIF) to ARGB of the result.
 */
internal fun transformGif(
    bytes: ByteArray,
    size: (width: Int, height: Int) -> Pair<Int, Int>,
    frame: (argb: IntArray, width: Int, height: Int) -> IntArray,
): ByteArray {
    val gif = GifDecoder(bytes)
    val (outWidth, outHeight) = size(gif.width, gif.height)
    val out = ByteWriter()
    out.ascii("GIF89a")
    out.u16(outWidth)
    out.u16(outHeight)
    out.u8(0) // no global palette; every frame has a local one
    out.u8(0)
    out.u8(0)
    var count = 0
    while (true) {
        val decoded = gif.next() ?: break
        if (count >= GifLimits.MAX_FRAMES) throw GifException("GIF has too many frames to edit")
        if ((count + 1).toLong() * gif.width * gif.height > GifLimits.MAX_TOTAL_PIXELS) {
            throw GifException("GIF is too large to edit")
        }
        if (count == 0) {
            gif.loop?.let { loop ->
                out.bytes(byteArrayOf(0x21, 0xff.toByte(), 0x0b))
                out.ascii("NETSCAPE2.0")
                out.bytes(byteArrayOf(0x03, 0x01))
                out.u16(loop)
                out.u8(0)
            }
        }
        val argb = frame(decoded.argb, gif.width, gif.height)
        writeFrame(out, argb, outWidth, outHeight, decoded.delay)
        count++
    }
    if (count == 0) throw GifException("GIF has no frames")
    out.u8(0x3b)
    return out.result()
}

// ---------------------------------------------------------------------------------------------
// Reading
// ---------------------------------------------------------------------------------------------

private class ByteReader(val data: ByteArray) {
    var pos = 0

    fun u8(): Int {
        if (pos >= data.size) throw GifException("truncated GIF")
        return data[pos++].toInt() and 0xff
    }

    fun u16(): Int {
        val lo = u8()
        return lo or (u8() shl 8)
    }

    fun bytes(n: Int): ByteArray {
        if (pos + n > data.size) throw GifException("truncated GIF")
        val out = data.copyOfRange(pos, pos + n)
        pos += n
        return out
    }

    /** Joins a chain of sub-blocks (length + data, ended by zero) into one array. */
    fun subBlocks(): ByteArray {
        val out = ByteArrayOutputStream()
        while (true) {
            val n = u8()
            if (n == 0) break
            if (pos + n > data.size) throw GifException("truncated GIF")
            out.write(data, pos, n)
            pos += n
        }
        return out.toByteArray()
    }
}

private fun lzwDecode(data: ByteArray, minCodeSize: Int, pixelCount: Int): ByteArray {
    val clear = 1 shl minCodeSize
    val eoi = clear + 1
    val prefix = IntArray(4096)
    val suffix = ByteArray(4096)
    val stack = ByteArray(4097)
    val out = ByteArray(pixelCount)
    var size = minCodeSize + 1
    var next = eoi + 1
    var prev = -1
    var firstChar = 0
    var bits = 0
    var nbits = 0
    var p = 0
    var o = 0
    while (o < pixelCount) {
        while (nbits < size) {
            if (p >= data.size) return out
            bits = bits or ((data[p++].toInt() and 0xff) shl nbits)
            nbits += 8
        }
        val code = bits and ((1 shl size) - 1)
        bits = bits ushr size
        nbits -= size
        if (code == clear) {
            size = minCodeSize + 1
            next = eoi + 1
            prev = -1
            continue
        }
        if (code == eoi) break
        if (prev == -1) {
            out[o++] = code.toByte()
            prev = code
            firstChar = code
            continue
        }
        var sp = 0
        var cur = code
        if (code >= next) {
            // KwKwK: a code the decoder does not have yet — the previous string plus its first char.
            stack[sp++] = firstChar.toByte()
            cur = prev
        }
        while (cur >= clear) {
            if (sp >= stack.size - 1) throw GifException("corrupt GIF")
            stack[sp++] = suffix[cur]
            cur = prefix[cur]
        }
        stack[sp++] = cur.toByte()
        firstChar = cur
        while (sp > 0 && o < pixelCount) out[o++] = stack[--sp]
        if (next < 4096) {
            prefix[next] = prev
            suffix[next] = firstChar.toByte()
            next++
            if (next == 1 shl size && size < 12) size++
        }
        prev = code
    }
    return out
}

/** A composed frame; [argb] is valid only until the next call of [GifDecoder.next]. */
private class DecodedFrame(val argb: IntArray, val delay: Int)

private val INTERLACE_PASSES = arrayOf(intArrayOf(0, 8), intArrayOf(4, 8), intArrayOf(2, 4), intArrayOf(1, 2))

private class GifDecoder(bytes: ByteArray) {
    private val r = ByteReader(bytes)
    val width: Int
    val height: Int
    private val globalPalette: ByteArray?

    /** Repeat count from NETSCAPE2.0; known once the first frame was read. */
    var loop: Int? = null
        private set

    private lateinit var canvas: IntArray
    private var dispose = 0
    private var transparent = -1
    private var delay = 0
    private var prevDispose = 0
    private var prevRect: IntArray? = null
    private var snapshot: IntArray? = null
    private var ended = false

    init {
        if (!isGifBytes(bytes)) throw GifException("not a GIF")
        r.pos = 6
        width = r.u16()
        height = r.u16()
        val packed = r.u8()
        r.u8() // background color index — viewers ignore it
        r.u8() // pixel aspect ratio
        if (width == 0 || height == 0) throw GifException("empty GIF")
        if (width.toLong() * height > GifLimits.MAX_PIXELS) throw GifException("GIF is too large to edit")
        globalPalette = if (packed and 0x80 != 0) r.bytes(3 * (1 shl ((packed and 7) + 1))) else null
    }

    fun next(): DecodedFrame? {
        if (ended) return null
        if (!::canvas.isInitialized) canvas = IntArray(width * height)
        while (true) {
            val block = r.u8()
            if (block == 0x3b) {
                ended = true
                return null
            }
            if (block == 0x21) {
                readExtension()
                continue
            }
            if (block != 0x2c) throw GifException("corrupt GIF")
            return readImage()
        }
    }

    private fun readExtension() {
        when (r.u8()) {
            0xf9 -> {
                r.u8() // block size (4)
                val flags = r.u8()
                val frameDelay = r.u16()
                val transIndex = r.u8()
                r.u8()
                dispose = (flags shr 2) and 7
                transparent = if (flags and 1 != 0) transIndex else -1
                delay = frameDelay
            }
            0xff -> {
                val idLength = r.u8()
                val id = String(r.bytes(idLength), Charsets.ISO_8859_1)
                val data = r.subBlocks()
                if (id == "NETSCAPE2.0" && data.size >= 3 && data[0].toInt() == 1) {
                    loop = (data[1].toInt() and 0xff) or ((data[2].toInt() and 0xff) shl 8)
                }
            }
            else -> r.subBlocks()
        }
    }

    private fun readImage(): DecodedFrame {
        val left = r.u16()
        val top = r.u16()
        val w = r.u16()
        val h = r.u16()
        val flags = r.u8()
        val palette = if (flags and 0x80 != 0) r.bytes(3 * (1 shl ((flags and 7) + 1))) else globalPalette
        palette ?: throw GifException("GIF without a palette")
        // A frame larger than the canvas is non-standard and its size comes from the file; without
        // this check a small canvas with thousands of huge frames would dodge the total limit.
        if (w.toLong() * h > width.toLong() * height) {
            throw GifException("GIF frame is larger than the canvas, too large to edit")
        }
        val minCode = r.u8()
        val compressed = r.subBlocks()
        if (minCode < 2 || minCode > 8) throw GifException("corrupt GIF")
        val indices = lzwDecode(compressed, minCode, w * h)

        // The previous frame's disposal applies now, before this one is drawn.
        val previous = prevRect
        if (prevDispose == 2 && previous != null) {
            for (y in previous[1] until minOf(height, previous[1] + previous[3])) {
                val from = y * width + previous[0]
                val to = y * width + minOf(width, previous[0] + previous[2])
                if (from < to) canvas.fill(0, from, to)
            }
        } else if (prevDispose == 3) {
            snapshot?.copyInto(canvas)
        }
        snapshot = if (dispose == 3) canvas.copyOf() else null

        val rows = IntArray(h)
        if (flags and 0x40 != 0) {
            var i = 0
            for (pass in INTERLACE_PASSES) {
                var y = pass[0]
                while (y < h) {
                    rows[i++] = y
                    y += pass[1]
                }
            }
        } else {
            for (y in 0 until h) rows[y] = y
        }
        for (i in 0 until h) {
            val destY = top + rows[i]
            if (destY >= height) continue
            for (x in 0 until w) {
                val destX = left + x
                if (destX >= width) break
                val index = indices[i * w + x].toInt() and 0xff
                if (index == transparent) continue
                val at = index * 3
                val red = if (at < palette.size) palette[at].toInt() and 0xff else 0
                val green = if (at + 1 < palette.size) palette[at + 1].toInt() and 0xff else 0
                val blue = if (at + 2 < palette.size) palette[at + 2].toInt() and 0xff else 0
                canvas[destY * width + destX] = OPAQUE or (red shl 16) or (green shl 8) or blue
            }
        }
        val frame = DecodedFrame(canvas, delay)
        prevDispose = dispose
        prevRect = intArrayOf(left, top, w, h)
        dispose = 0
        transparent = -1
        delay = 0
        return frame
    }
}

// ---------------------------------------------------------------------------------------------
// Pixel edits
// ---------------------------------------------------------------------------------------------

private const val OPAQUE = 0xff shl 24

/** Output box `[x, y, width, height]` of [op] over a canvas of [width] × [height]. */
private fun outputBox(width: Int, height: Int, op: GifOp): IntArray = when (op) {
    is GifOp.Rotate -> {
        val swap = op.deg == 90 || op.deg == 270
        intArrayOf(0, 0, if (swap) height else width, if (swap) width else height)
    }
    is GifOp.Crop -> {
        val x = op.x.coerceIn(0, width - 1)
        val y = op.y.coerceIn(0, height - 1)
        intArrayOf(x, y, op.width.coerceIn(1, width - x), op.height.coerceIn(1, height - y))
    }
}

private fun applyOp(src: IntArray, width: Int, height: Int, op: GifOp): IntArray {
    val box = outputBox(width, height, op)
    val boxWidth = box[2]
    val out = IntArray(boxWidth * box[3])
    when (op) {
        is GifOp.Crop -> for (y in 0 until box[3]) {
            src.copyInto(out, y * boxWidth, (box[1] + y) * width + box[0], (box[1] + y) * width + box[0] + boxWidth)
        }
        is GifOp.Rotate -> for (y in 0 until height) {
            for (x in 0 until width) {
                // 90 = clockwise.
                val (dx, dy) = when (op.deg) {
                    90 -> (height - 1 - y) to x
                    270 -> y to (width - 1 - x)
                    else -> (width - 1 - x) to (height - 1 - y)
                }
                out[dy * boxWidth + dx] = src[y * width + x]
            }
        }
    }
    return out
}

// ---------------------------------------------------------------------------------------------
// Writing
// ---------------------------------------------------------------------------------------------

private class ByteWriter {
    private val out = ByteArrayOutputStream(4096)

    fun u8(v: Int) = out.write(v and 0xff)

    fun u16(v: Int) {
        u8(v)
        u8(v shr 8)
    }

    fun bytes(data: ByteArray) = out.write(data)

    fun ascii(s: String) = out.write(s.toByteArray(Charsets.ISO_8859_1))

    /** Data split into sub-blocks of at most 255 bytes plus a zero terminator. */
    fun subBlocks(data: ByteArray) {
        var i = 0
        while (i < data.size) {
            val n = minOf(255, data.size - i)
            u8(n)
            out.write(data, i, n)
            i += n
        }
        u8(0)
    }

    fun result(): ByteArray = out.toByteArray()
}

private fun lzwEncode(indices: ByteArray, minCodeSize: Int): ByteArray {
    val clear = 1 shl minCodeSize
    val eoi = clear + 1
    val out = ByteArrayOutputStream()
    val dict = HashMap<Int, Int>()
    var size = minCodeSize + 1
    var next = eoi + 1
    var bits = 0
    var nbits = 0

    fun emit(code: Int) {
        bits = bits or (code shl nbits)
        nbits += size
        while (nbits >= 8) {
            out.write(bits and 0xff)
            bits = bits ushr 8
            nbits -= 8
        }
    }

    // The code grows once the next free code does not fit the current width — as in the decoder,
    // which is one entry behind, hence the check after writing the code and before the new entry.
    fun emitData(code: Int) {
        emit(code)
        if (next > (1 shl size) - 1 && size < 12) size++
    }

    emit(clear)
    var cur = indices[0].toInt() and 0xff
    for (i in 1 until indices.size) {
        val k = indices[i].toInt() and 0xff
        val key = (cur shl 8) or k
        val found = dict[key]
        if (found != null) {
            cur = found
            continue
        }
        emitData(cur)
        if (next < 4096) {
            dict[key] = next++
        } else {
            emit(clear)
            dict.clear()
            next = eoi + 1
            size = minCodeSize + 1
        }
        cur = k
    }
    emitData(cur)
    emit(eoi)
    if (nbits > 0) out.write(bits and 0xff)
    return out.toByteArray()
}

/** An indexed frame: RGB triples (with the transparent slot), indices and the transparent index or -1. */
private class Quantized(val palette: IntArray, val colors: Int, val indices: ByteArray, val transparent: Int)

/** ARGB to an indexed image with at most 256 colors (exact when there are few, else median cut). */
private fun quantize(argb: IntArray): Quantized {
    val count = argb.size
    val keys = IntArray(count)
    val counts = LinkedHashMap<Int, Int>()
    var hasTransparent = false
    for (i in 0 until count) {
        val pixel = argb[i]
        if ((pixel ushr 24) < 128) {
            keys[i] = -1
            hasTransparent = true
            continue
        }
        val key = pixel and 0xffffff
        keys[i] = key
        counts[key] = (counts[key] ?: 0) + 1
    }
    val maxColors = if (hasTransparent) 255 else 256
    val colorIndex = HashMap<Int, Int>(counts.size * 2)
    val palette = IntArray(256 * 3)
    var colors = 0
    fun push(r: Int, g: Int, b: Int): Int {
        palette[colors * 3] = r
        palette[colors * 3 + 1] = g
        palette[colors * 3 + 2] = b
        return colors++
    }
    fun channel(key: Int, c: Int) = (key shr (16 - 8 * c)) and 0xff

    if (counts.size <= maxColors) {
        for (key in counts.keys) colorIndex[key] = push(key shr 16, (key shr 8) and 0xff, key and 0xff)
    } else {
        var boxes: MutableList<MutableList<IntArray>> =
            mutableListOf(counts.entries.mapTo(ArrayList()) { intArrayOf(it.key, it.value) })
        while (boxes.size < maxColors) {
            // Split the box with the widest range in some channel (and more than one color).
            var bestBox = -1
            var bestChannel = 0
            var bestRange = 0
            boxes.forEachIndexed { index, box ->
                if (box.size < 2) return@forEachIndexed
                for (c in 0..2) {
                    var lo = 255
                    var hi = 0
                    for (entry in box) {
                        val v = channel(entry[0], c)
                        if (v < lo) lo = v
                        if (v > hi) hi = v
                    }
                    if (hi - lo > bestRange) {
                        bestRange = hi - lo
                        bestBox = index
                        bestChannel = c
                    }
                }
            }
            if (bestBox == -1) break
            val box = boxes[bestBox]
            val sortChannel = bestChannel
            box.sortBy { channel(it[0], sortChannel) }
            val total = box.sumOf { it[1].toLong() }
            var acc = 0L
            var split = 1
            for (i in 0 until box.size - 1) {
                acc += box[i][1]
                split = i + 1
                if (acc * 2 >= total) break
            }
            val next = ArrayList<MutableList<IntArray>>(boxes.size + 1)
            next.addAll(boxes.subList(0, bestBox))
            next.add(ArrayList(box.subList(0, split)))
            next.add(ArrayList(box.subList(split, box.size)))
            next.addAll(boxes.subList(bestBox + 1, boxes.size))
            boxes = next
        }
        for (box in boxes) {
            var r = 0L
            var g = 0L
            var b = 0L
            var n = 0L
            for (entry in box) {
                r += channel(entry[0], 0).toLong() * entry[1]
                g += channel(entry[0], 1).toLong() * entry[1]
                b += channel(entry[0], 2).toLong() * entry[1]
                n += entry[1]
            }
            val index = push((r.toDouble() / n).roundToInt(), (g.toDouble() / n).roundToInt(), (b.toDouble() / n).roundToInt())
            for (entry in box) colorIndex[entry[0]] = index
        }
    }
    val transparent = if (hasTransparent) push(0, 0, 0) else -1
    val indices = ByteArray(count) { i -> (if (keys[i] == -1) transparent else colorIndex.getValue(keys[i])).toByte() }
    return Quantized(palette, colors, indices, transparent)
}

private fun writeFrame(out: ByteWriter, argb: IntArray, width: Int, height: Int, delay: Int) {
    val q = quantize(argb)
    val bits = maxOf(1, ceil(ln(q.colors.toDouble()) / ln(2.0) - 1e-9).toInt())
    val tableSize = 1 shl bits
    // Disposal 2: every frame is the whole canvas; the next one is drawn on a clear background
    // (otherwise the previous frame would show through transparent places).
    out.bytes(byteArrayOf(0x21, 0xf9.toByte(), 0x04, ((2 shl 2) or (if (q.transparent >= 0) 1 else 0)).toByte()))
    out.u16(delay)
    out.u8(if (q.transparent >= 0) q.transparent else 0)
    out.u8(0)

    out.u8(0x2c)
    out.u16(0)
    out.u16(0)
    out.u16(width)
    out.u16(height)
    out.u8(0x80 or (bits - 1))
    val table = ByteArray(tableSize * 3)
    for (i in 0 until q.colors * 3) table[i] = q.palette[i].toByte()
    out.bytes(table)
    val minCode = maxOf(2, bits)
    out.u8(minCode)
    out.subBlocks(lzwEncode(q.indices, minCode))
}
