package app.icenux.wpview.edit

import java.io.Serializable
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A point of a stroke in fractions 0..1 of the photo as it is seen (before the crop). */
internal data class StrokePoint(val x: Float, val y: Float) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}

/**
 * A stroke drawn into the photo (F-66). Ported from the Android gallery client's editor.
 *
 * @property points Points of the stroke in drawing order.
 * @property color ARGB color.
 * @property width Thickness as a fraction of the photo's shorter side.
 */
internal data class DrawnStroke(val points: List<StrokePoint>, val color: Int, val width: Float) : Serializable {
    /** The stroke after turning the photo a quarter clockwise. */
    fun rotated(): DrawnStroke = copy(points = points.map { StrokePoint(1f - it.y, it.x) })

    /** The stroke after mirroring the photo horizontally. */
    fun mirrored(): DrawnStroke = copy(points = points.map { StrokePoint(1f - it.x, it.y) })

    /**
     * The stroke after tilting the photo by [degrees] clockwise and scaling it [zoom] times
     * around the centre. Computed in real proportions, hence the photo's [ratio].
     */
    fun tilted(degrees: Int, zoom: Float, ratio: Float): DrawnStroke {
        val angle = Math.toRadians(degrees.toDouble())
        val cos = cos(angle).toFloat()
        val sin = sin(angle).toFloat()
        return copy(
            points = points.map { point ->
                val x = (point.x - HALF) * ratio
                val y = point.y - HALF
                StrokePoint(
                    x = (x * cos - y * sin) * zoom / ratio + HALF,
                    y = (x * sin + y * cos) * zoom + HALF,
                )
            },
            width = width * zoom,
        )
    }

    /** The stroke extended by a point; a point right next to the last one is skipped. */
    fun extended(point: StrokePoint): DrawnStroke {
        val last = points.lastOrNull()
        return if (last != null && hypot(point.x - last.x, point.y - last.y) < MIN_STEP) this else copy(points = points + point)
    }

    /** Whether the stroke passes within [reach] of [point] (in fractions). */
    fun passesNear(point: StrokePoint, reach: Float): Boolean {
        if (points.size == 1) return distance(point, points[0], points[0]) <= reach + width / 2f
        return points.zipWithNext().any { (from, to) -> distance(point, from, to) <= reach + width / 2f }
    }

    private companion object {
        private const val serialVersionUID = 1L

        /** Smallest step between the points of a stroke. */
        const val MIN_STEP = 0.002f
        const val HALF = 0.5f

        /** Distance of a point from a segment. */
        fun distance(point: StrokePoint, from: StrokePoint, to: StrokePoint): Float {
            val dx = to.x - from.x
            val dy = to.y - from.y
            val length = dx * dx + dy * dy
            val along = if (length == 0f) 0f else (((point.x - from.x) * dx + (point.y - from.y) * dy) / length).coerceIn(0f, 1f)
            return hypot(point.x - (from.x + along * dx), point.y - (from.y + along * dy))
        }
    }
}

/** What is drawn with now. */
internal data class Brush(val color: Int = COLORS.first(), val width: Float = WIDTHS[1], val erasing: Boolean = false) : Serializable {
    companion object {
        private const val serialVersionUID = 1L

        /** The colors on offer (`ux.md`): white, #111111, red, yellow, green, blue. */
        val COLORS = listOf(
            0xFFFFFFFF.toInt(),
            0xFF111111.toInt(),
            0xFFE53935.toInt(),
            0xFFFDD835.toInt(),
            0xFF43A047.toInt(),
            0xFF1E88E5.toInt(),
        )

        /** Thicknesses as a fraction of the photo's shorter side: thin, medium (default), thick. */
        val WIDTHS = listOf(0.006f, 0.014f, 0.03f)

        /** Reach of the eraser as a fraction of the photo's shorter side. */
        const val ERASER_REACH = 0.025f
    }
}
