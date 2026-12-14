package app.icenux.wpview.edit

import app.icenux.wpview.contract.FilterName

/**
 * Color edits as a 4 × 5 matrix by rows (red, green, blue, alpha; the fifth column is an offset
 * in 0..255), the form `ColorMatrix` takes on Android and in Compose. Ported from the Android
 * gallery client's editor.
 */
internal object ColorMath {
    const val SIZE = 20
    private const val ROW = 5
    private const val CHANNELS = 4
    private const val MAX = 255f
    private const val PERCENT = 100f

    // Luma weights of the colors (Rec. 709).
    private const val LUMA_R = 0.2126f
    private const val LUMA_G = 0.7152f
    private const val LUMA_B = 0.0722f

    /** How many levels full brightness moves at most. */
    private const val BRIGHTNESS_SPAN = 90f

    /** How much warmth strengthens or weakens red and blue at most. */
    private const val WARMTH_SPAN = 0.22f

    val IDENTITY: FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    /** The matrix of doing [first] and then [second]. */
    fun concat(first: FloatArray, second: FloatArray): FloatArray {
        val result = FloatArray(SIZE)
        for (row in 0 until CHANNELS) {
            for (column in 0 until ROW) {
                var sum = if (column == CHANNELS) second[row * ROW + CHANNELS] else 0f
                for (k in 0 until CHANNELS) {
                    sum += second[row * ROW + k] * first[k * ROW + column]
                }
                result[row * ROW + column] = sum
            }
        }
        return result
    }

    /** Saturation: 0 is black and white, 1 unchanged, 2 double. */
    fun saturation(amount: Float): FloatArray {
        val keep = 1f - amount
        val r = LUMA_R * keep
        val g = LUMA_G * keep
        val b = LUMA_B * keep
        return floatArrayOf(
            r + amount, g, b, 0f, 0f,
            r, g + amount, b, 0f, 0f,
            r, g, b + amount, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /** Contrast around middle gray: 1 unchanged. */
    fun contrast(scale: Float): FloatArray {
        val shift = MAX / 2f * (1f - scale)
        return floatArrayOf(
            scale, 0f, 0f, 0f, shift,
            0f, scale, 0f, 0f, shift,
            0f, 0f, scale, 0f, shift,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /** Brightness: moves all colors by [levels] levels. */
    fun brightness(levels: Float): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, levels,
        0f, 1f, 0f, 0f, levels,
        0f, 0f, 1f, 0f, levels,
        0f, 0f, 0f, 1f, 0f,
    )

    /** Multiplies the color channels. */
    fun tint(red: Float, green: Float, blue: Float): FloatArray = floatArrayOf(
        red, 0f, 0f, 0f, 0f,
        0f, green, 0f, 0f, 0f,
        0f, 0f, blue, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    /** Warmth: positive strengthens red and weakens blue, negative the other way; -1..1. */
    fun warmth(amount: Float): FloatArray = tint(1f + amount * WARMTH_SPAN, 1f, 1f - amount * WARMTH_SPAN)

    /** The matrix of a filter at full strength. */
    fun filter(filter: FilterName): FloatArray = when (filter) {
        FilterName.Original -> IDENTITY

        FilterName.Warm -> concat(warmth(0.8f), saturation(1.1f))

        FilterName.Cool -> concat(warmth(-0.8f), saturation(0.95f))

        // Muted colors, more contrast and a teal touch in the shadows.
        FilterName.Cinema -> concat(concat(saturation(0.75f), contrast(1.15f)), tint(1.04f, 1.02f, 0.94f))

        FilterName.Bw -> saturation(0f)
    }

    /** Blend between matrices: 0 gives [from], 1 gives [to]. */
    fun blend(from: FloatArray, to: FloatArray, amount: Float): FloatArray =
        FloatArray(SIZE) { from[it] + (to[it] - from[it]) * amount }

    /** The matrix of the color adjustments. */
    fun adjustments(adjustments: Adjustments): FloatArray {
        var matrix = IDENTITY
        if (adjustments.saturation != 0) matrix = concat(matrix, saturation(1f + adjustments.saturation / PERCENT))
        if (adjustments.contrast != 0) matrix = concat(matrix, contrast(1f + adjustments.contrast / PERCENT / 2f))
        if (adjustments.warmth != 0) matrix = concat(matrix, warmth(adjustments.warmth / PERCENT))
        if (adjustments.brightness != 0) {
            matrix = concat(matrix, brightness(adjustments.brightness / PERCENT * BRIGHTNESS_SPAN))
        }
        return matrix
    }

    /** The color matrix of a state: the filter at its strength first, then the adjustments. */
    fun matrixOf(state: EditState): FloatArray {
        val filtered = blend(IDENTITY, filter(state.filter), state.filterStrength / PERCENT)
        return concat(filtered, adjustments(state.adjustments))
    }

    /** Applies the matrix to a color with channels 0..255; the result is clamped to that range. */
    fun apply(matrix: FloatArray, red: Float, green: Float, blue: Float): Triple<Float, Float, Float> {
        fun channel(row: Int) = (
            matrix[row * ROW] * red + matrix[row * ROW + 1] * green + matrix[row * ROW + 2] * blue +
                matrix[row * ROW + CHANNELS]
            )
            .coerceIn(0f, MAX)
        return Triple(channel(0), channel(1), channel(2))
    }
}
