package app.icenux.wpview.edit

import kotlin.math.roundToInt

/**
 * Edits a color matrix cannot express: shadows and highlights (a tone curve) and sharpness
 * (a point against its neighbours). Computed per pixel over ARGB colors. Ported from the
 * Android gallery client's editor.
 */
internal object ToneMath {
    private const val LEVELS = 256
    private const val MAX = 255
    private const val PERCENT = 100f

    /** How far the curve moves dark or light tones at most, as a share of the whole range. */
    private const val TONE_SPAN = 0.15f

    /** The weight `x·(1−x)³` peaks at 27/256; this brings the peak to one. */
    private const val PEAK = 256f / 27f

    private const val NEIGHBOURS = 4

    /** The adjustments change pixels, not just colors by a matrix. */
    fun isActive(adjustments: Adjustments): Boolean =
        adjustments.shadows != 0 || adjustments.highlights != 0 || adjustments.sharpness != 0

    /**
     * Tone curve of one channel: the index is the old level, the value the new one. Shadows move
     * mainly the dark quarter, highlights the light one; black and white stay.
     *
     * @return `null` when the curve changes nothing.
     */
    fun curve(shadows: Int, highlights: Int): IntArray? {
        if (shadows == 0 && highlights == 0) return null
        val dark = shadows / PERCENT * TONE_SPAN * PEAK
        val light = highlights / PERCENT * TONE_SPAN * PEAK
        return IntArray(LEVELS) { level ->
            val x = level / MAX.toFloat()
            val rest = 1f - x
            val moved = x + dark * x * rest * rest * rest + light * rest * x * x * x
            (moved * MAX).roundToInt().coerceIn(0, MAX)
        }
    }

    /** Applies the curve to the color channels of pixels [from] until [to]; alpha stays. */
    fun applyCurve(pixels: IntArray, from: Int, to: Int, curve: IntArray) {
        for (index in from until to) {
            val pixel = pixels[index]
            pixels[index] = (pixel and ALPHA_MASK) or
                (curve[(pixel shr RED_SHIFT) and MAX] shl RED_SHIFT) or
                (curve[(pixel shr GREEN_SHIFT) and MAX] shl GREEN_SHIFT) or
                curve[pixel and MAX]
        }
    }

    /**
     * Sharpness: each pixel moves away from the mean of its four neighbours (positive [amount]
     * sharpens) or towards it (negative softens; −1 gives exactly the mean).
     *
     * @param source Pixels by rows, [width] per row and [rows] rows; neighbours outside come from the edge.
     * @param fromRow First computed row in [source].
     * @param toRow Row after the last computed one.
     * @param radius Distance of the neighbours; larger on a large photo so it looks like the preview.
     * @param target Receives the computed rows from its start.
     */
    fun sharpen(
        source: IntArray,
        width: Int,
        rows: Int,
        fromRow: Int,
        toRow: Int,
        radius: Int,
        amount: Float,
        target: IntArray,
    ) {
        var out = 0
        for (row in fromRow until toRow) {
            val up = (row - radius).coerceAtLeast(0) * width
            val down = (row + radius).coerceAtMost(rows - 1) * width
            val line = row * width
            for (column in 0 until width) {
                val left = line + (column - radius).coerceAtLeast(0)
                val right = line + (column + radius).coerceAtMost(width - 1)
                val pixel = source[line + column]
                val a = source[up + column]
                val b = source[down + column]
                val c = source[left]
                val d = source[right]
                target[out++] = (pixel and ALPHA_MASK) or
                    (sharpened(pixel, a, b, c, d, RED_SHIFT, amount) shl RED_SHIFT) or
                    (sharpened(pixel, a, b, c, d, GREEN_SHIFT, amount) shl GREEN_SHIFT) or
                    sharpened(pixel, a, b, c, d, 0, amount)
            }
        }
    }

    @Suppress("LongParameterList")
    private fun sharpened(pixel: Int, a: Int, b: Int, c: Int, d: Int, shift: Int, amount: Float): Int {
        val value = (pixel shr shift) and MAX
        val around =
            ((a shr shift) and MAX) + ((b shr shift) and MAX) + ((c shr shift) and MAX) + ((d shr shift) and MAX)
        // A negative value would round down, hence the clamp first.
        val moved = value + amount * (value - around / NEIGHBOURS.toFloat())
        return if (moved <= 0f) 0 else level(moved)
    }

    /**
     * Applies a color matrix (see [ColorMath]) to the first [count] pixels, straight over the
     * channels without helper objects: a large photo has tens of millions of pixels.
     */
    @Suppress("MagicNumber")
    fun applyMatrix(pixels: IntArray, count: Int, matrix: FloatArray) {
        val m0 = matrix[0]
        val m1 = matrix[1]
        val m2 = matrix[2]
        val m4 = matrix[4]
        val m5 = matrix[5]
        val m6 = matrix[6]
        val m7 = matrix[7]
        val m9 = matrix[9]
        val m10 = matrix[10]
        val m11 = matrix[11]
        val m12 = matrix[12]
        val m14 = matrix[14]
        for (index in 0 until count) {
            val pixel = pixels[index]
            val red = (pixel shr RED_SHIFT) and MAX
            val green = (pixel shr GREEN_SHIFT) and MAX
            val blue = pixel and MAX
            pixels[index] = (pixel and ALPHA_MASK) or
                (level(m0 * red + m1 * green + m2 * blue + m4) shl RED_SHIFT) or
                (level(m5 * red + m6 * green + m7 * blue + m9) shl GREEN_SHIFT) or
                level(m10 * red + m11 * green + m12 * blue + m14)
        }
    }

    private fun level(value: Float): Int {
        val rounded = (value + ROUNDING).toInt()
        return if (rounded < 0) {
            0
        } else if (rounded > MAX) {
            MAX
        } else {
            rounded
        }
    }

    private const val ROUNDING = 0.5f

    /** Sharpening amount from the slider value. */
    fun sharpness(value: Int): Float = value / PERCENT

    private const val ALPHA_MASK = 0xFF shl 24
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8
}
